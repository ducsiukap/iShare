# Topic workflow — thiết kế điều phối phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Chủ trì TV2; người còn lại cung cấp owner ports và review tích hợp. Một tài liệu cuối cùng, không chương báo cáo. Thiết kế đề xuất, chưa application code/runtime.

## 1. Phạm vi và phân tích đầu vào

Cross-owner catalog mutation của Topic và Interaction; nguồn Post chỉ cấp validation/current state, không cho Topic join Post tables. Merge/delete là hai command riêng được trình bày chung vì dùng cùng guard/lock và khác dữ liệu thay đổi.

- [topic/merge-topics/design.md](../../topic/merge-topics/design.md)
- [topic/delete-unused-topic/design.md](../../topic/delete-unused-topic/design.md)
- [topic/create-topic/design.md](../../topic/create-topic/design.md)
- [topic/assign-topic-to-own-post/design.md](../../topic/assign-topic-to-own-post/design.md)
- [topic/suggest-and-confirm-topic/design.md](../../topic/suggest-and-confirm-topic/design.md)
- [interaction/cleanup-and-transfer-relations/design.md](../../interaction/cleanup-and-transfer-relations/design.md)

FR giữ trạng thái đã chốt của nguồn; US/SC giữ trạng thái chờ duyệt/draft và GAP. Các tài liệu owner ở trên là thiết kế cần review, không chứng minh code đã có. Đọc [CONTRACTS](../CONTRACTS.md) trước khi gen. Workflow không có entity/repository/table hoặc feature FE riêng. Những method mới bên dưới là integration facade đề xuất, phải delegate owner canonical chứ không sao chép luật.

## 2. Điểm vào, control và quyền

AdminTopics merge/delete controls giữ /admin/topics và API canonical trong từng design. Create/catalog read được giữ ở Topic owner; workflow chỉ thêm khi có audit/coordination. Post editor gán Topic/gợi ý thuộc Content/Topic helper theo owner design, không Admin merge handler. Topic suggestion/network không chạy dưới catalog write lock.

```mermaid
classDiagram
    direction TB
    namespace ExistingFeature {
      class TopicFeatureBoundary {
        -input CommandInput
        -view CommittedView nullable
        -pending boolean
        -viewerEpoch number
        -generation number
        +submit(input CommandInput) Promise~void~
      }
    }
    namespace Transport {
      class TopicApi {
        +submit(input CommandInput) Promise~CommittedView~
      }
      class SharedApi {
        +apiFetch(path String, options RequestOptions) Promise~Data~
      }
    }
    namespace ViewModel {
      class CommittedView {
        +resourceId number nullable
        +state string
        +allowedActions List~string~
      }
      class CommandInput {
        +resourceKey ResourceKey
        +expectedVersion number nullable
        +fields TypedCommandFields
      }
    }
    TopicFeatureBoundary --> TopicApi
    TopicApi --> SharedApi
```

[![client-classes](diagrams/client-classes.svg)](diagrams/client-classes.svg)

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant TopicFeatureBoundary as TopicFeatureBoundary
    participant TopicApi as TopicApi
    participant SharedApi as SharedApi
    participant Server as Server
    U->>TopicFeatureBoundary: submit(input)
    TopicFeatureBoundary->>TopicApi: submit(input)
    TopicApi->>SharedApi: apiFetch(path,options)
    SharedApi->>Server: HTTP command from route registry
    alt acknowledged committed outcome
    Server-->>SharedApi: numeric ApiResponse and typed data
    SharedApi-->>TopicApi: unwrapped data or structured error
    TopicApi-->>TopicFeatureBoundary: current typed result
    else transport outcome unknown or access rejected
    Server-->>SharedApi: 4xx or unavailable connection
    SharedApi-->>TopicFeatureBoundary: ApiError or network unknown
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Người thực hiện dùng control của feature hiện có; xem bảng route bên dưới. Đây là boundary tích hợp, không tạo màn hình Workflow mới.

2. Boundary giữ typed input, pending, generation và viewerEpoch. Chỉ gửi dữ kiện command, actor/role do credential và server xác định.

3. Chọn đúng method/path trong bảng route, whitelist body, không đổi command thành endpoint generic /workflow/execute.

4. Một Server tại HTTP boundary, một handler duy nhất cho verb/path. Server recheck quyền, version/claim và transaction theo sequence tương ứng.

