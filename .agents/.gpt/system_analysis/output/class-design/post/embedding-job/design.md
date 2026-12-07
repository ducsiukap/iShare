# Tạo và tạo bù embedding bài — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner `post` / Thành viên 1. Một `design.md` cuối cùng cùng SVG; không viết chương báo cáo và không triển khai application code trong lượt này.

<!-- post-flow:embedding-job revision:1 -->

## 1. Hành trình, phạm vi và nguồn

AUT-M13-001/002: PUBLISHED transition/title-body edit → needs marker → initial job → failure/off backfill → apply current vector. Không BF tương tác và không tạo FE giả. Bài nhóm approved/appealaccepted đi qua cùng publish marker.

FR là nguồn nghiệp vụ đã chốt theo metadata từng file; US/SC giữ trạng thái chờ duyệt/đang soạn. ARCH v0.11 và ADR-001/002/003 quyết định module/code. Mẫu đại diện M03 ngoài nhóm, common và M04 được dùng để đối chiếu mức chi tiết: control→operation, lớp FE/BE, DTO, query, constructor/mutation, call order và failure. RFC9457/ProblemDetail, đường API hoặc metadata cũ trong mẫu không thay thế envelope numeric và source hiện tại. Tất cả method/DTO/index/schema bổ sung dưới đây là **đề xuất triển khai**, không khẳng định skeleton đã có nghiệp vụ.

- [US-M13.md](../../../../../../../docs/specs/us/US-M13.md)
- [FR-M13.md](../../../../../../../docs/specs/fr/FR-M13.md)
- [SC-M13.md](../../../../../../../docs/specs/scenarios/M13/SC-M13.md)
- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java)
- [AiDecisionLog.java](../../../../../../../source/backend/src/main/java/vn/ishare/ai/entity/AiDecisionLog.java)
- [AiCallType.java](../../../../../../../source/backend/src/main/java/vn/ishare/ai/enums/AiCallType.java)
- [SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_common/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_non-group-post/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply/detail.md)

## 2. Phân tích theo SC: boundary, từng control và owner

| Control / SC trigger | in/out/sub | Operation / logical owner / kết quả |
|---|---|---|
| Publish/textedit | system | PostEmbeddingService.markNeeded trongcontentTx |
| Initialjob mỗi phút | system | EmbeddingWorkflow→owner candidates/claim |
| Retryjob10phút | system | Recover currenttext/lease/budget, flagsgate |
| Vectorcurrent choM06 | out | Postowner query, versionmatch+permission |

## 3. Thiết kế client: composition, state, API và UML

N/A — luồng chỉ do publish/edit và job hệ thống kích hoạt; không page, nút, DTO client hoặc HTTP actor. FE semantic search thuộc discovery, gọi query API riêng theo quyền.

Client N/A: system trigger, không tạo page hoặc HTTP actor giả.


## 4. Thiết kế server hợp nhất, declaring/implementing owner

EmbeddingJob/EmbeddingRetryJob trong workflow gọi PostEmbeddingService owner để lấy/claim/apply; không đọc PostRepository trực tiếp. Publish/edit chỉ mark needsEmbedding trong tx nội dung. AiService/OpenAiClient ngoài tx tạo vector và log qua AiDecisionLogService owner ai. Apply workflow transaction nối owner post và ai log bắt buộc, kiểm claim/version/current state/flags. Không client, không HTTP tạo vector, không áp tóm tắt/kiểm duyệt/Topic ở đây.

