# Common SSE Core Implementation Plan — Five Review Steps

> For agentic workers: use superpowers:executing-plans sequentially. Stop after each numbered step for stakeholder review. Do not commit/push or advance on silence. This is a high-level plan; Step 1 must settle open parameters and transport behavior before later implementation.

Language: English, following the repository documentation convention.

**Goal:** Build the one-instance common SSE core for later chat, notification and banner integration.

**Architecture:** Spring MVC streaming, an in-memory connection registry, bounded outgoing work and best-effort delivery. Business owners call the service after committing persistent data. No production stream endpoint is opened until real authentication/session integration is available.

**Tech stack:** existing Java 25, Spring Boot 4.2.0, Spring MVC/SseEmitter, Gradle and local tests; no WebFlux, Redis, RabbitMQ, application events or @Async.

**Spec:** [ARCH-001 v0.8 §5.7.4](ARCH-001-kien-truc-va-skeleton.md), [ADR-002](../adr/ADR-002-four-layer-backend-modules.md), [ADR-003](../adr/ADR-003-backend-implementation-decisions.md), and the stakeholder's SSE discussion.

## Global constraints

- Five steps only, each with an independently reviewable result and a mandatory pause.
- One backend instance; multiple tab/device connections per user; frontend eventually opens one stream per tab.
- Heartbeat is an SSE comment ping every 25 seconds, per ARCH.
- Persistent data remains authoritative. No durable SSE log, guaranteed delivery or automatic Last-Event-ID replay is promised.
- Do not wrap SSE frames in ApiResponse. JSON errors before streaming follow the existing envelope at later HTTP integration.
- All account/session/JWT checks, production GET /api/v1/stream and FE code remain outside this plan.
- No fake production principal, permissive AccountGate or placeholder business module.
- Tests and fixtures stay local/ignored per the stakeholder's existing preference; no live provider or user DB use.
- Slow-client queue overflow is approved: disconnect only the overloaded connection; frontend reconnects and resynchronizes from authoritative APIs. The stakeholder requested all technical resource parameters be environment-backed like max-connections. They are now bound/validated with tunable initial defaults below; these are not measured capacity or final quantitative NFRs.

## Planned file responsibilities

| Location | Responsibility |
| --- | --- |
| common.dto.sse.SseMessage | Event name and caller-provided DTO payload |
| common.config.properties.SseProperties | Validated technical connection/queue/lifecycle settings |
| common.config.SseConfiguration | Wire transport resources and lifecycle without enabling a public endpoint |
| common.service.interfaces.SseService | Owner-facing open/send/sendToAll/broadcast/isOnline contract |
| common.service.impl.SseServiceImpl | Coordinate registry and outgoing delivery |
| common.web.sse.* | Focused connection/registry/encoding/dispatch/heartbeat helpers, introduced only when needed |
| application.yml, .env.example | Approved parameters only; .env remains private |
| src/test, src/integrationTest as needed | Local-only deterministic and real HTTP transport checks |

Step 1 fixes the contract/readiness boundaries below. Runtime helpers are introduced only when their owning Step 2-4 implementation needs them; no empty helper packages are created now.

## Review focus

- A slow client must not create unbounded queues or block business callers/heartbeat globally: owned by Step 3.
- Sending before MVC initializes its emitter must not bypass application memory budgets via framework buffering: validate the actual installed Spring transport in Steps 1, 3 and 5.
- Simultaneous open/close must preserve global and per-user capacity accounting: owned by Step 2.
- Concurrent send/timeout/error/shutdown callbacks must not leak or remove another connection: owned by Steps 2 and 4.
- Missed events, duplicate recipient IDs and reconnect must not imply durable/exactly-once delivery: owned by Steps 3 and 5 and the handoff documentation.

## Step 1 — Agree contracts and configuration

- [x] Define generic SseMessage<T> with safe case-sensitive ASCII event names and nullable DTO data, and SseService open/send/sendToAll/broadcast/isOnline contracts. User IDs come from trusted server callers, not authentication by ID alone. No SseService implementation/bean is introduced.
- [x] Configure connection lifetime, per-user/global caps, pending event/byte budgets, event size, send concurrency, heartbeat, initialization deadline and shutdown grace through environment-backed properties. Initial defaults are implemented for review, not measured capacity.
- [x] Overflow policy chosen by the stakeholder: disconnect the overloaded connection and recover via frontend reconnect/API synchronization. Do not silently drop the oldest event while keeping the stream apparently healthy. This does not promise preservation/replay of every SSE event; business data must already be committed.
- [x] Inspect Spring 7.1 source and characterize readiness over real loopback HTTP: afterConcurrentHandlingStarted can send a committed first frame and another later frame on the same response. The state/readiness/ownership design below prevents pre-initialization business writes; runtime bounds and blocked-write termination still require Step 3/5 proof.
- [x] Finish name validation/DTO JSON tests and loopback HTTP readiness/error tests. Explicit JSON pre-stream errors and no envelope after response commit required an ApiExceptionHandler fix. No production endpoint, event catalog, fake principal or runtime transport implementation is added.

