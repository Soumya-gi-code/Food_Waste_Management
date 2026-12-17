# AnnaDaan - Viva & Presentation Guide

**Team 7:** Arth Jain, Vransh Sharma, Adivya Singh Thakur, Nikhil Ughade, Soumya Raghuwanshi

For the team of 5. Read **A -> C** first (everyone), then **your own part in D**, then practise **E, F, G** aloud.
Everything here matches the real code in the repository. File names are given so you can open them while you read.

---

## A. How to use this guide

| Time | What to do |
|---|---|
| 0:00 - 0:20 | Run the app, click through the whole flow as donor and as NGO (two different browsers). Open the browser's **F12 -> Network** tab and watch every API call. |
| 0:20 - 0:50 | Read **B** (project in 5 minutes) and **C** (presentation plan). |
| 0:50 - 1:50 | Read **D**: your own part slowly with the code open, the other parts quickly. |
| 1:50 - 2:30 | **E**: cover the answers and say them aloud. Mark the ones you got wrong, repeat them. |
| 2:30 - 3:00 | **F**: do two live-change drills on your laptop. Then one full dress rehearsal of the demo (C3). |

**Golden rules for the viva**
1. Answer in **short, simple sentences**. One idea, then stop. Judges ask follow-ups if they want more.
2. Always say **why**, not only what. ("We used a row lock **because** two NGOs can click at the same moment.")
3. If you do not know: *"I am not sure about that exact detail, but this is how it works in our project..."* and explain the part you do know. Never invent.
4. Be truthful about how you built it. You are expected to **understand and be able to change** every file of your part.
5. Know the weak points (section G) before the judges find them - answering them confidently scores points.

---

## B. The project in 5 minutes

### B1. The story (your 30-second pitch)
"Every day restaurants, hostels and hotels throw away good food, while NGOs struggle to find food for people in need. **AnnaDaan** connects them. A donor posts surplus food with quantity, type, pickup place and expiry time. NGOs see what is available and request it. The donor accepts one NGO, and the food moves through four stages - **Available, Requested, Accepted, Collected**. Everyone sees changes **in real time**, and a dashboard shows how many servings were really rescued. It is built with **Java, Spring Boot, Spring Security, Spring Data JPA and MySQL**."

### B2. Numbers to remember

| Item | Value |
|---|---|
| Language / framework | Java 17, Spring Boot 3.5.16, Maven (wrapper included: `mvnw`) |
| Database | MySQL 8, 4 tables (`donors`, `ngos`, `donations`, `collection_requests`) |
| REST endpoints | **20** |
| Roles | 2 (`DONOR`, `NGO`) + public visitors |
| Statuses | 4 (`AVAILABLE`, `REQUESTED`, `ACCEPTED`, `COLLECTED`) |
| Tests | **10** integration tests (7 business-flow + 3 real-time) |
| Postman | 22 requests, 27 assertions, all pass |
| Code size | about 3,000 lines of code (1,768 lines of main Java in 48 files) |
| Real-time | Server-Sent Events, heartbeat every 15 s, automatic polling fallback every 2 s |
| Team | 5 members = 5 parts |

### B3. The four tables and how they connect

| Table | Meaning | Important columns |
|---|---|---|
| `donors` | restaurants, hostels, hotels... | name, donor_type, email (unique), `password_hash`, phone, address |
| `ngos` | organisations that collect food | name, registration_number (unique), email (unique), `password_hash`, phone, address |
| `donations` | one posted lot of food | `donor_id` (FK), food_type, description, quantity (servings), pickup_location, expiry_time, `status`, `accepted_ngo_id` (FK, null until accepted), created_at, collected_at |
| `collection_requests` | one NGO asking for one donation | `donation_id` (FK), `ngo_id` (FK), status (PENDING/ACCEPTED/REJECTED), message, requested_at, responded_at |

Relations: **one donor -> many donations**; **one donation -> many collection_requests**; **one NGO -> many collection_requests**; **a donation points to at most one accepted NGO**.
`collection_requests` exists because many NGOs can compete for the same donation and we must remember who asked and what the donor answered.

### B4. The status flow (the heart of the project)
```
AVAILABLE --NGO requests--> REQUESTED --donor accepts--> ACCEPTED --donor confirms pickup--> COLLECTED
    ^                           |
    +------ donor rejects ------+   (only when no pending request is left)
```
Rules (all enforced in `DonationService`):
- Skipping a step (e.g. AVAILABLE -> COLLECTED) -> **409 Conflict**.
- Expired food cannot be requested or accepted; it also disappears from `/available`.
- One pending request per NGO per donation.
- Accepting one request **automatically rejects all other pending ones**.
- Rejecting the last pending request puts the donation back to **AVAILABLE**.
- Only the **owner donor** can accept / reject / mark collected (**403** otherwise).
- Phone numbers are shown only **after** acceptance.

### B5. The architecture and the journey of one request
```
Browser (Thymeleaf page + JavaScript fetch, EventSource)
   |  HTTP + JSON, session cookie (JSESSIONID)
   v
Embedded Tomcat
   v
Spring Security filter chain  -> session? role? -> 401 / 403           (security/SecurityConfig)
   v
DispatcherServlet -> finds the controller method for the URL
   v
@RestController  -> reads JSON into a DTO, @Valid checks it            (controller/, dto/)
   v
@Service         -> business rules, @Transactional                     (service/)
   v
@Repository (Spring Data JPA) -> Hibernate generates SQL               (repository/, model/)
   v
MySQL
   ^  the response goes back up: object -> DTO -> JSON (Jackson) -> browser
```
Side channel: after the transaction commits, the service tells `EventBroadcaster` (realtime/) to push a message to the open browser pages.

### B6. Who can do what

| Action | Visitor | DONOR | NGO |
|---|:-:|:-:|:-:|
| Register, log in | yes | - | - |
| See statistics, leaderboard, available food | yes | yes | yes |
| Post food | no | **yes** | no |
| Accept / reject a request, mark collected | no | **yes (own donation only)** | no |
| Request food | no | no | **yes** |
| See requests for a donation | no | yes (own only) | no |
| See own requests | no | no | yes (own only) |

### B7. Features: required vs extra
**Required by the PDF:** donor registration; NGO registration; donors post surplus food; quantity/type/pickup location/expiry time; NGOs view available donations; NGOs request collection; donor accepts or rejects; status Available/Requested/Accepted/Collected; total donations and collected quantity.
**Extra we added:** real login (BCrypt, sessions, roles); several NGOs compete for one donation; **real-time updates** for all users with pop-ups; expiry handling and urgency badges; progress tracker per donation; leaderboard and live impact counter; phone numbers revealed only after acceptance; row locking; "How it works" tab; Maven wrapper; 10 integration tests; Postman collection with negative tests.

---

## C. Presentation plan (about 13 minutes + 3 minutes questions)

### C1. Who speaks when
Everyone speaks. The speaker is the person who owns that part of the code (so questions about it go to the right person).

| Slides | Topic | Speaker | Time |
|---|---|---|---|
| 1-4 | Title, problem, solution, features | **Soumya** (front end / presentation) | 2:00 |
| 5 | Architecture (layers) | **Vransh** (services) | 1:30 |
| 6 | Real-time updates | **Adivya** (security + real-time) | 1:30 |
| 7-8 | Tech stack, database design | **Arth** (setup + DB) | 2:00 |
| 9-13 | **LIVE DEMO** (screens are the backup if the demo fails) | everybody, see C3 | 4:00 |
| 14 | Security and business rules | **Adivya** | 1:00 |
| 15 | REST APIs and testing | **Nikhil** (REST layer) | 1:00 |
| 16 | What we learned / future scope | **Vransh** | 0:45 |
| 17 | Thank you / team / questions | **Soumya** | 0:30 |

If your slot is shorter, cut slides 4 and 16 first.

### C2. Slide-by-slide script (what to actually say)

**Slide 1 - Title (Soumya)** "Good morning. We are Team 7 from LNCT. Our project is **AnnaDaan**, a food donation platform that connects food donors with NGOs. We built it for Problem Statement 4."

**Slide 2 - Problem (Soumya)** "Restaurants, hostels and hotels end the day with good food nobody will eat. NGOs don't know where it is or until when it is safe. Cooked food expires in hours, so phone calls and forwarded messages are too slow and nothing is tracked. We wanted one platform that connects them and tracks every donation until it is collected."

**Slide 3 - Solution (Soumya)** "Four steps. One: a donor posts food - quantity, type, place, expiry. Two: NGOs request it, several can ask at the same time. Three: the donor accepts one, the others are rejected automatically. Four: the NGO collects and the donor confirms. The colour-coded status - Available, Requested, Accepted, Collected - is always visible to everybody."

**Slide 4 - Features (Soumya)** "The left column is exactly what the problem statement asked for. On the right is what we added: real login with encrypted passwords, real-time updates, expiry handling, a progress tracker, a leaderboard, and privacy - phone numbers are shared only after the donor accepts."

**Slide 5 - Architecture (Vransh)** "We built it in layers. The browser talks to Spring Security, which checks who you are. The controller receives the request and validates it. The **service** layer holds the business rules - this is the brain. The **repository** talks to MySQL through Spring Data JPA and Hibernate. Spring creates these objects and injects them into each other with `@Autowired` - that is Inversion of Control and Dependency Injection. Each layer has one job, so we can change one without breaking the others."

**Slide 6 - Real-time (Adivya)** "Many people use the platform at the same time, so nobody should have to press refresh. Each page keeps one Server-Sent Events connection to the server. After every database commit, the server pushes a small message. A *change* message goes to everyone so their screens refresh; a *notify* message goes only to the people concerned - for example the donor gets 'Roti Bank requested your biryani'. Some networks block streams, so the page automatically falls back to polling every two seconds. Same messages, same result."