```mermaid
classDiagram
    direction TB
    namespace Workflow {
      class EmbeddingJob {
        +tick() BatchReceipt
      }
      class EmbeddingRetryJob {
        +tick() BatchReceipt
      }
      class EmbeddingWorkflow {
        +process(candidate) EmbeddingReceipt
      }
      class EmbeddingApplyTx {
        +finish(claim,result) EmbeddingReceipt
      }
      class ContentPublishWorkflow {
        +markPublishedOrTextChanged(postId) void
      }
    }
    namespace Service {
      class PostEmbeddingService {
        <<interface>>
        +markNeeded(postId) void
        +candidates(now,kind,limit) CandidatePage
        +claim(key,now) Optional~EmbeddingClaim~
        +reserveAttempt(claim,now) AttemptLease
        +applyCurrent(claim,result) ApplyOutcome
        +defer(claim,nextRunAt) void
        +saveResultReceipt(claim,result) void
      }
      class PostEmbeddingServiceImpl {
        +markNeeded(postId) void
        +candidates(now,kind,limit) CandidatePage
        +claim(key,now) Optional~EmbeddingClaim~
        +reserveAttempt(claim,now) AttemptLease
        +applyCurrent(claim,result) ApplyOutcome
        +defer(claim,nextRunAt) void
        +saveResultReceipt(claim,result) void
      }
      class FeatureFlagService {
        +isAiSearchEnabled() boolean
      }
      class AiService {
        +embed(text,subject) OptionalFloatArray
        +embedAttempt(payload,attempt) EmbeddingAttemptResult proposed
      }
      class OpenAiClient {
        +embedding(text,timeout) floatArray
      }
      class AiDecisionLogService {
        +recordOnce(callId,result,subject) LogReceipt
      }
    }
    namespace Repository {
      class PostRepository {
        +findEmbeddingCandidates(now,kind,limit) CandidatePage
        +findByIdForUpdate(id) Optional~Post~
        +markCurrentVersionNeedsEmbedding(postId) void
      }
      class EmbeddingTaskRepository {
        +claimCurrentVersion(key,lease) TaskRow proposed
        +reserveAttempt(taskId,token) AttemptLease proposed
        +finishOrDefer(taskId,token,outcome) void proposed
        +saveResultReceipt(taskId,token,result) void proposed
      }
      class AiDecisionLogRepository {
        +save(log) AiDecisionLog
        +existsByCallId(callId) boolean proposed
      }
    }
    namespace Entity {
      class Post {
        +embedding floatArray nullable
        +needsEmbedding boolean
        +publishState PublishState
        +textVersion long proposed
        +embeddingTextVersion Long nullable proposed
        +markEmbeddingNeeded() void
        +applyEmbedding(version,vector) void
      }
      class EmbeddingTask {
        +postId long proposed
        +textVersion long proposed
        +claimToken UUID proposed
        +leaseUntil Instant proposed
        +cycleId UUID proposed
        +attemptCount int proposed
        +nextAttemptAt Instant proposed
        +resultReceipt JSON nullable proposed
      }
      class AiDecisionLog {
        +AiDecisionLog(type,success,raw,createdAt,band,post,comment)
        +callId UUID proposed
      }
    }
    ContentPublishWorkflow --> PostEmbeddingService
    EmbeddingJob --> EmbeddingWorkflow
    EmbeddingRetryJob --> EmbeddingWorkflow
    EmbeddingWorkflow --> PostEmbeddingService
    EmbeddingWorkflow --> FeatureFlagService
    EmbeddingWorkflow --> AiService
    AiService --> OpenAiClient
    EmbeddingWorkflow --> EmbeddingApplyTx
    EmbeddingApplyTx --> PostEmbeddingService
    EmbeddingApplyTx --> AiDecisionLogService
    PostEmbeddingServiceImpl ..|> PostEmbeddingService
    PostEmbeddingServiceImpl --> PostRepository
    PostEmbeddingServiceImpl --> EmbeddingTaskRepository
    PostRepository --> Post
    EmbeddingTaskRepository --> EmbeddingTask
    AiDecisionLogService --> AiDecisionLogRepository
    AiDecisionLogRepository --> AiDecisionLog
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, typed DTO, query và reverse field mapping

Không public HTTP command. Internal candidate/claim/result contract:
```typescript
type EmbeddingCandidate={postId:number;textVersion:number}
type EmbeddingClaim={postId:number;textVersion:number;taskId:number;claimToken:string;cycleId:string;attemptCount:0|1|2;leaseUntil:string;title:string|null;plainBody:string}
type EmbeddingResult={callId:string;success:boolean;vector:number[]|null;rawOutput:string|null;completedAt:string}
type ApplyOutcome='APPLIED'|'STALE'|'STATE_CHANGED'|'FLAGS_OFF'|'FAILED'|'LEASE_LOST'
```
Post source embedding=float[] mapped vector(1536),needsEmbedding=boolean; no source textVersion/embeddingTextVersion/lease/attempt. Đề xuất Post.textVersion bigint,embeddingTextVersion bigint?, EmbeddingTask unique(postId,textVersion) cùngclaimToken,leaseUntil,cycleId,attemptCount,nextAttemptAt vàresultReceipt đểrecover. Shared textVersion dùngsummary/rescan text; scanVersion choimagery/poll riêng, khôngdùngupdatedAt vìvote/lockcóthểđổiupdatedAt. Migrations chưatriểnkhai.

Candidates query ownedPostRepo: publishState=PUBLISHED AND NOT isPermanentlyDeleted AND needsEmbedding AND taskdue/noactivelease; không tạochoDRAFT/PENDING/REJECTED/Comment. ModHIDDEN/selfHIDDEN/DELETED giữvector/marker nhưngkhôngcall/applymới; unhide/restore PUBLISHED tạo/reusecurrenttasknếucònthiếu. Metadata Tag/Topic/poll/attachments-only khôngincrementtextVersion/markneeded.

Postsearch projection chỉ vector khớpembeddingTextVersion=textVersion vàneedsEmbedding=false, cộngfullreadpolicy M03/M11, quaPostQueryServiceowner. Vectorcũ giữtrongDBđểretention nhưngkhôngdùngcho semanticrankcurrenttext; keywordfallbackdiscoverykhi currentvectorchưasẵn. Chínhsáchnày làđềxuất thuộcGAP002, khôngtựchốtcáchfallbackM06.

Provider5s/attempt, đúng1retry sau2s, vector1536finite. AiDecisionLog source constructor `(callType,isSuccess,rawOutput,createdAt,scoreBand,post,comment)`,embeddingband=null/comment=null. Enum actual dùng tên trong AiCallType nguồn (khôngtựtạoenum bằngtexttrongsơđồ). Log mỗi logicalcall cảsuccess/failure, khôngmỗiattempt; nocallbecauseflagsOFF khônglogcallgiả. ThêmcallIdunique hoặcreceiptmapping đểcrash khôngduplicateaudit. Raw/stalelogkhôngđượcmutate/xóavìPostdelete.

Cadenceinitial1min/retry10min từARCH. Batch50,lease60s,nextRetry>=10min làtechnicalproposal, khôngbusinessdeadline. @Scheduled tick khôngchồngunbounded; nhiềuworkerclaimatomic. Claim SQL UPDATE...WHERE token/version hoặcSELECTFORUPDATE SKIPLOCKED rowtask, theoPost→Tasklockorder vớiedit; khôngretainSQLlocktrongproviderwait.

### Hợp đồng nền hiện hành

`ApiResponse<T>={code:number,message:string,data:T}` khớp HTTP status, có `data` kể cả null. Validation dùng `data.errors:[{field,message}]` theo source ApiExceptionHandler; không phân nhánh bằng message hoặc businessCode chuỗi. `data.reason` nếu có là field chi tiết đề xuất từng endpoint, không đổi code số. Không serialize JPA entity/lazy graph. FE dùng BE origin cấu hình, không mặc định Vite proxy; auth ADR Q14 lưu cặp token localStorage. Shared auth/api hiện có phần contract cũ phải được nối theo thiết kế login/logout trước khi dùng.

User authority/sid/status/role/warning/consent và Group access phải qua service owner, không đọc foreign repository/đi xuyên JPA association để thay service. Chỉ dùng managed reference xuyên module để attach FK trong transaction theo ADR Q07. Read projection sau authorization; field bị cấm không tải vào response rồi trông cậy FE ẩn. Các mutation kiểm lại authority dưới lock, Clock lấy sau chờ lock. Lock order dùng User actor → Post → child Poll/Comment/rows; nhiều User/target thì lock id tăng và thống nhất với workflow liên quan. Không khẳng định thứ tự cục bộ đã loại hết deadlock: kiểm PostgreSQL với FK/notification, rollback toàn tx khi lỗi.

## 6. Thực thi, entity transitions, transaction và failure

1. Mọi transition PUBLISHED và actual title/plainBody edit đánh dấu needsEmbedding=true cùng content/textVersion transaction. Group approval, Mod approval, Admin/AI-off publish và appeal accepted đều dùng cùng marker. Metadata/poll/tệp-only không tạo lại; không vector cho DRAFT/PENDING/REJECTED/Comment.
2. EmbeddingJob mỗi phút, retry mỗi10 phút theo ARCH. Workflow gọi owner Post lấy keys/claim, không repository trực tiếp. Master&&Search phải bật trước outbound; Tắt giữ hàng chờ, không tạo failed-call log khi chưa gọi.
3. Claim ngắn gắn Post/textVersion/token/lease và ngân sách attempts bền. Snapshot title/plainBody hiện tại, reserve trước từng call. Provider ngoài write transaction,5s/attempt, đúng một retry sau2s, SDK retries tắt. Restart không reset cùng cycle; late response bị fencing.
4. Validate vector1536 chiều, mọi phần tử finite. Lưu result receipt đề xuất để finish/audit retry không gọi provider lại mù. Apply tx khóa Post kiểm current state/version/flags/token; valid success mới thay một vector, embeddingTextVersion=current và needs=false. Stale/failed không clear marker.
5. Owner AI ghi một immutable AiDecisionLog(POST_EMBEDDING,success,raw,createdAt,null,postRef,null) cho toàn logical call có tối đa2attempts. Stale vẫn audit actual result nhưng không apply vector. Log/callId receipt chống duplicate; lỗi ghi required log không silent-complete task.
6. Hết hai attempts lỗi giữ bài đăng và đưa backfill, retrycycle mới sau cooldown chứ không reset immediate budget. Chọn current text khi retry; post ẩn/xóa giữ dữ liệu/vector cũ nhưng không publish kết quả cũ hoặc lộ qua search. Không tạo bù summary/kiểm duyệt.
7. Search chỉ dùng vector đúng textVersion và read grant hiện tại qua Post owner; cách fallback khi chưa có current vector còn GAP002. Schema task/version/result receipt/log callId chưa có ở source. Cờ đơn giản ít lưu trữ nhưng không đủ chống stale/restart; task bền phức tạp hơn và không cần thêm broker/Redis.

ORM hydration là implicit khi SELECT; chỉ gọi constructor khi tạo DTO/entity mới. Method nghiệp vụ và metadata được ghi proposed phải được triển khai cùng invariant/migration, không giả source skeleton đã có. Required owner writes phải join cùng transaction qua proxy/TransactionTemplate; không REQUIRES_NEW hoặc self-invocation giả. Provider/SMTP/storage và SSE không nằm trong write lock; SSE chỉ sau commit. Kiểm SQL/N+1 và lock race trên PostgreSQL thật khi code, acceptance cases trong tài liệu chưa phải runtime pass.

## 7. Sequence client và diễn giải từng bước

N/A — luồng nền không có client.

## 8. Sequence server: query, construction, mutation, commit

```mermaid
sequenceDiagram
    autonumber
    participant W as ContentPublishWorkflow
    participant P as PostEmbeddingServiceImpl
    participant R as PostRepository
    participant T as EmbeddingTaskRepository
    participant J as EmbeddingJob
    participant E as EmbeddingWorkflow
    participant F as FeatureFlagService
    participant A as AiService
    participant V as OpenAiClient
    participant X as EmbeddingApplyTx
    participant L as AiDecisionLogService
    W->>P: markNeeded(postId)
    P->>R: markCurrentVersionNeedsEmbedding(postId)
    W->>W: commit content and marker
    J->>E: process next initial candidate
    E->>P: candidates(now,INITIAL,limit)
    P->>R: findEmbeddingCandidates(now,INITIAL,limit)
    R-->>P: CandidatePage
    P-->>E: candidate keys
    E->>F: isAiSearchEnabled()
    E->>P: claim(key,now)
    P->>T: claimCurrentVersion(key,lease)
    P-->>E: EmbeddingClaim with title plainBody
    E->>P: reserveAttempt(claim,now)
    P->>T: reserveAttempt(taskId,token)
    E->>A: embedAttempt(payload,attempt)
    A->>V: embedding(title and plainBody,5s)
    V-->>A: vector or transport failure
    A-->>E: EmbeddingAttemptResult
    opt First attempt failed
    E->>E: wait until firstFinishedAt plus2s
    E->>F: isAiSearchEnabled()
    E->>P: reserveAttempt(claim,now)
    E->>A: embedAttempt(same payload,attempt2)
    A->>V: embedding(same text,5s)
    V-->>A: vector or failure
    A-->>E: final result
    end
    E->>P: saveResultReceipt(claim,result)
    P->>T: saveResultReceipt(taskId,token,result)
    E->>X: finish(claim,finalResult)
    X->>P: applyCurrent(claim,result)
    P->>R: save current vector and marker
    P->>T: finishOrDefer(taskId,token,outcome)
    X->>L: recordOnce(callId,result,subject)
    L-->>X: LogReceipt
    X-->>E: committed EmbeddingReceipt
    E-->>J: completed or deferred count
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Trong tx PUBLISHED transition hoặc actual title/plainBody edit; mọi publish path gồm group approval/appeal, không provider trong request.