**Evidence/review:** property validation, safe event framing and a reviewed parameter table/transport decision. Pause before Step 2.

## Step 2 — Connection registry and lifecycle

- [x] Implement unique connection identities and multiple connections per user.
- [x] Make global/per-user capacity reservation and release atomic.
- [x] Model readiness/closing as needed by the transport decision; avoid an unbounded pre-initialization path.
- [x] Make timeout/error/completion removal idempotent. Removing one tab must not remove other tabs; isOnline means a registered live connection, not guaranteed human presence.

**Evidence/review:** concurrent last-slot acquisition, multi-tab separation, repeated cleanup and a fresh reconnect. Pause before Step 3.

## Step 3 — Bounded outgoing delivery

- [x] Encode a stable DTO payload for framing/byte-budget accounting; do not retain a mutable caller payload without a defined snapshot rule.
- [x] Implement send/sendToAll/broadcast with per-connection ordering and duplicate-recipient handling.
- [x] Enforce the approved pending-event/byte limits and send-concurrency cap across the actual pipeline, including transport initialization.
- [x] Apply the approved overflow/failure policy; a slow connection must not serialize unrelated users' delivery or block the business caller on network writes.
- [x] Keep persistent transaction ownership with callers: SSE service does not turn an uncommitted write into a safe event.

**Evidence/review:** two connections for one user, isolated users, ordering, mutation after enqueue, full queue, oversized payload, stalled transport and failed writes. Pause before Step 4.

## Step 4 — Heartbeat, cleanup and shutdown

- [x] Wire the 25-second comment heartbeat using lifecycle-managed resources; do not add unrelated business jobs.
- [x] Route heartbeat through per-connection bounded work; coalesce idle comments and disclose that all-worker saturation can still delay everyone.
- [x] Remove expired/dead connections safely alongside concurrent send/open/close.
- [x] Stop admission and dispose scheduler/dispatch resources on shutdown within the approved grace behavior; do not claim cancellation can forcibly unblock every network write without transport evidence.
- [x] Provide lightweight operational counts for active connections, failed sends and overflows; no payload/token logging.

**Evidence/review:** controlled-clock/scheduler tests, heartbeat framing, expiry, concurrent cleanup and repeated shutdown. Pause before Step 5.

## Step 5 — Verification and integration handoff

- [ ] Verify real SSE framing/lifecycle over local HTTP using test-only fixtures; include initial readiness and disconnect/slow-reader scenarios, not only mocked emitter.send calls.
- [x] Inspect the fresh production JAR for private/test artifacts and confirm no production stream/probe endpoint was introduced.
- [ ] Run the relevant full build/unit/HTTP/architecture suite. Run isolated PostgreSQL tests for final regression when Docker is available; report missing prerequisites honestly rather than substituting mocks.
- [x] Document configuration, bounds, one-instance limitations and actual evidence; explicitly report the absence of runtime/load measurements.
- [x] Hand off authenticated endpoint/session revocation to user integration, fetch/parser/reconnect/resync to FE, and post-commit payload ownership to chat/notification/banner modules.

**Acceptance commands from source/backend:** .\gradlew.bat clean build integrationTest; git diff --check; inspect the production JAR for private/test artifacts. Keep tests local under current ignore policy.

**Evidence/review:** results and limitations, parameter reference and pending-integration list. Stop for final stakeholder review; do not implement the deferred integrations.

## Current status

Steps 1-4 have been implemented and reviewed by the stakeholder. Step 5 source review, production packaging/artifact checks and integration documentation are ready for review. The user explicitly requested code-only work and no tests unless asked: real HTTP/concurrency/shutdown/load and full regression checks remain unverified. No production stream endpoint or account/session/FE integration is supplied.

### Historical Step 1 source audit