**Slide 7 - Tech stack (Arth)** "Java 17 and Spring Boot 3.5. Spring Core gives us IoC and dependency injection. The annotations required by the guidelines - `@Component`, `@Service`, `@Repository`, `@Autowired` - and the REST annotations `@RestController`, `@GetMapping`, `@PostMapping`, `@PutMapping` are all used. MySQL with Spring Data JPA and Hibernate, Thymeleaf for the page, Spring Security for login, Postman and JUnit for testing, and GitHub for version control."

**Slide 8 - Database (Arth)** "Four tables. `donors` and `ngos` store the users - passwords are BCrypt hashes. `donations` is the food lot, with a status column. `collection_requests` is the history of who asked for which donation and what the donor answered - it is what lets several NGOs compete. Foreign keys connect them, and unique keys stop duplicate emails and duplicate NGO registration numbers."

**Slides 9-13 - Live demo** see C3.

**Slide 14 - Security (Adivya)** "Passwords are hashed with BCrypt - even we cannot read them. After login the server keeps a session. Spring Security allows each URL only for the right role: only a donor can post food, only an NGO can request it. On top of that the service checks **ownership**, so a donor can never touch another donor's donation. 401 means we don't know who you are, 403 means we know you but you are not allowed. The donor id comes from the login, never from the request body, so it can't be faked."

**Slide 15 - APIs and testing (Nikhil)** "We have 20 REST endpoints; the seven required by the problem statement are all there. We wrote 10 integration tests that run against a real in-memory database and open real live connections, and a Postman collection of 22 requests with 27 assertions - including negative tests for expired food, no login, wrong password and wrong role. All pass."

**Slide 16 - Learnings (Vransh)** "Our biggest challenges were two NGOs acting at the same moment - solved with row locking and status checks; making accept update several rows atomically - solved with `@Transactional`; and live updates through proxies - solved with the polling fallback. Next we would add SMS and email alerts, a map with distance, automatic matching of the nearest NGO, and cloud deployment."

**Slide 17 - Close (Soumya)** "Thank you. We are happy to take questions - each of us knows our own part in detail."

### C3. Live demo script (about 4 minutes)

**Setup before you go on stage (very important)**
- App running (MySQL if possible - `./mvnw.cmd spring-boot:run`), opened at `http://localhost:8080`.
- **Two different browsers** (e.g. Chrome for the donor, Edge for the NGO). Two windows of the *same* browser **share the login cookie**, so you would be the same user in both!
- Accounts already registered (registering is not the interesting part): one donor, two NGOs. Write the emails/passwords on a sticky note.
- MySQL Workbench open with `database/demo-queries.sql`; Postman open with the collection imported.

| Step | Who | What to do | What to say |
|---|---|---|---|
| 1 | Soumya | Impact tab (donor browser, not logged in) | "This is the public dashboard: servings rescued, donations by status, leaderboard." |
| 2 | Soumya | Log in as donor, post "Veg Biryani, 45 servings, expiry +4 h" | "The donor posts surplus food. Notice the tracker: Posted." |
| 3 | Adivya | Switch to the NGO browser (already logged in, on the NGO tab) - **do not refresh** | "Look - the new card and the pop-up appeared by themselves. That is Server-Sent Events. Nobody pressed refresh." |
| 4 | Nikhil | NGO clicks **Request collection**, message "coming in 30 min" | "The NGO sends `POST /api/donations/{id}/request`. The donor id comes from the login." |
| 5 | Adivya | Switch to donor browser: pop-up "Roti Bank requested your Veg Biryani", request visible | "The donor was notified instantly, only the donor - not the other NGOs." |
| 6 | Vransh | Donor clicks **Accept** | "One click, one database transaction: this request becomes ACCEPTED, all other pending requests REJECTED, the donation becomes ACCEPTED. The business rules live in `DonationService.accept`." |
| 7 | Adivya | NGO browser: pop-up + phone number shown | "The NGO got the notification, and now - only now - sees the donor's phone number." |
| 8 | Soumya | Donor clicks **Mark collected** | "Pickup confirmed. The tracker is complete." |
| 9 | Soumya | Impact tab | "Counter and leaderboard changed on every screen." |
| 10 | Arth | MySQL Workbench: run query 2 and query 1 of `demo-queries.sql` | "These are the real rows. And here the password column: BCrypt hashes, not text." |
| 11 | Nikhil | (if time) Postman Collection Runner -> Run | "22 requests, 27 assertions, including negative tests." |
| 12 | Adivya | (if time) Postman: NGO posts food -> **403** | "Roles are enforced on the server, not only hidden in the UI." |

### C4. If something goes wrong (Plan B)

| Problem | Quick fix |
|---|---|
| Port 8080 already in use | `./mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"` and open :8081 |
| MySQL not running / wrong password | Switch to in-memory mode: `./mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=h2"` (data disappears on restart; say so) |
| "Failed to fetch" in the page | The app stopped - restart it and refresh the page once |
| Two windows show the same user | You used the same browser - use two different browsers |
| Pop-ups don't appear | Wait 2-4 s: the page is on the polling fallback (proxy/network). It still works, just 2 s slower |
| Whole demo dies | Show slides 9-13 (they are real screenshots), then the Postman runner and the tests (`./mvnw.cmd test`) as proof |
| Internet down | Nothing needed online - everything runs locally |

### C5. Presentation tips
- Stand so the audience sees the screen; **say what you are about to click** before you click.
- Never read the slide. Look at the judges, glance at the slide.
- One speaker at a time, hand over with a sentence: "Now Arth will explain how the data is stored."
- Rehearse once with a stopwatch. Practise the demo **three times** - muscle memory beats nerves.
- Zoom the browser to 110-125% so the back rows can read.


---

## D. Deep dive: every part of the code

Open the file named in each heading and read it next to this text. Each part ends with **Say this** (what to tell the judges) and **Watch out** (what trips people up).

### D1. Arth - project setup and database (Part 1)

**Files:** `pom.xml`, `application.properties`, `application-h2.properties`, `FoodDonationApplication.java`, `database/schema.sql`, `database/demo-queries.sql`, `model/*` (7 files), `repository/*` (4 files).

**`pom.xml`** - Maven project file. Parent `spring-boot-starter-parent 3.5.16` gives tested versions of everything; `java.version` is 17. Dependencies and why:

| Starter | What it gives us |
|---|---|
| `spring-boot-starter-web` | embedded Tomcat, Spring MVC (controllers), Jackson (JSON) |
| `spring-boot-starter-data-jpa` | Hibernate + Spring Data repositories |
| `spring-boot-starter-validation` | `@Valid`, `@NotBlank`, `@Email`... |
| `spring-boot-starter-thymeleaf` | serves our HTML page |
| `spring-boot-starter-security` | login, roles, BCrypt |
| `mysql-connector-j` (runtime) | JDBC driver for MySQL |
| `h2` (runtime) | in-memory database for the `h2` profile and tests |
| `spring-boot-starter-test`, `spring-security-test` (test) | JUnit, MockMvc, AssertJ |

**`application.properties`** line by line
- `server.port=8080` - where the app listens.
- `spring.datasource.url=${DB_URL:jdbc:mysql://localhost:3306/food_donation_db?createDatabaseIfNotExist=true&...}` - `${NAME:default}` means "use the environment variable if set, else this default". `createDatabaseIfNotExist=true` makes MySQL create the database on first start.
- `username=${DB_USER:root}`, `password=${DB_PASSWORD:root}` - so the real password is **never committed** to GitHub.
- `spring.jpa.hibernate.ddl-auto=update` - Hibernate creates missing tables/columns from the entities at startup (good for development; production would use migrations such as Flyway).
- `spring.jpa.open-in-view=false` - no database session during view rendering; we convert to DTOs inside services, so nothing is lazily loaded later.
- `spring.autoconfigure.exclude=...UserDetailsServiceAutoConfiguration` - stops Spring Boot creating a default `user` with a random password; we do our own login.

**`application-h2.properties`** - used with `-Dspring-boot.run.profiles=h2`: in-memory H2 database in MySQL mode, `ddl-auto=create`. Same code, no MySQL needed (data disappears on restart).

**`FoodDonationApplication`** - `@SpringBootApplication` = `@Configuration` + `@EnableAutoConfiguration` + `@ComponentScan`. `@EnableScheduling` switches on `@Scheduled` (used for the SSE heartbeat).

**Entities (`model/`)**
- `Donor`, `Ngo`, `Donation`, `CollectionRequest` are `@Entity` classes = one table each. Plain classes with private fields, getters/setters (encapsulation).
- `@Id @GeneratedValue(strategy = IDENTITY)` - MySQL `AUTO_INCREMENT` primary key.
- `@Column(nullable = false, unique = true)` - NOT NULL and UNIQUE constraints (donor/NGO email, NGO registration number).
- `@Enumerated(EnumType.STRING)` - the status is stored as text (`AVAILABLE`), not as a number, so the table is readable and re-ordering the enum cannot corrupt data.
- `@ManyToOne` + `@JoinColumn` - foreign keys: `Donation.donor`, `Donation.acceptedNgo` (nullable), `CollectionRequest.donation`, `CollectionRequest.ngo`. Fetch type is `EAGER` (the related row is loaded with the entity, fine at our size).
- `Donation.quantity` is an `int` = number of servings. `expiryTime` is `LocalDateTime`.
- `passwordHash` (Donor, Ngo) - the BCrypt hash.

