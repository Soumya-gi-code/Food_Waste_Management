package com.lnct.food.controller;

import com.lnct.food.realtime.EventBroadcaster;
import com.lnct.food.security.AppUser;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventBroadcaster broadcaster;

    @Autowired
    public EventController(EventBroadcaster broadcaster) {
        this.broadcaster = broadcaster;
    }

    /**
     * GET /api/events - the page opens this once (EventSource) and keeps it open.
     * Anyone can connect; if the visitor is logged in the server also knows who they are,
     * so it can send them personal notifications.
     */
    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal AppUser user, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-cache, no-transform");
        response.setHeader("X-Accel-Buffering", "no");          // tell nginx-style proxies not to buffer
        return broadcaster.subscribe(user);
    }

    /**
     * GET /api/events/poll?after=12&cid=abc - the same messages as the stream, fetched by asking every 2 seconds.
     * The page switches to this automatically when a proxy does not let the stream through.
     */
    @GetMapping("/poll")
    public EventBroadcaster.PollResult poll(@RequestParam(defaultValue = "-1") long after,
                                            @RequestParam(required = false) String cid,
                                            @AuthenticationPrincipal AppUser user) {
        return broadcaster.poll(after, cid, user);
    }
}