- ResponseBodyEmitter stores early sends in an internal LinkedHashSet until initialize(handler); bounding an application queue alone does not bound this pre-initialization buffer.
- ResponseBodyEmitterReturnValueHandler constructs the DeferredResult with emitter.getTimeout(), starts deferred processing and then initializes the handler. The emitter timeout must not be described as a guaranteed abort deadline for every blocked network write.
- DispatcherServlet invokes the afterConcurrentHandlingStarted interceptor path after the handler adapter returns. A readiness bridge using this lifecycle is a candidate for keeping business messages queued until the transport is initialized; it still requires a real HTTP regression test before adoption.
- Do not use reflection into Spring private fields, arbitrary sleeps, or extendResponse alone as proof that initialization finished.
- This is source inspection, not a successful runtime transport test or a capacity benchmark. Later Steps 3/5 must verify readiness, blocked writes and end-to-end memory budgets.

The stakeholder subsequently requested all remaining technical parameters follow the same environment-backed approach. All values require restart and do not hot reload. Positive counts/byte budgets, millisecond-representable positive durations, timing relationships, event-to-queue fit and total-byte overflow are validated. Defaults are adjustable starting values, not performance claims. Event/service contracts and the readiness design have now also been completed for Step 1 review; runtime enforcement remains later work.

### Approved overflow policy and deferred recovery handoff

- Close only the overloaded connection and release registry/queue capacity idempotently; other tabs/devices remain connected.
- Dropping its transient queued SSE frames on closure is not durable replay. Recover only business data actually retained and queryable through authorized owner APIs.
- Reading the API and only then opening SSE creates a gap in which new changes may be missed. Recovery must include a gap-aware handoff, not a blind fetch-then-connect sequence.
- Candidate for later FE integration: establish a ready SSE connection, temporarily stage incoming updates in a bounded buffer while fetching current/missing business data, then reconcile by appropriate IDs/versions. Repeated state updates (banner/unread counts) need ordering/version or invalidation rules; ID-only deduplication is not sufficient for every event type.
- Another option is API read, reconnect/readiness, then an additional API catch-up. The exact protocol is still a later integration design, not implemented or claimed lossless here.
- Reconnect uses bounded backoff/jitter and authorized APIs. Database is authoritative; ephemeral events without persistent business data are not recoverable merely by reconnecting.
- No production stream endpoint, frontend code, DB event queue or new dependency is introduced by this decision.

### Step 1 resource configuration implemented

- `SSE_MAX_CONNECTIONS=500`
- `SSE_MAX_CONNECTIONS_PER_USER=5`
- `SSE_CONNECTION_TIMEOUT=30m`
- `SSE_INITIALIZATION_TIMEOUT=10s`
- `SSE_HEARTBEAT_INTERVAL=25s`
- `SSE_MAX_PENDING_EVENTS_PER_CONNECTION=64`
- `SSE_MAX_PENDING_BYTES_PER_CONNECTION=262144`
- `SSE_MAX_EVENT_BYTES=16384`
- `SSE_SEND_CONCURRENCY=16`
- `SSE_SHUTDOWN_GRACE=10s`

Pending event count/bytes include retained pre-ready, queued and in-flight frames. Both caps apply. A frame budget counts the complete UTF-8 SSE frame. The default logical pending-frame ceiling is 125 MiB across 500 streams, excluding object/queue/serialization/emitter/network overhead; it is not a heap guarantee. Heartbeat and initialization deadline must be shorter than connection timeout. No unsupported write-abort-timeout setting is exposed.

Tests load actual YAML with fake env imports and cover default/override, invalid numbers, duration precision/overflow, timing consistency, byte-budget boundaries and reducing the global cap independently. Runtime resource enforcement, readiness and real SSE transport/load tests remain later work.

### Step 1 contract and transport decision — 2026-12-05

- SseMessage<T> is an internal holder, not an ApiResponse or durable event record. A name starts with an ASCII letter and continues with ASCII letters/digits/dot/underscore/hyphen; names are case-sensitive and not trimmed. Null DTO data is allowed as a refresh signal.
- Wire format: type goes in event, only payload JSON goes in data. A null payload must become the JSON literal null, not a Java null passed blindly to emitter.send. JSON escapes embedded CR/LF; payloads may be Unicode.
- Message payloads must be DTOs. The holder is immutable but does not deep-copy a mutable object graph; a bounded encoder must snapshot before enqueueing. No runtime proof of arbitrary DTO/entity graphs is claimed.
- SseService retains ARCH methods. open reserves capacity and returns a PREPARING emitter for MVC, not a ready/authenticated connection. Per-user refusal is business 429; global exhaustion 503. isOnline requires a ready nonclosed connection. sendToAll must avoid duplicate recipient fan-out; no SSE receipt/processing acknowledgement or replay is promised.

Runtime responsibility map (classes below are future implementation, not created now):