**Repositories (`repository/`)** - interfaces extending `JpaRepository<Entity, Long>`; Spring generates the implementation at runtime (that is why we write no SQL for CRUD).
- *Derived queries* (method name becomes SQL): `existsByEmailIgnoreCase`, `findByDonationIdAndStatus`, `existsByDonationIdAndNgoIdAndStatus`, `findByStatusInAndExpiryTimeAfterOrderByExpiryTimeAsc`.
- *JPQL with `@Query`*: `totalQuantity` / `quantityByStatus` (`coalesce(sum(d.quantity), 0L)`), `countExpiredUnclaimed`, and the leaderboard `topDonors` / `topNgos` (constructor expression `select new ...LeaderboardEntry(...)`, `group by`, `order by sum(...) desc`, limited by `Pageable`).
- **`findByIdForUpdate`** with `@Lock(LockModeType.PESSIMISTIC_WRITE)` -> `SELECT ... FOR UPDATE`: locks the donation row until the transaction ends.

**`schema.sql`** - the same four tables written by hand for MySQL, with primary keys, foreign keys, unique keys, `INDEX idx_donation_status`, and `CHECK (quantity > 0)`. **`demo-queries.sql`** - 6 queries for the live demo (hashed passwords, donations with donor and NGO via JOIN, requests, totals, status counts, donor leaderboard).

> **Say this:** "We designed four tables. `collection_requests` exists because several NGOs can ask for the same donation, and we must remember who asked and what the donor answered. Status is stored as text so the table is readable. Passwords are never stored in plain text. The database password is not in our code - it comes from an environment variable."
> **Watch out:** `ddl-auto=update` is for development - say so if asked. Hibernate generates the real tables; `schema.sql` is the hand-written equivalent for the submission.

---

### D2. Vransh - services and business rules (Part 2)

**Files:** `service/DonorService`, `NgoService`, `DonationService` (the main one, 321 lines), tests `FoodDonationFlowTest`.

**Why a service layer?** Controllers only handle HTTP. Rules ("an expired donation cannot be requested") must live in one place, so every path through the app follows them.

**`@Transactional`** - the method runs inside one database transaction: **all changes commit together or none do**. A `RuntimeException` (our custom exceptions are unchecked) rolls everything back. Read-only methods use `@Transactional(readOnly = true)`.

**`DonationService` methods** (line numbers are in the current file)

| Method (line) | What it does |
|---|---|
| `create` (55) | loads the donor (404 if missing), expiry must be in the future (400), saves a `Donation` with status AVAILABLE, then tells all NGOs |
| `available` (79) | status in {AVAILABLE, REQUESTED} **and** `expiryTime > now`, soonest expiry first |
| `requestCollection` (122) | loads the NGO, **locks** the donation row, status must be open (409), not expired (409), no duplicate pending request (409); saves a PENDING request, sets donation REQUESTED, notifies the donor |
| `updateStatus` (156) | locks the row, `assertOwner` (403), then a `switch`: ACCEPTED -> `accept`, AVAILABLE -> `reject`, COLLECTED -> `collect`, REQUESTED -> 400 ("set automatically") |
| `accept` (187) | donation must be REQUESTED, not expired; picks the request (given id, or the only pending one, else 400); in one loop sets the chosen request ACCEPTED and **every other pending request REJECTED**; sets donation ACCEPTED + `acceptedNgo`; notifies each NGO |
| `reject` (212) | donation must be REQUESTED; rejects one or all pending requests; **if none is pending any more, donation goes back to AVAILABLE** |
| `collect` (235) | donation must be ACCEPTED; sets COLLECTED + `collectedAt`; notifies the NGO |
| `statistics` (251), `leaderboard` (267) | counts and sums from the repository; top 5 donors / NGOs by collected servings |
| `lock` (280), `assertOwner` (290), `assertNotExpired` (296), `pickPending` (303) | helpers |

`OPEN = EnumSet.of(AVAILABLE, REQUESTED)` (line 33) is "states in which an NGO may still ask". Note that `accept`, `reject` and `collect` are private methods called from transactional public methods, so they run in the **same** transaction.

**`DonorService` / `NgoService`** - `register`: duplicate email -> 409 (`ConflictException`); NGO registration number must be unique; password stored with `passwordEncoder.encode(...)` (BCrypt); then `events.change("USER_REGISTERED")` so the counters update live.

**The "two NGOs at the same moment" story (very likely question)**
1. Both requests reach `requestCollection`. Both call `lock(id)` -> `SELECT ... FOR UPDATE`. The database lets the first one in; the second **waits**.
2. First finishes, status becomes REQUESTED, commit releases the lock.
3. Second continues, re-reads the row and sees the real current status. If it is no longer open (e.g. already ACCEPTED) it gets **409**; if it is still open its own request is stored. Nothing is lost or double-booked.

**Tests (`FoodDonationFlowTest`, 7 tests):** `passwordsAreHashedAndLoginChecksThem`, `rolesAreEnforced`, `registrationValidatesAndRejectsDuplicates`, `donationValidation`, `fullLifecycleRequestAcceptCollect`, `rejectingTheOnlyRequestReopensTheDonation`, `donorSeesOwnDonationsAndFiltersWork`. They use MockMvc against a real in-memory database and log in with real passwords.

> **Say this:** "`DonationService` is the brain. Every status change checks the current status first, so nobody can skip a step. We lock the row while changing it, so two NGOs can't corrupt it. Accepting one request rejects the others in the same transaction, so the data is never half-updated."
> **Watch out:** `toResponse` runs one extra query per donation to count pending requests - an N+1 pattern. Fine for our size; with real data you would fetch counts in one grouped query (section G).

---

### D3. Nikhil - REST controllers, DTOs, validation, Postman (Part 3)

**Files:** `controller/DonationController`, `DonorController`, `NgoController`, `CollectionRequestController`, `PageController`; `dto/*` (14 files); `exception/*` (7 files); `postman/FoodDonation.postman_collection.json`.

**The 20 REST endpoints**

| # | Method and URL | Who | Success | Typical errors |
|---|---|---|---|---|
| 1 | `POST /api/donors` | public | 201 | 400 validation, 409 duplicate email |
| 2 | `POST /api/ngos` | public | 201 | 400, 409 (email / registration no.) |
| 3 | `POST /api/auth/login` | public | 200 | 401 wrong email or password |
| 4 | `POST /api/auth/logout` | any | 200 | - |
| 5 | `GET /api/auth/me` | any | 200 (empty if nobody logged in) | - |
| 6 | `POST /api/donations` | DONOR | 201 | 400 (expired, qty < 1), 401, 403 |
| 7 | `GET /api/donations?status=` | public | 200 | 400 bad status |
| 8 | `GET /api/donations/available` | public | 200 | - |
| 9 | `GET /api/donations/statistics` | public | 200 | - |
| 10 | `GET /api/donations/leaderboard` | public | 200 | - |
| 11 | `GET /api/donations/{id}` | public | 200 | 404 |
| 12 | `POST /api/donations/{id}/request` | NGO | 201 | 403, 404, 409 |
| 13 | `GET /api/donations/{id}/requests` | DONOR (owner) | 200 | 403, 404 |
| 14 | `PUT /api/donations/{id}/status` | DONOR (owner) | 200 | 400, 403, 409 |
| 15 | `PUT /api/requests/{id}/accept` | DONOR (owner) | 200 | 403, 404, 409 |
| 16 | `PUT /api/requests/{id}/reject` | DONOR (owner) | 200 | 403, 404, 409 |
| 17 | `GET /api/donors/{id}/donations` | DONOR (self) | 200 | 403 |
| 18 | `GET /api/ngos/{id}/requests` | NGO (self) | 200 | 403 |
| 19 | `GET /api/events` | public | 200 stream | - |
| 20 | `GET /api/events/poll` | public | 200 | - |

**Annotations you must be able to explain**
- `@RestController` = `@Controller` + `@ResponseBody` (returns JSON, not a page). `@RequestMapping("/api/donations")` sets the base URL.
- `@GetMapping`, `@PostMapping`, `@PutMapping` - which HTTP verb. `@PathVariable` (the `{id}` in the URL), `@RequestParam` (`?status=`), `@RequestBody` (JSON -> DTO), `@Valid` (run validation), `@AuthenticationPrincipal` (the logged-in user).
- `ResponseEntity.status(HttpStatus.CREATED).body(...)` -> 201.

**DTOs** (`dto/`) are small Java **records** (immutable data carriers): `DonationRequest`, `DonationResponse`, `DonorRequest`, `NgoRequest`, `RequestCreate`, `RequestResponse`, `StatusUpdateRequest`, `StatisticsResponse`, `LeaderboardEntry/Response`, `LoginRequest`, `UserResponse`, ... Why DTOs and not entities? (1) the password hash must never leave the server, (2) the API can change without changing the database, (3) phone numbers are included only when allowed (`DonationResponse.from` / `RequestResponse.from` show them only after ACCEPTED).
Validation annotations used: `@NotBlank`, `@NotNull`, `@Email`, `@Size`, `@Min`, `@Pattern` (phone = 10 digits).

**`GlobalExceptionHandler`** (`@RestControllerAdvice`) turns exceptions into JSON `{timestamp, status, error, message, fieldErrors}`:

| Exception | HTTP status |
|---|---|
| `ResourceNotFoundException` | 404 |
| `BadRequestException`, validation errors, unreadable JSON, wrong parameter type | 400 |
| `UnauthorizedException` | 401 |
| `ForbiddenException` | 403 |
| `ConflictException`, `DataIntegrityViolationException` | 409 |
| any other `Exception` | 500 |

**Postman collection (22 requests, 27 assertions)** runs the whole story: register donor and NGO -> log in as donor -> post food -> public list -> log in as NGO -> request -> log in as donor -> review, accept, collect -> statistics, leaderboard -> **negative tests**: expired date (400), logout then post (401), wrong password (401), NGO posts food (403). Postman keeps the session cookie automatically; test scripts store ids in collection variables (`donorId`, `donationId`, `requestId`...).