2. needsEmbedding=true cùng content/version, giữ vector cũ để retention nhưng search không dùng nếu version mismatch.

3. Nếu rollback bài không có job ảo; không dựa solely aftercommit event làm mất việc sau crash.

4. Mỗi phút theo ARCH; batch bounded, không sửa cadence thànhbusinessSLA.

5. Postowner SELECT keys PUBLISHED,needs=true,currentversion,notpermanent, due; chưa fetch attachments/poll.

6. Keyset/partialindex; limit50 technical config, không SQL foreignrepo từworkflow.

7. Scalar postId/textVersion, chưa là quyền apply.

8. Nhiều worker có thể scan trùng, claim atomic quyết định duy nhất.

9. Master && Search; OFF giữneeds=true, không outbound, không ghi failed AIlog nếu chưa call.

10. Tx ngắn Postlock, recheck PUBLISHED/version/needs, task currentversion lease; unavailable skip.

11. Unique(postId,textVersion), token UUID/leaseUntil, attempt budget persisted; cácfield này chưa ởsource.

12. Snapshot payload current, không poll/tag/topic/image/file/comment. text normalization shared summary.

13. Trước outbound ghi attempt1/2 vàoDB, SDK không tự retry, restart không reset cùngcycle.

14. Compare token/version/nextAttemptAt, không giữtx quaHTTP; lease dài hơn5+2+5s +overhead.

