package com.lnct.food.realtime;

import com.lnct.food.security.AppUser;
import com.lnct.food.security.Role;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

/**
 * Real-time updates with Server-Sent Events (SSE).
 *
 * Every open browser page keeps one HTTP connection to GET /api/events. When something changes the server
 * writes a small message into those connections and the pages refresh themselves - no polling, no F5.
 *
 * Three kinds of messages:
 *   "change"   - sent to everybody: "some donation changed, reload your data"     (ids only, no personal data)
 *   "notify"   - sent only to the people concerned: "Roti Bank requested your Veg Biryani"
 *   "presence" - how many people are online right now
 *
 * Messages are sent only AFTER the database transaction has committed, so a page that reloads immediately
 * always sees the new data.
 */
@Component
public class EventBroadcaster {

    /** One open browser page. role / userId are null for visitors who are not logged in. */
    private record Subscriber(SseEmitter emitter, Role role, Long userId) {
    }

    private final Set<Subscriber> subscribers = ConcurrentHashMap.newKeySet();

    // ---- fallback for networks / proxies that buffer SSE (e.g. Cloudflare quick tunnels): the page polls instead.
    // Every event is also written to this short history, so SSE and polling deliver exactly the same messages.
    private record Recorded(long seq, String name, Map<String, Object> data, Role role, Long userId) {
    }

    /** What the polling endpoint returns for one event. */
    public record PollEvent(String name, Map<String, Object> data) {
    }

    public record PollResult(long latest, int online, List<PollEvent> events) {
    }

    private static final int HISTORY_SIZE = 300;
    private static final long POLLER_ACTIVE_MS = 8000;
    private final AtomicLong sequence = new AtomicLong();
    private final Deque<Recorded> history = new ArrayDeque<>();
    private final Map<String, Long> pollers = new ConcurrentHashMap<>();   // client id -> last poll time

    public SseEmitter subscribe(AppUser user) {
        SseEmitter emitter = new SseEmitter(0L);                       // 0 = never time out
        Subscriber sub = new Subscriber(emitter, user == null ? null : user.role(), user == null ? null : user.id());
        subscribers.add(sub);
        emitter.onCompletion(() -> remove(sub));
        emitter.onTimeout(emitter::complete);
        emitter.onError(e -> remove(sub));
        // Some proxies (e.g. Cloudflare tunnels) hold back small responses; a block of padding makes them start streaming.
        try {
            emitter.send(SseEmitter.event().comment(" ".repeat(2048)));
        } catch (IOException | IllegalStateException e) {
            subscribers.remove(sub);
        }
        send(sub, "hello", Map.of("connected", true));
        broadcastPresence();
        return emitter;
    }

    // ------------------------------------------------------------------ what the services call

    /** Tell every open page that data changed (type is e.g. REQUEST_ACCEPTED). */
    public void change(String type, Long donationId) {
        Map<String, Object> data = Map.of("type", type, "donationId", donationId == null ? 0 : donationId);
        afterCommit(() -> publish("change", data, null, null));
    }

    /** Pop-up message for one logged-in user (all their open tabs). */
    public void notifyUser(Role role, Long userId, String message) {
        afterCommit(() -> publish("notify", Map.of("message", message), role, userId));
    }

    /** Pop-up message for every logged-in user of a role (e.g. all NGOs: "new food available"). */
    public void notifyRole(Role role, String message) {
        afterCommit(() -> publish("notify", Map.of("message", message), role, null));
    }

    // ------------------------------------------------------------------ internals

    /** Remember the event (for pollers) and push it to the open SSE connections it is meant for. */
    private void publish(String name, Map<String, Object> data, Role role, Long userId) {
        synchronized (history) {
            history.addLast(new Recorded(sequence.incrementAndGet(), name, data, role, userId));
            while (history.size() > HISTORY_SIZE) {
                history.removeFirst();
            }
        }
        sendWhere(s -> matches(role, userId, s.role(), s.userId()), name, data);
    }

    /** Is an event addressed to (role, userId) meant for a viewer with this role and id? null = everybody. */
    private static boolean matches(Role eventRole, Long eventUserId, Role viewerRole, Long viewerId) {
        if (eventRole == null) {
            return true;
        }
        return eventRole == viewerRole && (eventUserId == null || Objects.equals(eventUserId, viewerId));
    }

    /**
     * Polling fallback: events newer than {@code after} that this viewer may see.
     * after &lt; 0 means "I just started, tell me where the counter is" (no old events are replayed).
     */
    public PollResult poll(long after, String clientId, AppUser user) {
        long now = System.currentTimeMillis();
        if (clientId != null && !clientId.isBlank()) {
            pollers.put(clientId, now);
        }
        pollers.values().removeIf(t -> now - t > POLLER_ACTIVE_MS);
        int online = subscribers.size() + pollers.size();

        long latest = sequence.get();
        List<PollEvent> events = new ArrayList<>();
        if (after >= 0) {
            Role role = user == null ? null : user.role();
            Long id = user == null ? null : user.id();
            synchronized (history) {
                for (Recorded r : history) {
                    if (r.seq() > after && matches(r.role(), r.userId(), role, id)) {
                        events.add(new PollEvent(r.name(), r.data()));
                    }
                }
            }
        }
        return new PollResult(latest, online, events);
    }

    /** On shutdown close every stream, otherwise the web server waits for the open connections. */
    @EventListener(ContextClosedEvent.class)
    public void closeAll() {
        for (Subscriber s : subscribers) {
            try {
                s.emitter().complete();
            } catch (RuntimeException ignored) {
                // already closed
            }
        }
        subscribers.clear();
    }

    /** Keeps connections alive through proxies / tunnels that close idle connections. */
    @Scheduled(fixedRate = 15000)
    public void heartbeat() {
        for (Subscriber s : subscribers) {
            try {
                s.emitter().send(SseEmitter.event().comment("ping"));
            } catch (IOException | IllegalStateException e) {
                remove(s);
            }
        }
    }

    private void remove(Subscriber sub) {
        if (subscribers.remove(sub)) {
            broadcastPresence();
        }
    }

    private void broadcastPresence() {
        sendWhere(s -> true, "presence", Map.of("online", subscribers.size() + (int) pollers.values().stream().filter(t -> System.currentTimeMillis() - t <= POLLER_ACTIVE_MS).count()));
    }

    private void sendWhere(Predicate<Subscriber> filter, String name, Object data) {
        for (Subscriber s : subscribers) {
            if (filter.test(s)) {
                send(s, name, data);
            }
        }
    }

    private void send(Subscriber sub, String name, Object data) {
        try {
            sub.emitter().send(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            subscribers.remove(sub);                                   // browser closed the page
        }
    }

    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