> **Say this:** "The controller does only three things: receive JSON, validate it, call one service method. Every error goes through one handler, so the client always receives the same JSON shape with the correct status code."
> **Watch out:** 400 = the request itself is wrong; 404 = thing not found; 409 = request is fine but conflicts with the current state (e.g. wrong status, duplicate).

---

### D4. Adivya - Spring Security and real-time updates (Part 4)

**Files:** `security/SecurityConfig`, `AppUser`, `Role`; `service/AuthService`; `controller/AuthController`, `EventController`; `realtime/EventBroadcaster`; test `RealtimeEventsTest`.

#### Authentication step by step
1. `POST /api/auth/login` with `{role, email, password}` -> `AuthController.login`.
2. `AuthService.authenticate` finds the donor/NGO by email and calls `passwordEncoder.matches(raw, hash)`. Wrong email or password -> the **same** message "Wrong email or password" (401), so an attacker cannot tell which one was wrong.
3. Success -> an `AppUser(id, role, name, email)` record is created and wrapped in `UsernamePasswordAuthenticationToken` with authority `ROLE_DONOR` / `ROLE_NGO`.
4. It is stored in the `SecurityContext`, saved into the HTTP session by `HttpSessionSecurityContextRepository.saveContext(...)`. The browser receives the `JSESSIONID` cookie.
5. Every later request carries the cookie; Spring Security restores the user from the session; controllers get it with `@AuthenticationPrincipal AppUser user`.

**BCrypt** - one-way hash with a random **salt** and an adjustable cost (default 10 -> 2^10 rounds). Same password gives different hashes; brute force is slow. `PasswordEncoder` bean is `BCryptPasswordEncoder`.

#### Authorization (`SecurityConfig.filterChain`)

| Rule | URLs |
|---|---|
| public | `POST /api/donors`, `/api/ngos`, `/api/auth/login`, `/api/auth/logout`; `GET /api/auth/me`, `/api/events`, `/api/events/poll`, `/api/donations`, `/available`, `/statistics`, `/leaderboard`, `/{id}` |
| `hasRole("DONOR")` | `POST /api/donations`; `PUT /api/donations/*/status`, `/api/requests/**`; `GET /api/donations/*/requests`, `/api/donors/*/donations` |
| `hasRole("NGO")` | `POST /api/donations/*/request`; `GET /api/ngos/*/requests` |
| any other `/api/**` | `authenticated()` |
| pages and static files | `permitAll()` |

Custom `authenticationEntryPoint` -> JSON **401**; `accessDeniedHandler` -> JSON **403**. Matchers are checked top to bottom; the first match wins.
**Two layers of protection:** (1) the role rules above; (2) **ownership** in the service (`assertOwner`) and `id.equals(user.id())` in `DonorController` / `NgoController`. The donor id always comes from the **login**, never from the request body, so a user cannot act as somebody else (this prevents IDOR - insecure direct object reference).
**CSRF** is disabled because this is a JSON API used by our own page. In production you would enable CSRF tokens or set the session cookie `SameSite` explicitly (section G).

#### Real-time: `EventBroadcaster`
- **Why:** many users at once; nobody should press refresh.
- **Technology: Server-Sent Events (SSE).** The browser opens one HTTP connection (`EventSource('/api/events')`); the server keeps it open and writes lines like `event:change` / `data:{...}` whenever it wants. The browser reconnects automatically.
- **`subscribe(user)`** creates `new SseEmitter(0L)` (no timeout), remembers `Subscriber(emitter, role, userId)`, sends a 2 KB padding comment (so buffering proxies start streaming), a `hello` event and a `presence` event (how many are online).
- **Three message types:** `change` -> everybody (`{type, donationId}`, no personal data); `notify` -> only the concerned user (`notifyUser`) or all users of a role (`notifyRole`, used for "new food available" to NGOs); `presence` -> online counter.
- **`afterCommit`:** messages are sent only **after the database transaction has committed** (`TransactionSynchronization.afterCommit`), otherwise a page could reload before the data is saved.
- **Heartbeat:** `@Scheduled(fixedRate = 15000)` sends a comment `ping` so proxies don't close idle connections; broken connections (`IOException` / `IllegalStateException`) are removed.
- **Polling fallback:** every event is also stored in a history `Deque` (last 300, guarded by `synchronized`) with an increasing `AtomicLong` sequence number. `GET /api/events/poll?after=N&cid=...` returns events newer than N that this viewer may see (`matches(...)` checks role and user id). `pollers` map (client id -> last seen within 8 s) is counted into "N online".
- **Shutdown:** `@EventListener(ContextClosedEvent.class) closeAll()` completes all emitters, otherwise Tomcat waits for open connections and shutdown hangs.
- **Browser side (`app.js`):** `connectEvents()` opens EventSource; if no `hello` arrives within **4 s** it calls `startPolling()` (every **2 s**). `handleEvent`: `change` -> after a 250 ms debounce reload what is on screen and flash it; `notify` -> toast for 7 s. The connection is reopened after every login/logout so the server knows who you are.
- **Discovery to mention:** Cloudflare *quick tunnels* do not support SSE (connection opens, data never arrives) - that is why we built the fallback. Some college/office proxies behave the same.

**Tests (`RealtimeEventsTest`, 3):** `everyoneIsUpdatedInRealTime` (three real HTTP clients - visitor, donor, NGO - check who receives which message, including that the donor does **not** get the NGO-only pop-up), `rejectionIsPushedToTheNgo`, `pollingFallbackDeliversTheSameMessages`.

> **Say this:** "Security has two layers: roles decide *which kind* of user may call an API, ownership checks decide *whose data* they may touch. For real-time we keep one open connection per page and push a message after every committed change. If a network blocks streams the page switches to polling automatically."
> **Watch out:** SSE = server -> browser only, plain HTTP. WebSocket = two-way; we don't need two-way. Our connections live in one server's memory (single instance).

---

### D5. Soumya - front end, documentation, presentation (Part 5)

**Files:** `templates/index.html`, `static/css/style.css`, `static/js/app.js`, `PageController`, `README.md`, `docs/*`, `presentation/*`.

- **Thymeleaf** is a server-side template engine. `PageController` returns the view name `"index"` for `GET /`, Thymeleaf renders `templates/index.html` (we use only `th:href` / `th:src` for the CSS and JS paths). All real logic is JavaScript calling the REST APIs, so the same APIs work for Postman and the page.
- **`index.html`** - header with the "Live" badge and the logged-in user, four tabs (Impact, I am a Donor, I am an NGO, How it works), forms for login and registration, containers that JavaScript fills.
- **`style.css`** - CSS variables for the green theme, CSS Grid / Flexbox layouts, cards, the status tracker, urgency badges, responsive rules (`@media (max-width: 820px)`), the flash and heartbeat animations.
- **`app.js`** (one self-contained script, no framework)
  - `api(path, {method, body})` wraps `fetch`: sends JSON, throws an `Error` with the server's message (and `fieldErrors`) when the status is not 2xx. Cookies go along automatically (same origin).
  - `guard(fn)` catches errors and shows a red toast. `esc(...)` HTML-escapes every value before it goes into `innerHTML` - this is our **XSS** defence.
  - `setUser(user)` shows/hides the donor/NGO panels and reconnects the live connection. `/api/auth/me` is called on page load, so a refresh keeps you logged in.
  - Impact tab: `loadStats` calls statistics, leaderboard and donations **in parallel** (`Promise.all`), animates the counter (`countUp`), draws the stacked status bar and tables.
  - Donor tab: `tracker(status)` draws the 4-step progress; `donorActions` shows Accept / Reject / Mark collected buttons only when the status allows them.
  - NGO tab: cards with search, `urgency()` badges (amber under 3 h, red under 1 h), the button turns into "Requested" when you already have a pending request (`state.myPending`).
- **Docs:** `README.md` (setup, API, rules), `docs/EXPLAIN.md` (architecture and Q&A), this guide, `docs/GITHUB-TEAM-GUIDE.md`. **Presentation:** 17 slides with real screenshots and speaker notes.

> **Say this:** "The page is a thin client. It never decides anything important - the server validates and enforces every rule. The page just shows the state and updates live."
> **Watch out:** the browser console may show harmless 401s when you are logged out - `/api/auth/me` returns an empty answer instead, so you should see none.

---

### D6. Everyone - tooling you should know

- **Maven wrapper** (`mvnw`, `mvnw.cmd`, `.mvn/`): runs the right Maven version without installing it. `.\mvnw.cmd test` runs the 10 tests; `.\mvnw.cmd spring-boot:run` starts the app.
- **Profiles:** default = MySQL; `-Dspring-boot.run.profiles=h2` = in-memory.
- **Git workflow we used:** one repo, five contributors, each member's part committed from their own account (branch -> pull request -> merge). `git shortlog -sne` lists authors. Never `git push --force` on a shared branch (we used `--force-with-lease` once to fix an author email).
- **Testing pyramid:** our tests are *integration tests* (whole app + real database); for more coverage you would add unit tests with Mockito for the service methods.


---

## E. Viva questions and answers

**How to practise:** in the HTML version click a question to reveal the answer. Say your own answer aloud *first*, then compare. Answers are intentionally short - that is how you should speak.

### E1. About the project and design


<details markdown="1">
<summary><b>Q1. Explain your project in one minute.</b></summary>

AnnaDaan connects food donors (restaurants, hostels, hotels) with NGOs. A donor posts surplus food with quantity, pickup place and expiry time. NGOs see what is available and request it. The donor accepts one NGO, and the donation moves Available -> Requested -> Accepted -> Collected. Everything updates live for all users and a dashboard shows servings rescued. Built with Spring Boot, Spring Security, Spring Data JPA and MySQL.