15. Adapter typed outcome, wrapper ARCH embed optional vẫn tương thích; không outer+SDK retry hai tầng.

16. text-embedding-3-small/vector1536 theoARCH. Secret server only, không mạng từFE.

17. Validate length1536, finitefloat, không NaN/Infinity; invalidraw thuộcGAP001, đề xuất failedattempt.

18. Raw output cho audit owner, không lộ prompt/secret và không mutable log attempt riêng.

19. Sequentialretry1lần; no lock, late attempt1 fenced bởi token/attemptId.

20. Tắt giữaattempts thì khôngcall tiếp, giữneeds; policy flags giao nhau cònGAP003.

21. Recheck currenttext/state/token; stale không retry payload cũ. Reserveattempt2persisted.

22. Maximum5+2+5=12s cho một logicalcall, không vô hạn trongcycle.

23. Không đổi payload trongretry; version mới là task khác.

24. Samecontractvalidation.

25. Haiattempts làmột logicalcall outcome, mộtAiDecisionLog theoBR21.

26. Post owner lưu kết quả provider bằng task receipt trong tx ngắn để retry finish/log không gọi provider lại mù khi commit audit lỗi.

27. Conditional token/version, receipt là schema đề xuất. Nếu write này lỗi thì call outcome có thể unknown; giữ budget, không hứa exactly-once external API.