5. Success sau commit required writes. Riêng committed non-2xx như BAN_REQUIRED cần đọc data.reason, không mặc định mọi lỗi HTTP đã rollback.

6. SharedApi unwrap một lần; code số bằng HTTP, field errors trong data.errors. Không phân nhánh bằng message.

7. Chỉ apply khi resource, generation và epoch còn khớp. Refresh owner query/cache liên quan, không làm lại side effect ở FE.

8. Lỗi validation/quyền/claim có semantics từng command. Mất kết nối sau commit có thể không có HTTP response; đây không phải bằng chứng rollback.

9. Không tự replay mutation unknown. Giữ draft hợp lệ, refetch bằng owner read có authorization; clear dữ liệu riêng khi mất quyền.

<!-- sequence-steps:authored:end -->

## 3. Command, giao dịch và outcome

| Command / trigger | Điều kiện và input | Required writes / service owner | Kết quả và sau commit |
|---|---|---|---|
| Merge | Admin, source/target live khác nhau; preview không là grant | Topic links dedup/tombstone + Interaction follows transfer + audit | Một transaction; refetch affected UI, không follow notice |
| Delete unused | Admin, current nonDraftUsage=0 dưới guard | Clear draft links + TopicFollow cleanup + tombstone + audit | Linked non-DRAFT chặn delete; lịch sử Suggested/Chosen giữ nguyên |
| Create / confirm selection | Create canonical name / typed selection | Topic owner validation/feedback + audit khi required | Content selection dùng guard shared protocol, không handler trùng |

Exclusive try-guard giữ suốt transaction completion. Merge/read ID batches có thể nhiều pages nhưng commit một lần. Tất cả classification writers của Post phải dùng compatible shared guard protocol, không chỉ merge tự khóa. Delete check phải xảy ra trước bất kỳ destructive mutation; audit là required theo Topic design.

## 4. Class server và static contract

Các lớp owner bên dưới là interface, implementation và repository/entity chi tiết nằm ở tài liệu canonical được liên kết. Workflow inject interface, không inject foreign repository hoặc đi xuyên JPA association. Impl workflow và transaction unit là hai Spring beans khác nhau để proxy có hiệu lực; không self-invocation @Transactional. Giá trị trả từ proxy là committed envelope, không managed entity.

```mermaid
classDiagram
    direction TB
    namespace Boundary {
      class TopicWorkflowController {
        +merge(principal Principal, input MergeInput) CommittedResult
        +delete(principal Principal, input DeleteTopicInput) CommittedResult
      }
    }
    namespace Workflow {
      class TopicWorkflowService {
        +merge(principal Principal, input MergeInput) CommittedResult
        +delete(principal Principal, input DeleteTopicInput) CommittedResult
      }
      class TopicWorkflowServiceImpl {
        +merge(principal Principal, input MergeInput) CommittedResult
        +delete(principal Principal, input DeleteTopicInput) CommittedResult
      }
      class TopicTransaction {
        +merge(plan LockPlan, input MergeInput) CommittedResult
        +delete(plan LockPlan, input DeleteTopicInput) CommittedResult
      }
      class WorkflowPreflight {
        +plan(principal Principal, key ResourceKey) LockPlan
      }
      class UserActionService {
        +lockActorAndTargets(actor ActorContext, targetIds List~Long~) LockedUsers
      }
      class WorkflowResultMapper {
        +committed(outcome OwnerOutcome, refs DeliveryRefs) CommittedResult
      }
      class NotificationDeliveryAdapter {
        +dispatchCommitted(refs DeliveryRefs) void
      }
    }
    namespace OwnerInterfaces {
      class ClassificationMutationGuard {
        +tryExclusive() CatalogGuard
        +release(guard CatalogGuard) void
      }
      class UserAccessService {
        +requireAdmin(principal Principal) ActorContext
      }
      class TopicCatalogService {
        +lockLiveReferences(context ActorContext, ids List~Long~) TopicList
        +mergeLocked(context ActorContext, source TopicRef, target TopicRef) MergeTopicReceipt
        +deleteLocked(context ActorContext, topicId long) DeleteTopicReceipt
        +retireCatalog(context ActorContext, topicId long) void
      }
      class TopicAffectedPosts {
        +pageAffectedIds(topicIds List~Long~, cursor IdCursor, limit int) PostIdPage
      }
      class PostClassificationQueryService {
        +lockClassificationTargets(ids List~Long~) PostStateList
        +nonDraftUsage(ids List~Long~) UsageProjection
      }
      class InteractionTopicService {
        +transferFollows(source long, target long) TransferReceipt
        +removeTopicFollows(topicId long) long
      }
      class AuditCommandService {
        +admin(entry AdminAuditInput) void
      }
    }
    namespace IntegrationDTO {
      class LockPlan {
        +actor ActorContext
        +userIds List~Long~
        +resource ResourceKey
        +revision long nullable
      }
      class CommittedResult {
        +outcome OwnerOutcome
        +status int
        +committed boolean
        +deliveryRefs DeliveryRefs
      }
    }
    TopicWorkflowController --> TopicWorkflowService
    TopicWorkflowServiceImpl ..|> TopicWorkflowService
    TopicWorkflowServiceImpl --> TopicTransaction
    TopicWorkflowServiceImpl --> WorkflowPreflight
    TopicWorkflowServiceImpl --> NotificationDeliveryAdapter
    TopicTransaction --> UserActionService
    TopicTransaction --> WorkflowResultMapper
    TopicTransaction --> ClassificationMutationGuard
    TopicTransaction --> UserAccessService
    TopicTransaction --> TopicCatalogService
    TopicTransaction --> TopicAffectedPosts
    TopicTransaction --> PostClassificationQueryService
    TopicTransaction --> InteractionTopicService
    TopicTransaction --> AuditCommandService
```