</details>



<details markdown="1">
<summary><b>Q2. Why did you choose this problem?</b></summary>

Food waste and hunger exist side by side, and the missing link is simple coordination - exactly what a small web platform can solve. It also let us use every required technology: REST, database operations, security and real-time updates.

</details>



<details markdown="1">
<summary><b>Q3. Who are the users of the system?</b></summary>

Three kinds: donors (post and manage food), NGOs (request and collect food), and public visitors who can only see the dashboard, leaderboard and available food.

</details>



<details markdown="1">
<summary><b>Q4. What makes your project different from a basic CRUD project?</b></summary>

Real login with roles and ownership checks, several NGOs competing for one donation with automatic reject of the others, real-time updates with targeted notifications, expiry handling, concurrency protection with row locks, a progress tracker, leaderboard, privacy of phone numbers, 10 integration tests and a Postman suite.

</details>



<details markdown="1">
<summary><b>Q5. What was the most difficult part?</b></summary>

Making accept safe: it updates several rows (this request, other requests, the donation) and two people may act at the same moment. We solved it with `@Transactional` plus a row lock. The second hardest was live updates through networks that block streams - solved with a polling fallback.

</details>



<details markdown="1">
<summary><b>Q6. Why four statuses? Who decides the transitions?</b></summary>

The problem statement defines Available, Requested, Accepted, Collected. The transitions are decided by `DonationService`: NGO request moves AVAILABLE -> REQUESTED, donor accept -> ACCEPTED, donor confirms pickup -> COLLECTED, donor rejects the last request -> back to AVAILABLE. Any other jump gives 409.

</details>



<details markdown="1">
<summary><b>Q7. Why is there a separate <code>collection_requests</code> table?</b></summary>

One donation can get many requests from different NGOs, and we must keep who asked, the message, and the donor's answer. Putting that inside `donations` would allow only one request. It is a one-to-many relationship, so it needs its own table.

</details>



<details markdown="1">
<summary><b>Q8. What happens to food that expires?</b></summary>

It disappears from the available list (`expiryTime > now` in the query) and can no longer be requested or accepted (409). We don't delete it - it stays for history and the "expired unclaimed" statistic.

</details>



<details markdown="1">
<summary><b>Q9. How would you scale this to a whole city?</b></summary>

Run several app instances behind a load balancer, move sessions to Redis (Spring Session), replace the in-memory live-event list by Redis pub/sub or a message broker, add pagination and indexes, use a managed MySQL with read replicas, and deploy with Docker.

</details>



<details markdown="1">
<summary><b>Q10. What would you add next?</b></summary>

SMS / email / push alerts, a map with distance to the pickup place, automatic matching of the nearest NGO, photos and a food-safety checklist, admin approval of NGOs, and cloud deployment.

</details>


### E2. Core Java


<details markdown="1">
<summary><b>Q11. Which OOP concepts did you use and where?</b></summary>

*Encapsulation*: entities have private fields with getters/setters. *Abstraction*: repositories are interfaces - we only say what we need. *Inheritance*: our custom exceptions extend `RuntimeException`; repositories extend `JpaRepository`. *Polymorphism*: Spring provides the implementation of a repository interface at runtime; lambdas such as `Predicate<Subscriber>` are passed as behaviour.

</details>



<details markdown="1">
<summary><b>Q12. Which collections did you use?</b></summary>

`List` for responses, `Set` / `EnumSet` for the open statuses (`OPEN`), `Map` for JSON payloads and for the pollers (`ConcurrentHashMap`), `Deque` (`ArrayDeque`) for the event history, and a concurrent `Set` for live subscribers. `EnumSet` is fast and memory-light for enum values.

</details>



<details markdown="1">
<summary><b>Q13. What are Java records and why use them for DTOs?</b></summary>

A record is a compact immutable class: you declare the fields and Java generates constructor, getters, `equals`, `hashCode`, `toString`. DTOs only carry data, so immutability and less boilerplate are perfect. (Entities are normal classes because JPA needs setters and a no-arg constructor.)

</details>



<details markdown="1">
<summary><b>Q14. Checked vs unchecked exceptions? Why are yours unchecked?</b></summary>

Checked exceptions must be caught or declared; unchecked (`RuntimeException`) need not. Ours extend `RuntimeException` so services stay clean, and Spring's `@Transactional` rolls back automatically on unchecked exceptions. One central `@RestControllerAdvice` handles them.

</details>



<details markdown="1">
<summary><b>Q15. Show me exception handling in your code.</b></summary>

Services throw `ResourceNotFoundException`, `ConflictException`, `BadRequestException`, `ForbiddenException`, `UnauthorizedException`. `GlobalExceptionHandler` maps each to a status code and a JSON body. `EventBroadcaster` also uses try/catch around `IOException` when writing to a closed browser connection.

</details>



<details markdown="1">
<summary><b>Q16. Where did you use streams / lambdas / Optional?</b></summary>

`.stream().map(DonationResponse::from).toList()` in services; `repository.findById(id).orElseThrow(...)` (Optional); `Predicate<Subscriber>` lambdas in `EventBroadcaster.sendWhere`; `removeIf` on the pollers map.

</details>



<details markdown="1">
<summary><b>Q17. Why <code>equals</code> and not <code>==</code> for ids like <code>donorId.equals(user.id())</code>?</b></summary>

Ids are `Long` objects. `==` compares references and can be false for equal numbers above the small-value cache; `equals` compares the values.

</details>



<details markdown="1">
<summary><b>Q18. Is <code>EventBroadcaster</code> thread-safe?</b></summary>

Many requests run in parallel threads, so yes: subscribers live in `ConcurrentHashMap.newKeySet()`, pollers in a `ConcurrentHashMap`, the sequence number is an `AtomicLong`, and the history `Deque` is modified inside `synchronized (history)`.

</details>



<details markdown="1">
<summary><b>Q19. What is an enum and why use it for status?</b></summary>

A fixed set of named constants. It prevents typos like "Acepted", gives compile-time safety, works in `switch`, and is stored as readable text in the database (`EnumType.STRING`).

</details>



<details markdown="1">
<summary><b>Q20. What does <code>final</code> mean in <code>private final DonationRepository donationRepository</code>?</b></summary>

The field can be assigned only once (in the constructor). It makes the injected dependency immutable and the class thread-safe regarding that field.

</details>


### E3. Spring Boot and Spring Core


<details markdown="1">
<summary><b>Q21. What is Spring Boot and why did you use it?</b></summary>

Spring Boot is an opinionated layer on Spring that auto-configures things: embedded Tomcat, JSON, database connection, security. We write business code, not setup. `./mvnw.cmd spring-boot:run` starts everything.

</details>



<details markdown="1">
<summary><b>Q22. Spring vs Spring Boot?</b></summary>

Spring is the framework (IoC container, MVC, data, security). Spring Boot adds starters, auto-configuration, embedded server and sensible defaults so a project starts in minutes.

</details>



<details markdown="1">
<summary><b>Q23. What does <code>@SpringBootApplication</code> do?</b></summary>

It combines `@Configuration` (this class can define beans), `@EnableAutoConfiguration` (configure beans based on the jars on the classpath), and `@ComponentScan` (find `@Component`/`@Service`/`@Repository`/`@RestController` classes in the package).

</details>



<details markdown="1">
<summary><b>Q24. What is IoC and Dependency Injection?</b></summary>

Inversion of Control: the framework creates and wires objects instead of our code calling `new`. Dependency Injection is how: Spring creates the beans at startup and passes them into constructors. `DonationController` needs `DonationService`, which needs the repositories - Spring builds the chain.

</details>



<details markdown="1">
<summary><b>Q25. Why constructor injection with <code>@Autowired</code>?</b></summary>

The dependencies are `final`, the object can never exist half-configured, and unit tests can pass mocks easily. (Since Spring 4.3 `@Autowired` on a single constructor is optional; we keep it because the guidelines ask for it and it makes the wiring explicit.)

</details>



<details markdown="1">
<summary><b>Q26. Difference between <code>@Component</code>, <code>@Service</code>, <code>@Repository</code>, <code>@Controller</code>?</b></summary>

All are beans found by component scan. `@Service` marks business logic, `@Repository` marks data access (and translates database exceptions), `@Controller`/`@RestController` marks web endpoints. The specialised ones document intent; `@Component` is the generic one (we use it on `EventBroadcaster`).

</details>



<details markdown="1">
<summary><b>Q27. <code>@Controller</code> vs <code>@RestController</code>?</b></summary>

`@RestController` = `@Controller` + `@ResponseBody`: return values are written as JSON instead of being treated as view names. `PageController` is a normal `@Controller` because it returns the Thymeleaf view `index`.

</details>



<details markdown="1">
<summary><b>Q28. What is a bean? What scope are your beans?</b></summary>

A bean is an object managed by Spring. Default scope is **singleton**: one shared instance. That is why our services must not keep per-request state in fields.

</details>



<details markdown="1">
<summary><b>Q29. What are starters and auto-configuration?</b></summary>

A starter is one dependency that pulls a tested set of libraries (e.g. `spring-boot-starter-data-jpa`). Auto-configuration then creates beans for them if they are on the classpath (DataSource, EntityManager, MVC, Jackson...). We override with `application.properties` or exclude one (we excluded `UserDetailsServiceAutoConfiguration`).

</details>



<details markdown="1">
<summary><b>Q30. What are profiles?</b></summary>

Named configurations. `application.properties` is the default (MySQL); `application-h2.properties` is loaded when `spring.profiles.active=h2` - in-memory database for quick demos. Env variables like `DB_PASSWORD` override values without changing code.

</details>



<details markdown="1">
<summary><b>Q31. What happens when the app starts?</b></summary>