28. Tx ngắn sauprovider; đúngpost/version/token, khônggiữlock12s.

29. LockPost, recheck flags/state/version; validcurrent success thayvector vàembeddingVersion, needs=false.

30. Failure/stale/flagsOFF khôngclearneeds; vectorcũ khôngđượcđánhcurrent. GiữvectorcontentretentionnếupostDELETED.

31. Task/lease/status match; failures đưaretrycycle sau10min, khôngresetimmediateattemptbudget.

32. Ownerai tạo newAiDecisionLog(POST_EMBEDDING,success,raw,now,null,postRef,null) đúngenumactual phảiđốichiếu. Mộtrecordchoactualcallkểcảfailed, khôngmộtperattempt.

33. Unique callId proposed, cùngtxapply/deferral; logimmutable. Auditpersistfail khôngsilentcomplete.

34. Staleresultđượclognhưngkhôngpublishvector, transport-success táchApplyOutcome; khônggửinotification.

35. Semanticsearch quaPostowner chỉcurrentversion+readable, khôngclaimmọibàiđãembeddingđềuphảihiện.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant J as EmbeddingRetryJob
    participant W as EmbeddingWorkflow
    participant P as PostEmbeddingService
    participant F as FeatureFlagService
    participant X as EmbeddingApplyTx
    J->>W: recover due backfill every10min
    W->>F: isAiSearchEnabled()
    W->>P: candidates(now,RETRY,50)
    P-->>W: due keys current versions
    loop Candidate
    W->>P: claim(key,now)
    P-->>W: recoverable claim or skip
    W->>W: run call protocol from initial sequence
    W->>X: finish(claim,result)
    X-->>W: committed receipt
    end
    W-->>J: BatchReceipt