[![server-classes](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. Sequence điều phối và diễn giải

### topic-catalog-sequence

```mermaid
sequenceDiagram
    autonumber
    participant TopicWorkflowController as TopicWorkflowController
    participant TopicWorkflowService as TopicWorkflowService
    participant TopicTransaction as TopicTransaction
    participant ClassificationMutationGuard as ClassificationMutationGuard
    participant UserAccessService as UserAccessService
    participant TopicCatalogService as TopicCatalogService
    participant TopicAffectedPosts as TopicAffectedPosts
    participant PostClassificationQueryService as PostClassificationQueryService
    participant InteractionTopicService as InteractionTopicService
    participant AuditCommandService as AuditCommandService
    TopicWorkflowController->>TopicWorkflowService: merge(principal,input)
    TopicWorkflowService->>TopicTransaction: merge(plan,input)
    TopicTransaction->>UserAccessService: requireAdmin(principal)
    TopicTransaction->>ClassificationMutationGuard: tryExclusive()
    ClassificationMutationGuard-->>TopicTransaction: CatalogGuard or busy
    TopicTransaction->>TopicCatalogService: lockLiveReferences(context,ids)
    TopicTransaction->>TopicAffectedPosts: pageAffectedIds(topicIds,cursor,limit)
    loop affected post ID pages
    TopicTransaction->>PostClassificationQueryService: lockClassificationTargets(ids)
    PostClassificationQueryService-->>TopicTransaction: PostStateList
    end
    alt merge source into live target
    TopicTransaction->>TopicCatalogService: mergeLocked(context,source,target)
    TopicTransaction->>InteractionTopicService: transferFollows(source,target)
    else delete unused topic
    TopicTransaction->>PostClassificationQueryService: nonDraftUsage(ids)
    PostClassificationQueryService-->>TopicTransaction: UsageProjection
    TopicTransaction->>TopicCatalogService: deleteLocked(context,topicId)
    TopicTransaction->>InteractionTopicService: removeTopicFollows(topicId)
    end
    TopicTransaction->>TopicCatalogService: retireCatalog(context,topicId)
    TopicTransaction->>AuditCommandService: admin(entry)
    TopicTransaction-->>TopicWorkflowService: receipt after proxy commit
    TopicWorkflowService-->>TopicWorkflowController: typed receipt
```

[![Sequence — topic-catalog-sequence](diagrams/topic-catalog-sequence.svg)](diagrams/topic-catalog-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Admin xác nhận source/target khác nhau tại AdminTopics; preview count không là quyền commit. Delete là command riêng cùng guard protocol.

2. Mở một transaction, current Admin recheck trước mutation. Plan chứa source/target và context, không tất cả User follower IDs để load vào RAM.

3. User owner kiểm quyền Admin hiện hành, không dùng role do FE gửi.

4. Exclusive catalog guard fail-fast, không đợi trong vòng Post→guard. Guard cần giữ tới transaction completion, release ở finally/afterCompletion cả rollback.

5. Busy trả structured 409 trước thay đổi, không loop retry vô hạn.

6. Topic owner khóa/kiểm live source/target, tombstone không follow/merge target mới.

7. Đọc own PostTopic links theo keyset bounded; đi hết các pages trong cùng transaction, không scan Post SQL ở Topic.

8. Post owner khóa/kiểm state của affected posts. Catalog guard ngăn bộ link thay đổi, shared writer fail-fast bảo vệ cycle.

9. Projection current state, không load toàn bộ User/content text hoặc cấp quyền public đọc bài.

10. Thay/dedup PostTopic own links, gồm pending/deleted theo nguồn; Suggested/Chosen feedback history không đổi sang target.

11. Interaction chuyển/dedup TopicFollow và earliest timestamp theo canonical contract; không phát follow notice hay feed history giả.

12. Phải recheck toàn bộ linked non-DRAFT, không public visibility count. Bất kỳ non-DRAFT nào chặn delete, kể cả hidden/deleted retained.

13. Chỉ zero mới được clear draft links/delete tombstone, không dùng count từ preview Admin.

14. Owner clear draft PostTopic links hợp lệ theo canonical, giữ lịch sử feedback và tombstone.

15. Dọn follows cùng transaction; failure rollback Topic links/catalog, không cleanup sau commit.

16. Tombstone nguồn đã merge/delete theo owner contract, không physical cascade history hoặc tạo redirect alias ngoài nguồn.

17. Required admin audit của actual mutation trong cùng transaction; không log success nếu fail.

18. Chỉ sau flush/commit thành công mới trả Merge/Delete receipt; guard release gắn transaction completion, không thả trước commit.

19. Controller map envelope, UI refetch catalog/follow state. Không có Notification/SSE mới nếu nguồn không yêu cầu.

<!-- sequence-steps:authored:end -->

## 6. Mapping DTO, owner queries và persistence

MergeInput{sourceId,targetId}; DeleteTopicInput{topicId}. MergeTopicReceipt giữ sourceId,targetId và affected counts do owner thực trả; DeleteTopicReceipt giữ retiredId/counts. PostStateList và UsageProjection là Post-owner scalar projections. Interaction transfer giữ earliest createdAt khi hai follows trùng theo canonical, không tạo two relation rows. Adapter names transferFollows/transferTopic cùng một implementation, không gọi cả hai.

## 7. Failure, concurrency và đánh đổi

Guard busy trả409/refetch; source/target tombstone hoặc state đổi không làm partial merge. Một Topic linked tới non-DRAFT hidden/deleted vẫn không được xóa. ORM cascade delete SuggestedTopic/ChosenTopic sai yêu cầu historical feedback. Khóa guard fail-fast là trade-off của concurrency design và vẫn cần integration test với Post writer; không tự tuyên bố đã loại deadlock.

Dùng service interface trực tiếp và một transaction cho required writes giúp tránh partial commit, đổi lại giữ khóa/fanout dài hơn. Chia mỗi owner thành transaction riêng làm giảm phạm vi khóa nhưng có thể commit nghiệp vụ khi điểm/thông báo chưa lưu, nên không đáp ứng hợp đồng hiện hành. Outbox/broker có thể tách delivery bền nhưng trái ADR hiện tại; không tự thêm. Provider/SSE ngoài transaction tránh giữ lock qua network, đổi lại delivery không atomic với commit và phải phục hồi bằng owner query/trạng thái đã lưu.

## 8. Tiêu chí kiểm thử khi implement

- IMP-01: Concurrent Post assignment và merge không mất/dup Topic link; guard busy kết thúc có kiểm soát.
- IMP-02: Follower đã follow cả A/B sau merge chỉ một B, earliest timestamp giữ đúng.
- IMP-03: Fail Follow transfer/audit rollback cả PostTopic/tombstone.
- IMP-04: Delete linked hidden/deleted non-DRAFT bị chặn, chỉ draft links mới clear.
- IMP-05: Feedback lịch sử vẫn giữ Topic IDs cũ khi merge/delete và anonymized user.
- IMP-06: Catalog guard được release cả exception/commit failure, giữ đến commit.

Các ca này là kế hoạch kiểm, chưa chạy runtime. Kiểm static diagrams không chứng minh SQL, isolation, FK hoặc deadlock đã đúng.

## 9. Quyết định và phụ thuộc cần review

- WF-04: chốt canonical facade tên InteractionTopicService với LifecycleService.
- Topic source GAP/canonical uniqueness/guard schema trong REVIEW Topic giữ mở.
- WF-05: merge nhiều posts một transaction cần đo, không chunk commit.

User review pending; runtime false. Không đóng GAP nguồn bằng lựa chọn kỹ thuật của workflow.

## 10. Snapshot nguồn

| Nguồn | SHA-256 |
|---|---|
| [.agent-instructions/skills/designing-class-diagrams/SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md) | `7789300ecd3efc3adaf862ca2468271594b49c226346b80da9aeb3fcbf1dc18e` |
| [.agents/.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md) | `663eee8b586f7fc4d48dbc0a9df8b033687419206f288f91fbd0e237dfaeb14c` |
| [.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md) | `fa7909e25bbbca77926292179878818b75124a50d424ac171135b313d43332fa` |
| [.agents/.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md) | `b5c627e68484ed2526bea790d3abea2973f29d47015fe6f5d1529b5b2472751f` |
| [.agents/.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md) | `5288e0912f110156e4402a37cc685d61649e338cec506ccdb0adb227ac2959b8` |
| [.agents/.gpt/system_analysis/output/class-design/workflow/CONTRACTS.md](../CONTRACTS.md) | `76cdf7cf5611b964d123fb2ffa52689e43b81760b292d249027df68b5854e3d2` |
| [source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java) | `a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28` |
| [source/backend/src/main/java/vn/ishare/common/service/interfaces/SseService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/SseService.java) | `68c368471669b534aaa9c6a5ca458068eb37124819a72f43473e5c4740426fb9` |
| [source/frontend/src/shared/api.ts](../../../../../../../source/frontend/src/shared/api.ts) | `1cb3b8ef0b32c76d0b9d4e21ea3b20b7b43fe56c4d3a3a742f7953bd85f03686` |
| [source/frontend/src/shared/sse.ts](../../../../../../../source/frontend/src/shared/sse.ts) | `61776e5bd0c0196f33031e094f00e056825faa4e7a8be8854bbba68718083c14` |
| [.agents/.gpt/system_analysis/output/class-design/topic/merge-topics/design.md](../../topic/merge-topics/design.md) | `f30c5a186e30012dc454bf0d1ec2103cb773be0c80fd99c985d026a1b9fa3507` |
| [.agents/.gpt/system_analysis/output/class-design/topic/delete-unused-topic/design.md](../../topic/delete-unused-topic/design.md) | `47a0009f0d96cac0d2e7b026a08b8601735c57667473c06760dbbdf1cb8b718b` |
| [.agents/.gpt/system_analysis/output/class-design/topic/create-topic/design.md](../../topic/create-topic/design.md) | `b3c082bf214b47c08c65f75cb9cbff2e852e403eea42ef2308ae85ddcacdebcc` |
| [.agents/.gpt/system_analysis/output/class-design/topic/assign-topic-to-own-post/design.md](../../topic/assign-topic-to-own-post/design.md) | `bde38a624d479b28fe2fe47b676ab9cbfec327ddc6eb8f981488037dfbae6226` |
| [.agents/.gpt/system_analysis/output/class-design/topic/suggest-and-confirm-topic/design.md](../../topic/suggest-and-confirm-topic/design.md) | `e24d4a4c9c2d6d7cd09fc39fefe53c8d002e2b406213cdc307e7fc8f1b028346` |
| [.agents/.gpt/system_analysis/output/class-design/interaction/cleanup-and-transfer-relations/design.md](../../interaction/cleanup-and-transfer-relations/design.md) | `d67e2c310f9991a518807e57a9d2a5a6a22130b8443034129463167e7fd2ded5` |
| [docs/specs/fr/FR-M05.md](../../../../../../../docs/specs/fr/FR-M05.md) | `eb85b5dcb56995d791ed28a8d72a2f91c95588d8cd8d4fb1e74a8aabc2d701aa` |
| [docs/specs/us/US-M05.md](../../../../../../../docs/specs/us/US-M05.md) | `1068c2ef4dc86d394fdbdc217b04153cfa69ea12ae996ac95a758aba92eac55b` |
| [docs/specs/scenarios/M05/SC-M05.md](../../../../../../../docs/specs/scenarios/M05/SC-M05.md) | `260936173d3b420a620c2e389c476ff9d0e22872ff03a5cfe1c28e97b0603764` |
| [docs/specs/fr/FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md) | `fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980` |
| [docs/specs/fr/FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md) | `05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b` |
| [docs/specs/fr/FR-M10.md](../../../../../../../docs/specs/fr/FR-M10.md) | `3e1010a76db6ef4c5870f42765e669095efc8d38c202271d9b200d2da0823d2c` |
| [docs/specs/fr/FR-M13.md](../../../../../../../docs/specs/fr/FR-M13.md) | `54630715cc1e391b9ea361247784af26200fc2f01c1b1da96ea56ed1f75f9982` |
| [docs/specs/us/US-M13.md](../../../../../../../docs/specs/us/US-M13.md) | `bda7188d565779d21d89941789c95ab05043620b4d0aba02b37456211445149a` |
| [docs/specs/scenarios/M13/SC-M13.md](../../../../../../../docs/specs/scenarios/M13/SC-M13.md) | `aa20a15d08c060e9199142102564a1b4c769c1e15ea04564b2e5af61a9af2009` |
| [docs/specs/fr/FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md) | `e86aca71e0415ee2e121a4fdc3628261be335e9d266fcf6e9654b2fdf3cd357e` |
| [docs/specs/us/US-M02.md](../../../../../../../docs/specs/us/US-M02.md) | `602954eae57291e6eecc2f9a20c3a6f0c5596949d8dd3c370bf84eb062510dc6` |
| [docs/specs/scenarios/M02/SC-M02.md](../../../../../../../docs/specs/scenarios/M02/SC-M02.md) | `e48d33cc37e887bf6732343783973402b9bf5960c0beb38646ed5cba659f5203` |
| [docs/specs/us/US-M07.md](../../../../../../../docs/specs/us/US-M07.md) | `a92bb6ef6814b185ae2d26884977b7703a2a064e269aebfff2eaf7575bd2d3a9` |
| [docs/specs/scenarios/M07/SC-M07.md](../../../../../../../docs/specs/scenarios/M07/SC-M07.md) | `eceb34c94dc8c938f5f2f929fb8b77a576b6d2aa0413b59a857b3dbb74cfb203` |
| [docs/specs/fr/FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md) | `d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a` |
| [docs/specs/us/US-M01.md](../../../../../../../docs/specs/us/US-M01.md) | `e40dec42fecc2693a770a7e9e843830e991282aaaa9be0b7f53c928ef955e1e9` |
| [docs/specs/scenarios/M01/SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md) | `5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227` |
| [source/backend/src/main/java/vn/ishare/topic/entity/ChosenTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/ChosenTopic.java) | `79c3338a8fe89e59ec3f250be04301496729375a33f83ad0a026de90ece9edbe` |
| [source/backend/src/main/java/vn/ishare/topic/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/package-info.java) | `74ef58210c6d5a22904c8a94e3fd34973af243e4136bd716ce1ac45b149ea3d1` |
| [source/backend/src/main/java/vn/ishare/topic/entity/PostTag.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/PostTag.java) | `cf1a99f903da9e0ed00026821c3ae4bfb61ccaac4abfaf3a2cec096061721a9c` |
| [source/backend/src/main/java/vn/ishare/topic/entity/PostTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/PostTopic.java) | `2429cf4c3552f536a027abec28107255ecee6fca04c825d6c376b7bce29f7f36` |
| [source/backend/src/main/java/vn/ishare/topic/entity/SuggestedTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/SuggestedTopic.java) | `72a0823d41aeee2eab761e69eb2d7f952b08b7ead1937289da805aba7b7e780c` |
| [source/backend/src/main/java/vn/ishare/topic/entity/Tag.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/Tag.java) | `81a5c1f20ea706b5a440d2ad4856d65e55c0eba4a317e1bea9922059698072f6` |
| [source/backend/src/main/java/vn/ishare/topic/entity/Topic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/Topic.java) | `9bcce1cae00ddfb493fa00220e146815c7ab7932b3ceeb020f5d497e84e46f9a` |
| [source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestion.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestion.java) | `90072b10f1dec94f41aa1b1f531d747963694684fdf64450ef49f045b3ec8b58` |
| [source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestionFeedback.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestionFeedback.java) | `b56398edd4f5d40d07842b71ac74b472adcbc4be231ef15f09a4312ebfd2aa4c` |
| [source/backend/src/main/java/vn/ishare/interaction/entity/Bookmark.java](../../../../../../../source/backend/src/main/java/vn/ishare/interaction/entity/Bookmark.java) | `f0f8f4d7d49c6453abb34640838598105452bcefa67fa3d3f217a75b5c2804dd` |
| [source/backend/src/main/java/vn/ishare/interaction/entity/Follow.java](../../../../../../../source/backend/src/main/java/vn/ishare/interaction/entity/Follow.java) | `a3032f66a8beea8bc9d5570d829b5c44c28bce5eca97abd112b507eadf9894d8` |
| [source/backend/src/main/java/vn/ishare/interaction/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/interaction/entity/package-info.java) | `9a6e1e94dc0369035dd5c21731cf0da40c02cdd7ce95f9e560eaf4af2e51b188` |
| [source/backend/src/main/java/vn/ishare/post/entity/Comment.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Comment.java) | `0ad9c5cd96a9ab8d02d3bf62b9f902d1c98484cb11805af2630e4d0984767704` |
| [source/backend/src/main/java/vn/ishare/post/entity/Mention.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Mention.java) | `62c01414f2049ba95113f2df2a85525a23e323f2473d927fa9ffaba579afdf30` |
| [source/backend/src/main/java/vn/ishare/post/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/package-info.java) | `322181a13755d590602b5e15d499adf6bbe741247a7073a328dfda029b5ec500` |
| [source/backend/src/main/java/vn/ishare/post/entity/Poll.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Poll.java) | `f5ddba3715b94af8bdbae6cff303b18b117a1bcb5a5d9cf2bf1dc017835098fb` |
| [source/backend/src/main/java/vn/ishare/post/entity/PollOption.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/PollOption.java) | `e2b3a602f5829d330dfe050c537e8b84b92a27df9e60693bb1db5b0ccb681df2` |
| [source/backend/src/main/java/vn/ishare/post/entity/PollSelection.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/PollSelection.java) | `391cddb621c38fa5055ecadbcff6c98807a3e9c854607afc21b6f1f712563142` |
| [source/backend/src/main/java/vn/ishare/post/entity/Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java) | `7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4` |
| [source/backend/src/main/java/vn/ishare/post/entity/PostAttachment.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/PostAttachment.java) | `e9808652dd1be77ed5cdbf6ef2361cf64ed6eb2cf52a19f481ddc96aea9f919d` |
| [source/backend/src/main/java/vn/ishare/post/entity/PostRevision.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/PostRevision.java) | `1e5894d9a68fb75af9b27eccb4150187653db722839e7ad1876be79941fb71aa` |
| [source/backend/src/main/java/vn/ishare/post/entity/Upvote.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Upvote.java) | `d4395ee375fa02a5ee78c9adcfd97427813ba813e40445e83acf0b01205b1944` |
| [source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java) | `db7cd2f28dce176533b0ba9aafcc4370c7272d5df55d9e6975f686914f65ee34` |
| [source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java) | `d4dfa22a0c042464c52043f803e99c29a9263ee1b7096d24a4473ee2efc25fb9` |
| [source/backend/src/main/java/vn/ishare/user/entity/package-info.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/package-info.java) | `e37895ea41948ded904c46f9eb2c129c4ddd212113df1de5095a2aacd9cfc6f2` |
| [source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java) | `002af31ce8a15756dca2575d2ba06c872323854af5a64566b16f21cc94017f12` |
| [source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java) | `265d91c4907fdcc73f6cda2ed0c02aa872d39dcffb27b306461d8c93d0759949` |
| [source/backend/src/main/java/vn/ishare/user/entity/Profile.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/Profile.java) | `195e2956c4de58f5c5e2767420f07eaf2962af2408ce0d0b8489291d6c7e5969` |
| [source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java) | `28a1ce923520b5ec0586c45294a2cf53e1d9f8deb356bae8eb9f55cfe1668d47` |
| [source/backend/src/main/java/vn/ishare/user/entity/User.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java) | `cc8781281372303269cf58c5426f55ce4faa9d9eaa35c4421663b708ee7e9b0b` |
| [source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/UserWarningStatus.java) | `f6f48093b579c8bfbaf9d6000b83a8b17ab284395bf0d22a69e214111aa509f0` |