`main` calls `SpringApplication.run`: Spring scans components, creates beans, connects to MySQL, Hibernate creates/updates tables (`ddl-auto=update`), Spring Security builds the filter chain, Tomcat starts on port 8080.

</details>



<details markdown="1">
<summary><b>Q32. Describe the life of an HTTP request in Spring MVC.</b></summary>

Tomcat receives it -> Spring Security filter chain (session, roles) -> `DispatcherServlet` -> handler mapping finds the controller method -> Jackson converts JSON to the DTO, `@Valid` validates -> controller calls the service -> service/repository/database -> result converted to JSON -> response. Errors are converted by `GlobalExceptionHandler`.

</details>



<details markdown="1">
<summary><b>Q33. What does <code>@Transactional</code> do?</b></summary>

Starts a database transaction when the method begins and commits when it ends normally; a `RuntimeException` triggers rollback. Needed because `accept` updates several rows that must succeed or fail together. `readOnly = true` marks read-only methods (small optimisation).

</details>



<details markdown="1">
<summary><b>Q34. What is <code>@Scheduled</code> and where do you use it?</b></summary>

It runs a method on a timer. `EventBroadcaster.heartbeat` runs every 15 s to send a ping so connections stay open. It needs `@EnableScheduling` on the main class.

</details>



<details markdown="1">
<summary><b>Q35. What is Maven and what is in <code>pom.xml</code>?</b></summary>

Maven is the build and dependency tool. `pom.xml` lists the parent, Java version, dependencies (starters, MySQL driver, H2, test libraries) and the Spring Boot plugin that builds the runnable jar. The wrapper (`mvnw`) downloads the right Maven automatically.

</details>


### E4. JPA, Hibernate and database


<details markdown="1">
<summary><b>Q36. What are ORM, JPA and Hibernate?</b></summary>

ORM maps Java objects to database rows. JPA is the standard (annotations and interfaces); Hibernate is the implementation that generates the SQL. Spring Data JPA sits on top and generates repository implementations.

</details>



<details markdown="1">
<summary><b>Q37. Explain <code>@Entity</code>, <code>@Id</code>, <code>@GeneratedValue</code>.</b></summary>

`@Entity` = this class is a table. `@Id` = the primary key. `@GeneratedValue(strategy = IDENTITY)` = the database generates it (AUTO_INCREMENT).

</details>



<details markdown="1">
<summary><b>Q38. <code>@ManyToOne</code> - explain with your example.</b></summary>

Many donations belong to one donor: `Donation.donor` with `@ManyToOne` and `@JoinColumn(name="donor_id")` creates the foreign key column. We only used the "many" side; we don't need `@OneToMany` lists because repositories query by `donorId`.

</details>



<details markdown="1">
<summary><b>Q39. EAGER vs LAZY fetching?</b></summary>

EAGER loads the related object with the entity; LAZY loads it only when accessed. We used EAGER because we always need the donor/NGO when we show a donation, and the dataset is small. With big data you would use LAZY with fetch joins to avoid slow queries.

</details>



<details markdown="1">
<summary><b>Q40. What is the N+1 problem? Do you have it?</b></summary>

One query for a list plus one more query per item. `DonationService.toResponse` runs a count query per donation for "pending requests", so yes, a small N+1. Fix: one grouped query for all ids, or a projection. We accepted it at this scale and know the fix.

</details>



<details markdown="1">
<summary><b>Q41. Derived query, JPQL and native SQL - difference?</b></summary>

Derived: Spring builds the query from the method name (`findByDonationIdAndStatus`). JPQL: query over entities with `@Query` (`select new ...LeaderboardEntry(...)`). Native: raw SQL. We use the first two; they are database-independent.

</details>



<details markdown="1">
<summary><b>Q42. What does <code>ddl-auto</code> do? What values exist?</b></summary>

Tells Hibernate what to do with the schema: `none`, `validate`, `update` (add missing tables/columns - our default), `create`, `create-drop`. `update` is for development; production uses migration tools (Flyway/Liquibase).

</details>



<details markdown="1">
<summary><b>Q43. Why <code>EnumType.STRING</code> instead of <code>ORDINAL</code>?</b></summary>

ORDINAL stores 0,1,2... - if someone reorders or inserts an enum value, old data silently changes meaning. STRING stores the name, readable and safe.

</details>



<details markdown="1">
<summary><b>Q44. Which keys and constraints do you have?</b></summary>

Primary keys on every table; foreign keys (`donor_id`, `accepted_ngo_id`, `donation_id`, `ngo_id`); unique keys on donor email, NGO email and NGO registration number; `NOT NULL` columns; `CHECK (quantity > 0)`; an index on `donations.status`.

</details>



<details markdown="1">
<summary><b>Q45. What are ACID properties?</b></summary>

Atomicity (all or nothing), Consistency (rules/constraints stay valid), Isolation (parallel transactions don't see each other's half work), Durability (committed data survives a crash). `@Transactional` gives us atomicity for multi-row updates.

</details>



<details markdown="1">
<summary><b>Q46. Pessimistic vs optimistic locking - why pessimistic?</b></summary>

Optimistic locking lets everyone proceed and detects a conflict at the end (version column), good when conflicts are rare. Pessimistic locks the row first (`SELECT ... FOR UPDATE`). Conflicts on a hot donation are likely and the operation touches several tables, so a short pessimistic lock is simpler and safe.

</details>



<details markdown="1">
<summary><b>Q47. Are your tables normalised?</b></summary>

Yes, roughly third normal form: users, donations and requests are separate; no repeated groups; each non-key column depends on its table's key. Donor name is not copied into donations - it is reached through the foreign key.

</details>



<details markdown="1">
<summary><b>Q48. Write the SQL for "total collected servings per NGO".</b></summary>

`SELECT n.name, SUM(d.quantity) FROM donations d JOIN ngos n ON n.id = d.accepted_ngo_id WHERE d.status = 'COLLECTED' GROUP BY n.id, n.name ORDER BY 2 DESC;` - this is what our leaderboard query does in JPQL.

</details>



<details markdown="1">
<summary><b>Q49. Why <code>LocalDateTime</code> for the expiry?</b></summary>

It's the simple Java type for a date and time without time zone, and maps to `DATETIME`. The server clock decides "now". For several regions we would store UTC (`Instant`).

</details>



<details markdown="1">
<summary><b>Q50. How are passwords stored?</b></summary>

Only as a BCrypt hash in `password_hash`. You can check in MySQL: `SELECT LEFT(password_hash, 20) FROM donors;` shows `$2a$10$...`, not the password.

</details>


### E5. REST API design


<details markdown="1">
<summary><b>Q51. What is REST? What are the main verbs?</b></summary>

An architectural style where resources are identified by URLs and manipulated with HTTP verbs: GET reads, POST creates, PUT updates/replaces, DELETE removes. Data is usually JSON and each request carries all it needs.

</details>



<details markdown="1">
<summary><b>Q52. Why POST for <code>/request</code> and PUT for <code>/status</code>?</b></summary>

`POST /api/donations/{id}/request` *creates* a new collection request. `PUT /api/donations/{id}/status` *updates* the state of an existing donation. PUT is idempotent in spirit: sending the same target state again doesn't change anything more.

</details>



<details markdown="1">
<summary><b>Q53. Which HTTP status codes do you return and when?</b></summary>

200 OK, 201 Created (after POST), 400 Bad Request (validation / invalid input), 401 Unauthorized (not logged in), 403 Forbidden (wrong role / not owner), 404 Not Found, 409 Conflict (valid request but wrong state or duplicate), 500 for unexpected errors.

</details>



<details markdown="1">
<summary><b>Q54. 400 vs 409?</b></summary>

400: the request itself is invalid (empty name, expiry in the past). 409: the request is valid but conflicts with the current state (accepting a donation that is not REQUESTED, duplicate email).

</details>



<details markdown="1">
<summary><b>Q55. What is a DTO and why not return entities?</b></summary>

A Data Transfer Object shaped for the API. Returning entities would leak the password hash, couple the API to table design, and could trigger lazy-loading problems. DTOs also let us hide phone numbers until acceptance.

</details>



<details markdown="1">
<summary><b>Q56. How does validation work?</b></summary>

Annotations on the request records (`@NotBlank`, `@Email`, `@Size`, `@Min`, `@Pattern`) and `@Valid` on the controller parameter. If a rule fails Spring throws `MethodArgumentNotValidException`, our handler returns 400 with a `fieldErrors` map.

</details>



<details markdown="1">
<summary><b>Q57. Is your API stateless? You use sessions.</b></summary>

Resource handling is stateless, but authentication state is kept server-side in the session (cookie `JSESSIONID`) - a deliberate choice for a browser app. A pure stateless REST API would use tokens (JWT). We know the trade-off.

</details>



<details markdown="1">
<summary><b>Q58. Is there pagination / versioning?</b></summary>

Not yet - lists are small. We would add `Pageable` (page, size) and `/api/v1/...` for a public API.

</details>


### E6. Security


<details markdown="1">
<summary><b>Q59. Authentication vs authorization?</b></summary>

Authentication: *who are you?* (login with email + password). Authorization: *what may you do?* (roles DONOR / NGO, ownership of a donation).

</details>



<details markdown="1">
<summary><b>Q60. How does your login work?</b></summary>

`AuthService` finds the user by email and checks `passwordEncoder.matches(password, hash)`. On success we build an `Authentication` with `ROLE_DONOR` or `ROLE_NGO`, put it in the `SecurityContext` and save it in the HTTP session. The browser keeps the `JSESSIONID` cookie, and Spring Security restores the user on every request.

</details>



<details markdown="1">
<summary><b>Q61. What is BCrypt and why not MD5/SHA-256?</b></summary>