| Location | Responsibility |
| --- | --- |
| common.sse.SseConnectionRegistry / ManagedSseConnection | Admission accounting, unique identity, PREPARING/ACTIVE/CLOSING/CLOSED and bounded retained work |
| common.sse.ManagedSseEmitter | Controlled write boundary, guarding every direct public write overload; only the internal writer may send prepared frames |
| common.web.sse.SseHttpLifecycleBridge | Correlate server-created emitter/connection via request attributes; activate after MVC handler initialization only when state is still PREPARING |
| common.sse.SseFrameEncoder | Bounded UTF-8 framing/snapshot; reject oversized output during encoding rather than allocate arbitrarily large output and check afterwards |
| common.sse.SseDeliveryDispatcher | One write in progress per connection, bounded scheduling/concurrency and fair progress where the transport can make progress |
| common.sse.SseHeartbeat | Lifecycle-managed ping submission through the bounded send path, not network writes on a shared heartbeat thread |
| common.service.impl.SseServiceImpl | Compose the above without owning business authorization/persistence |

Lifecycle safeguards:

- No business emitter.send while PREPARING. The managed transport must prevent callers from bypassing this through public inherited write methods; a comment/header hook alone is not evidence of handler readiness.
- A future activation sends an initial transport comment through the bounded pipeline so frontend fetch can receive headers promptly even before business events. This is not a new business event.
- Request correlation and identity are server-side only. Initialization errors/expiry and closing must make late readiness inert. No private-field reflection or sleeps.
- Global/per-user reservations cover preparing and live transports. For an initialized transport, merely requesting closure must not immediately admit unlimited replacements while the old transport still consumes resources; terminal cleanup releases accounting exactly once. Pre-ready failure needs cleanup even when normal Spring completion never registers.
- Do not hold registry/admission locks during socket I/O. Closing a blocked writer may be delayed; concurrency/resource bounds do not guarantee every good client will progress if all permitted writers block. Step 3/5 must demonstrate behavior and refine transport if requirements cannot be met.
- On an emitter IOException, use Spring's error/completion lifecycle and idempotent registry cleanup; do not assume repeatedly calling completeWithError is required.

HTTP error correction:

- Regression tests reproduced pre-stream 500/429 being masked by negotiation/error dispatch under an SSE-only mapping and a committed stream failing error handling.
- ApiExceptionHandler now forces JSON for uncommitted errors, copies framework/Retry-After headers and does not write JSON after response commit. Production Security policies are unchanged.
- Test-only loopback endpoints/permit rules live in ignored test files. They characterize Spring/HTTP, not an implemented registry, production authentication or a capacity benchmark.

Step 1 stops here for stakeholder review. No Step 2 runtime work, production stream endpoint, JWT/user/session implementation, application event bus or provider call is introduced.

## Step 5 handoff and verification boundary

The stakeholder's later instruction to create/run tests only on explicit request supersedes the test commands in this plan. Checked Step 2-4 items mean code implemented and reviewed, not runtime acceptance. Step 5 does not mark the deferred test items complete.

- Source review found the planned initial transport comment missing: an idle connection otherwise waited for the first periodic heartbeat before flushing headers. Activation now offers the shared three-byte comment through the bounded queue; existing pending business frames flush headers themselves, so the ping never overflows that queue.
- Refreshed source/backend/README.md with the real class/package names, all ten settings, readiness, bounds, comment heartbeat, shutdown, aggregate meters and integration ownership. Updated stale comments in YAML/.env.example; no private env values were read or changed.
- ./gradlew.bat bootJar --offline succeeded without running tests. Fresh archive inspection found zero private environment entries, zero test/fixture/probe classes and zero test libraries. Production source opens no stream/probe controller. git diff --check passed.
- Existing ignore rules keep .env and both test source trees local. Ignore and archive checks are distinct: ignoring a file alone does not prove it is absent from an artifact.
- No new tests, full build/test/integrationTest, application start, DB/provider access or load benchmark was performed. Step 1's previous tests are historical characterization only.
- The timer queues comments only for idle ACTIVE connections. All-worker network saturation may delay everyone; neither stream lifetime nor best-effort interrupt is an established hard write-abort deadline. Grace bounds SSE component waits, not the entire server shutdown.
- User/auth owns the protected endpoint, JWT/account/session checks and revocation/expiry. FE owns authenticated parsing, bounded reconnect and gap-aware API resync. Business owners own DTOs, recipients, committed data and ordering/versioning. No durable event log/replay or exactly-once delivery is introduced.

Status: ready for stakeholder review of source/packaging/handoff; runtime acceptance remains pending. No commit/push or deferred feature integration is performed.