```

[![Sequence — backfill-sequence](diagrams/backfill-sequence.svg)](diagrams/backfill-sequence.svg)

<!-- sequence-steps:authored:start -->

1. ARCHretrycadence10min; no clienttrigger, khôngpurgePost/file vìmissingvector.

2. Cảmaster/Searchbật mới tạo; OFF khôngdrainqueue, khôngcreatefakefailurelog.

3. needsEmbeddingtrue, nextAttemptAtdue, PUBLISHED/currenttext; nonpublisheddeferchứkhôngclear marker.

4. Bàiđãsửakhiwaitingdùngtitle/bodymới; supersedeoldtask, oldleasekhôngwin.

5. Reclaimexpiredlease: giữattemptbudget/callId cùngcycle, không mặcđịnhreserveattempt1lại.

6. Budgetexhaustedcrash: finalizefailure/queue nextcycle, không thêmoutbound vào cyclecũ.

7. Mỗi recoverycycle tối đa2attempts5s vàretry2s; cyclemới saucooldown vìembeddingcho phépbackfill, khôngáp vô hạn choModeration.

8. Validcurrent success mới replacevector/clearneeds; failedneedsretained,nextretry>=10min.

9. Task/version/logreceiptgiúprecover auditcommitfailure khôngcallproviderlại mù.

10. Chỉcompletedcurrentvector ra khỏiqueue; không tạo/giữsummary quajobnày.

<!-- sequence-steps:authored:end -->

## 9. Truy vết đầy đủ exceptions, terminal và automation

### AUT-M13-001

| AUT | Trigger | Outcome | Source |
|---|---|---|---|
| AUT-M13-001 | Bài chuyển sang Đã đăng hoặc title/body của bài Đã đăng thay đổi | UC003 mở UC008 để tạo/thay một embedding. Mốc công bố từ quét sạch, Mod duyệt, AI tắt, ADMIN, nhóm và khiếu nại được chấp nhận đều thuộc trigger. Sửa một lỗi chính tả cũng tạo lại. Payload embedding biểu diễn tiêu đề/chữ. M06 nhận vector khi tạo xong. SC001/002/003 cung cấp các mốc tương ứng, D-EMB mở đủ kết quả. | FR-M13-03.01, FR-M13-03.02, FR-M13-03.03, FR-M13-03.04, FR-M13-03.05, FR-M13-03.06, FR-M13-03.07, BR-M13-17, BR-M13-18, FR-M03-05.01, BR-M03-46, FR-M11-13.14 |

### AUT-M13-002

| AUT | Trigger | Outcome | Source |
|---|---|---|---|
| AUT-M13-002 | Bài Đã đăng thiếu embedding hiện tại do tổng/Search Tắt hoặc hai lần lỗi | Đưa bài vào hàng tạo bù. Khi tổng/Search cùng Bật và AI trả lời được, gửi title/body hiện tại qua UC003/008, thành công thì thay một vector và lấy bài ra khỏi hàng. D-EMB có snapshot bài sửa trong lúc chờ. Lịch chạy, thời hạn và xử lý mục có trạng thái đổi thuộc GAP005. | FR-M13-03.08, FR-M13-03.09, FR-M13-03.10, FR-M13-06.11, BR-M13-06, BR-M13-26 |

Kiểm kê luồng này: **0nhánh E, 0terminal rows**, 2AUT. Nhánh thay thế không chạy nối tiếp nhau; nhánh sửa/gửi lại phải về command guard hiện hành, không tạo effect hai lần. HTTP tại điểm rẽ có thể là từ chối rồi actor sửa, khác terminal sau continuation.

## 10. Acceptance tests dự kiến cho lần code

Chưa chạy runtime trong lượt tài liệu. Khi triển khai, test authority/transaction/query trên PostgreSQL thật và UI/theme/keyboard theo handoff, không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Every publication path | Normal/group/mod/admin/AIoff/appealmarkneedsatomic |
| IMP-02 | Text vsmetadata | Typocreatesnewversion;tag/topic/poll/fileonlynocall |
| IMP-03 | FlagsOFF/ON | Nooutboundoff,needsretained,backfillcurrenttexton |
| IMP-04 | Twoattemptbudget/restart | 5+2+5s,SDKnoextra,reservepersisted,nobudgetreset |
| IMP-05 | Wrongvector/NaN | Noapply/cachecurrent;failedoutcomeandonecalllog |
| IMP-06 | EditABA/stalelease/concurrentworker | Onlycurrentversion+tokenapplies,nooldvectorwin |
| IMP-07 | Delete/hidewhilerunning | Nopublishresultorleaksearch,retainedgraphunchanged |
| IMP-08 | Auditoneperlogicalcall | Twoattemptsoneimmutablelog,nocalloffnofaillog |
| IMP-09 | Commitfailure/recovery | Resultreceipt/callIddedupe,noextraoutboundmù |
| IMP-10 | BackfillnoSummary/Comment | OnlyPostembedding,novectorforunpublished/comments |

## 11. Quyết định, source gap, dependency và trade-off

Giữ GAP-SC-M13-001/002/003/005: raw sai, version/concurrency, flags/quyền/late vàbackfillcadence/state. ARCHđãcho1/10phút nhưngsourcegapcònpolicyinteraction, khôngtựđóng. DR-POST-AI-VERSION-SCHEMA vàDR-POST-TEXT-NORMALIZATION dùngchungsummary/rescan. Cầnreviewtask/resultreceipt/logcallIdmigrationvàquerycurrentvectortrướccode, khônggọiskeletonđãcójobcơchếnày.

## 12. QA, source snapshot và bàn giao

Trạng thái: đã render và tự review kỹ thuật; chờ user review; chưa gen code hoặc chạy runtime. Các lựa chọn kỹ thuật có thể triển khai được ghi rõ, không tự sửa FR/SC hoặc coi nguồn đã được phê duyệt.

| Nguồn trọng yếu | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M13.md` | 54630715cc1e391b9ea361247784af26200fc2f01c1b1da96ea56ed1f75f9982 |
| `docs/specs/scenarios/M13/SC-M13.md` | aa20a15d08c060e9199142102564a1b4c769c1e15ea04564b2e5af61a9af2009 |
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `source/backend/src/main/java/vn/ishare/post/entity/Post.java` | 7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4 |
| `source/backend/src/main/java/vn/ishare/ai/entity/AiDecisionLog.java` | 48850cbed125b6c03d151ea311c45cd3d5a5377d42839ebef910ede621e5b7ca |

### Kết quả tự review07/12/2026

- Render/--check: 3Mermaid/3SVG khớp source.
- Authored walkthrough --check --require-authored: 2sequence pass; caller/owner/method/constructor/return đã rà cùng class design.
- 26tham chiếu local:0link hỏng. Preview toàn bộ SVG trên nền tối; nền trắng, mở SVG gốc để zoom sơ đồ rộng.
- Truy vết: 0E/0terminal và2AUT; 10ca IMP dự kiến. Không có runtime pass được báo.