BCrypt is a slow, salted, adaptive password hash. The random salt means equal passwords get different hashes (no rainbow tables), and the cost factor makes brute-force expensive. MD5/SHA are fast, designed for checksums - attackers can try billions per second.

</details>



<details markdown="1">
<summary><b>Q62. Session vs JWT - why session?</b></summary>

For a browser app on one server a session cookie is simple, can be invalidated instantly (logout), and the cookie is `HttpOnly` so JavaScript cannot read it. JWT suits mobile apps and many servers but is harder to revoke.

</details>



<details markdown="1">
<summary><b>Q63. 401 vs 403?</b></summary>

401: we don't know who you are (not logged in / bad credentials). 403: we know you, but your role or ownership doesn't allow the action. Both come as JSON from our custom entry point and access-denied handler.

</details>



<details markdown="1">
<summary><b>Q64. How do you stop a donor from changing another donor's donation?</b></summary>

Two layers: role rules in `SecurityConfig` (only DONOR may call status APIs) and an ownership check in `DonationService.assertOwner`. The donor id is taken from the login, never from the request body, so it can't be spoofed. This protects against IDOR.

</details>



<details markdown="1">
<summary><b>Q65. What is CSRF? Why did you disable it?</b></summary>

CSRF is a malicious site making your browser send an authenticated request. We disabled the token check because our API is used only by our own page. For production we would enable CSRF tokens or at least set the session cookie's `SameSite` attribute explicitly.

</details>



<details markdown="1">
<summary><b>Q66. How do you defend against XSS?</b></summary>

Every value inserted into the page goes through `esc()` (HTML escaping) before `innerHTML`; JSON responses are returned as data, not HTML.

</details>



<details markdown="1">
<summary><b>Q67. And SQL injection?</b></summary>

We never concatenate SQL. Spring Data / JPQL use bound parameters, so user input can't change the query.

</details>



<details markdown="1">
<summary><b>Q68. What is <code>hasRole("DONOR")</code> and the <code>ROLE_</code> prefix?</b></summary>

Spring checks authorities named `ROLE_DONOR`. `hasRole("DONOR")` adds the prefix automatically; our login grants `ROLE_` + the role name.

</details>



<details markdown="1">
<summary><b>Q69. Explain the Spring Security filter chain.</b></summary>

A chain of servlet filters in front of every request: load the security context from the session, check the URL against our `authorizeHttpRequests` rules, and call our entry point (401) or access-denied handler (403) on failure. Rules are matched top to bottom, first match wins.

</details>



<details markdown="1">
<summary><b>Q70. Why did you exclude <code>UserDetailsServiceAutoConfiguration</code>?</b></summary>

Boot would otherwise create a default user with a random password printed in the log. We have our own login, so we switch it off.

</details>



<details markdown="1">
<summary><b>Q71. What security weaknesses remain?</b></summary>

No rate limiting / account lockout on login, no HTTPS in the demo, the session id isn't rotated at login (session fixation), CSRF protection is off, no email verification or password reset. See section G for how we would fix each.

</details>


### E7. Real-time updates


<details markdown="1">
<summary><b>Q72. How do users see changes without refreshing?</b></summary>

Each page keeps one Server-Sent Events connection open. After every committed change the server pushes a message; the page reloads what it shows, and the concerned user gets a pop-up.

</details>



<details markdown="1">
<summary><b>Q73. SSE vs WebSocket vs polling vs long polling?</b></summary>

*Polling*: browser asks every few seconds - simple but wasteful and slow. *Long polling*: request waits until news arrives. *SSE*: one open HTTP connection, server -> browser only, auto-reconnect. *WebSocket*: two-way channel - best for chat. We only need server -> browser, so SSE is the simplest fit.

</details>



<details markdown="1">
<summary><b>Q74. What does an SSE message look like?</b></summary>

Plain text over `Content-Type: text/event-stream`: `event:notify` newline `data:{"message":"..."}` and a blank line. The browser's `EventSource` parses it and fires events by name (`change`, `notify`, `presence`).

</details>



<details markdown="1">
<summary><b>Q75. Why send messages only after commit?</b></summary>

If we pushed before the commit, the page could reload and read the old data. `afterCommit` guarantees the database already contains the change.

</details>



<details markdown="1">
<summary><b>Q76. Who receives which message?</b></summary>

`change` (type + id, no personal data) goes to everybody. `notify` goes only to the concerned user (`notifyUser`) or all users of a role (`notifyRole`, e.g. NGOs for "new food"). The server knows the viewer because the SSE request carries the session cookie.

</details>



<details markdown="1">
<summary><b>Q77. What is the heartbeat for?</b></summary>

A ping comment every 15 s keeps the connection alive through proxies that close idle connections, and lets the server detect and remove dead connections.

</details>



<details markdown="1">
<summary><b>Q78. What is the fallback and why does it exist?</b></summary>

If no `hello` arrives within 4 seconds, the page assumes a proxy is buffering the stream (we saw this with Cloudflare quick tunnels) and polls `/api/events/poll` every 2 s. The same events are kept in a history with sequence numbers, so polling returns exactly what SSE would have delivered.

</details>



<details markdown="1">
<summary><b>Q79. What happens if the server restarts or the connection drops?</b></summary>

`EventSource` reconnects by itself; on reconnect the page reloads its data to catch up. Data is safe in MySQL. Sessions are in memory, so users must log in again after a restart.

</details>



<details markdown="1">
<summary><b>Q80. How would you scale the live updates to several servers?</b></summary>

Subscribers live in one server's memory, so a message published on server A wouldn't reach users on server B. Put a Redis pub/sub channel or a message broker in the middle and have every server broadcast what it receives.

</details>



<details markdown="1">
<summary><b>Q81. Could this leak data?</b></summary>

`change` events contain only a type and an id. Personal messages are routed by role and user id on the server; the browser never decides who receives what. Details still need an authorised API call.

</details>


### E8. Testing and tools


<details markdown="1">
<summary><b>Q82. How did you test the application?</b></summary>

10 integration tests (7 for registration, login, roles, the full request-accept-collect flow, rules, ownership; 3 for real-time with real HTTP connections), a Postman collection (22 requests, 27 assertions incl. negative tests) and manual testing in the browser.

</details>



<details markdown="1">
<summary><b>Q83. What does MockMvc do? And <code>RANDOM_PORT</code>?</b></summary>

MockMvc calls the controllers without a real network, fast. `webEnvironment = RANDOM_PORT` starts the real server on a random port so tests can open real HTTP connections - needed for the live-stream test.

</details>



<details markdown="1">
<summary><b>Q84. Why do tests use H2 and not MySQL?</b></summary>

H2 in MySQL mode is in-memory, needs no installation and runs in seconds, so anyone can run `mvnw test`. Our SQL is standard; for the demo we run the app against real MySQL.

</details>



<details markdown="1">
<summary><b>Q85. What negative tests do you have?</b></summary>

Expired expiry time (400), posting food without login (401), wrong password (401), an NGO posting food (403), duplicate emails (409), skipping a status (409), non-owner donor (403).

</details>



<details markdown="1">
<summary><b>Q86. How do you run the tests?</b></summary>

`.\mvnw.cmd test` (Windows) or `./mvnw test`. The wrapper downloads Maven if needed.

</details>



<details markdown="1">
<summary><b>Q87. What is a test pyramid? Where are you?</b></summary>

Many unit tests, fewer integration tests, few end-to-end tests. We have mostly integration tests (the highest value for the least effort). With more time we'd add Mockito unit tests for `DonationService` rules and measure coverage (JaCoCo).

</details>


### E9. Git and teamwork


<details markdown="1">
<summary><b>Q88. How did you collaborate?</b></summary>

One GitHub repository, five contributors. Each member worked on their own part, committed from their own account, and merged by pull request (or rebased on `main`). The commit history shows who did what.

</details>



<details markdown="1">
<summary><b>Q89. What is the difference between merge and rebase?</b></summary>

Merge joins two histories with a merge commit; rebase replays your commits on top of the latest `main` for a straight history. We used `git pull --rebase` before pushing.

</details>



<details markdown="1">
<summary><b>Q90. Why <code>--force-with-lease</code>, and why never <code>--force</code>?</b></summary>

A normal force-push can erase teammates' work. `--force-with-lease` refuses if the remote changed since you last fetched. We used it once to correct a wrong author email on three commits.

</details>



<details markdown="1">
<summary><b>Q91. What is in <code>.gitignore</code> and why?</b></summary>

`target/` (build output), IDE folders. Secrets and generated files must not be in the repository. The MySQL password isn't committed - it comes from `DB_PASSWORD`.

</details>



<details markdown="1">
<summary><b>Q92. Why isn't a contributor showing in the graph?</b></summary>

GitHub links a commit to an account by the commit's e-mail address; if the e-mail isn't a verified address on that account, the commit stays "not linked". Fix by adding and verifying the e-mail (old commits link retroactively).

</details>


### E10. "What if..." scenarios


<details markdown="1">
<summary><b>Q93. What if two NGOs click Request at the same moment?</b></summary>

Both are stored (a donation can have many requests) - the row lock makes them run one after the other. If the donor has already accepted another NGO in between, the second request gets 409.

</details>



<details markdown="1">
<summary><b>Q94. What if two users change the same donation at the same time?</b></summary>

The row lock serialises them; the second re-reads the real status and either succeeds or gets a clear 409. Both screens show the final state through the live update.

</details>



<details markdown="1">
<summary><b>Q95. What if the NGO never collects the food?</b></summary>

Not handled automatically today - the donation stays ACCEPTED. We'd add a timeout that reopens it, plus a way for the donor to cancel the acceptance.

</details>



<details markdown="1">
<summary><b>Q96. What if the database is down?</b></summary>

Requests fail with 500 and the page shows an error toast. In production we'd add health checks (Actuator), retries and monitoring.

</details>



<details markdown="1">
<summary><b>Q97. What if the donor registers twice with the same email?</b></summary>

The service checks first and returns 409; the database unique key is the final safety net (`DataIntegrityViolationException` is also mapped to 409).

</details>



<details markdown="1">
<summary><b>Q98. How would you deploy it?</b></summary>

`./mvnw package` builds one runnable jar; run it with `java -jar` or in a Docker container on a cloud VM; use a managed MySQL; pass `DB_URL`, `DB_USER`, `DB_PASSWORD` as environment variables; put HTTPS in front.

</details>



<details markdown="1">
<summary><b>Q99. Why is there a Maven wrapper in the repo?</b></summary>

So anyone (teammates, judges) can build and run with only a JDK - no need to install Maven.

</details>



<details markdown="1">
<summary><b>Q100. Is the code ready for production?</b></summary>

It is a solid MVP. Before production we would add HTTPS, CSRF/SameSite, login rate limiting, pagination, database migrations, monitoring and Redis for sessions and live events.

</details>


---

## F. Live-change drills (judges often ask "add this quickly")

Do at least **two** of these on your laptop. After each: run `.\mvnw.cmd test` and try it in the browser. Revert with `git checkout .` when finished.

**Drill 1 - Add a field `contactPerson` to donors** (touches every layer)
1. `model/Donor.java`: add `@Column(length = 100) private String contactPerson;` + getter/setter.
2. `dto/DonorRequest.java`: add `String contactPerson` (optional) - `dto/DonorResponse.java`: add it and fill it in `from`.
3. `service/DonorService.java`: `d.setContactPerson(r.contactPerson());` in `register`.
4. `database/schema.sql`: add `contact_person VARCHAR(100)` to `donors` (Hibernate `update` adds the column automatically).
5. `templates/index.html`: add an input `name="contactPerson"` to the donor register form.

**Drill 2 - Change the minimum password length to 8**
`dto/DonorRequest.java` and `dto/NgoRequest.java`: `@Size(min = 8, ...)` + message text; `index.html`: `minlength="8"` on both password inputs. (Existing tests use `secret123` = 9 characters, still valid.)

**Drill 3 - New endpoint: food expiring in the next 60 minutes**
1. `DonationRepository`: `List<Donation> findByStatusInAndExpiryTimeBetweenOrderByExpiryTimeAsc(Collection<DonationStatus> s, LocalDateTime from, LocalDateTime to);`
2. `DonationService`: `expiringSoon()` using `OPEN`, `now`, `now.plusMinutes(60)`, mapped with `toResponse`.
3. `DonationController`: `@GetMapping("/expiring-soon")` returning it. **Put it above `/{id}`** or give it a clear path so it doesn't clash.
4. `SecurityConfig`: add `"/api/donations/expiring-soon"` to the public `GET` matchers (otherwise 401).

**Drill 4 - Let a donor delete their own AVAILABLE donation**
1. `DonationService.delete(donationId, donorId)`: `lock`, `assertOwner`, status must be `AVAILABLE` (else 409), `donationRepository.delete(...)`, `events.change("DONATION_DELETED", id)`.
2. `DonationController`: `@DeleteMapping("/{id}")` returns 204.
3. `SecurityConfig`: `.requestMatchers(HttpMethod.DELETE, "/api/donations/*").hasRole("DONOR")`.

**Drill 5 - Real-time timings**
Heartbeat: `@Scheduled(fixedRate = 15000)` in `EventBroadcaster`. Fallback timeout 4000 ms and polling interval 2000 ms in `app.js` (`connectEvents`, `startPolling`). Pop-up duration 7000 ms (`toast(..., 7000)`).

**Drill 6 - See the SQL Hibernate runs**
`application.properties`: `spring.jpa.show-sql=true` -> restart, post a donation, read the `insert into donations ...` lines in the console.

**Drill 7 - Change port or database**
`server.port=8081`, or environment variables `DB_URL`, `DB_USER`, `DB_PASSWORD` (PowerShell: `$env:DB_PASSWORD="..."`).

---

## G. Weak points - know them, answer calmly

| Weak point | Honest answer and the fix |
|---|---|
| Live-event connections are kept in one server's memory | Fine for one instance. With several servers use Redis pub/sub or a message broker. |
| `toResponse` runs a count query per donation (N+1) | Acceptable at our size; fix with one grouped query or a projection. |
| No pagination on lists | Lists are small now; add `Pageable` (page + size). |
| CSRF protection is disabled | The API is used only by our own page. For production enable CSRF tokens and set `server.servlet.session.cookie.same-site=lax` explicitly (browsers treat a missing attribute as Lax today, but it should be explicit). |
| Session id is not rotated at login (session fixation) | Call `request.changeSessionId()` before saving the security context, or use Spring's `AuthenticationManager` flow which does it. |
| No login rate limiting / lockout | Add a failed-attempt counter or Spring `bucket4j`/gateway rate limit. |
| No email verification / password reset / password rules beyond length | Planned: email token flow, stronger rules. |
| `ddl-auto=update` instead of migrations | Fine for a hackathon; use Flyway or Liquibase in production. |
| Time is server local time (`LocalDateTime`) | Store UTC `Instant` and convert in the browser if users are in several zones. |
| Expiry is computed when reading; no background job | Simple and always correct; a scheduled job could add "expired" notifications. |
| Tests use H2 (MySQL mode), not a MySQL server | Keeps tests fast and runnable anywhere; **we run the app on MySQL manually before the demo** - do this once and be sure. |
| `FetchType.EAGER` on relations | OK at this size; switch to LAZY with fetch joins when data grows. |
| Sessions vanish on server restart | Spring Session with Redis or JDBC would keep them. |
| An accepted NGO can't be replaced, donor can't cancel | Not in the problem statement; add a timeout and a cancel action. |
| No images, map or notifications outside the browser | Future scope. |

---

## H. Cheat sheet

### Where is it in the code?

| Question | Answer |
|---|---|
| Where are passwords hashed? | `DonorService.register` / `NgoService.register` (`passwordEncoder.encode`), checked in `AuthService.authenticate` |
| Where is the status flow? | `DonationService.requestCollection`, `accept`, `reject`, `collect` |
| Where are roles enforced? | `security/SecurityConfig.filterChain` and ownership in `DonationService.assertOwner` |
| Where are errors turned into JSON? | `exception/GlobalExceptionHandler` |
| Where is validation? | the `dto/*Request` records (annotations) + `@Valid` in controllers |
| Where is the row lock? | `DonationRepository.findByIdForUpdate` (`@Lock(PESSIMISTIC_WRITE)`), used by `DonationService.lock` |
| Where is real-time? | `realtime/EventBroadcaster`, `controller/EventController`, `connectEvents()` in `app.js` |
| Where is the DB config? | `application.properties` (MySQL), `application-h2.properties` (in-memory) |
| Where is the leaderboard query? | `DonationRepository.topDonors` / `topNgos` (JPQL) |
| Where is the page served? | `PageController` -> `templates/index.html` |

### Annotations in one line each
`@SpringBootApplication` start + scan + auto-config - `@EnableScheduling` allow `@Scheduled` - `@Configuration` / `@Bean` define beans - `@Component` generic bean - `@Service` business logic - `@Repository` data access - `@RestController` JSON endpoints - `@RequestMapping` base URL - `@GetMapping` / `@PostMapping` / `@PutMapping` HTTP verb - `@PathVariable` `{id}` - `@RequestParam` `?x=` - `@RequestBody` JSON to object - `@Valid` run validation - `@AuthenticationPrincipal` logged-in user - `@Autowired` inject dependency - `@Transactional` one DB transaction - `@Entity` table - `@Id` / `@GeneratedValue` primary key - `@Column` column rules - `@ManyToOne` / `@JoinColumn` foreign key - `@Enumerated` enum storage - `@Query` custom query - `@Lock` row lock - `@RestControllerAdvice` global error handler - `@ExceptionHandler` one error mapping - `@EventListener` react to a Spring event - `@Scheduled` timer - `@SpringBootTest` / `@AutoConfigureMockMvc` / `@LocalServerPort` tests.

### HTTP status codes
200 OK - 201 Created - 400 Bad request - 401 Not logged in - 403 Not allowed - 404 Not found - 409 Conflict - 500 Server error.

### Commands
```
.\mvnw.cmd spring-boot:run                                              # run on MySQL
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=h2"              # run without MySQL
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"
.\mvnw.cmd test                                                         # 10 tests
git shortlog -sne                                                       # contributors
```

---

## I. Checklists

**The day before**
- [ ] Everyone has run the app and the tests on their own laptop at least once.
- [ ] The app runs on **MySQL** (not only H2) with your password in `DB_PASSWORD`.
- [ ] Accounts for the demo are registered (1 donor, 2 NGOs); credentials written down.
- [ ] Two different browsers installed/logged in; Postman collection imported; Workbench open.
- [ ] `presentation/AnnaDaan_Presentation.pptx` opened once on the presenting laptop; screenshots refreshed with your own data if you like.
- [ ] Each person can explain their part (section D) in 2 minutes without notes.
- [ ] Charger, HDMI adapter, phone hotspot as backup.

**10 minutes before**
- [ ] App running, page loads, "Live - N online" badge shows.
- [ ] Both browsers logged in on the right tabs; zoom 110-125%.
- [ ] Close extra tabs/notifications. Silence phones.

**During the viva**
- [ ] Listen to the full question, pause one second, answer the question that was asked.
- [ ] Say "why" with every "what".
- [ ] If you don't know, say so and explain what you do know. Pass questions about another part to its owner.
