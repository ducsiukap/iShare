import { useState, type ReactNode } from 'react'
import type { JSONContent } from '@tiptap/core'
import { useTheme } from '@/shared/theme'
import {
  ActionBar,
  Attachment,
  Avatar,
  AvatarUpload,
  Badge,
  Banner,
  Button,
  ChatComposer,
  Checkbox,
  Combobox,
  Comment,
  CommentComposer,
  CommentList,
  ConversationItem,
  Counter,
  DataTable,
  DateSeparator,
  DateTimeField,
  DescriptionList,
  Dialog,
  Drawer,
  EmptyState,
  ErrorState,
  FileDrop,
  FilterBar,
  GoogleButton,
  GradeLabel,
  GroupCard,
  Icon,
  IconButton,
  InlineAlert,
  LeaderboardRow,
  Link,
  List,
  ListItem,
  LoadMore,
  Menu,
  MessageBubble,
  MessageList,
  NotificationItem,
  PageHeader,
  Pagination,
  Poll,
  PollEditor,
  Popover,
  PostBody,
  PostCard,
  RadioGroup,
  RichText,
  SectionCard,
  SegmentedControl,
  Select,
  showToast,
  Skeleton,
  SkeletonPostList,
  StatTile,
  StatTiles,
  StatusLabel,
  StepIndicator,
  Switch,
  TableOfContents,
  Tabs,
  Tag,
  TagInput,
  TrendingRow,
  TextArea,
  TextField,
  Tooltip,
  TopicChip,
  TrendChart,
  UnreadDot,
  UpvoteButton,
  UserRow,
  WeeklyStar,
  type PollDraft,
} from '@/shared/ui'
import { UserPage } from '../layouts/UserPage'

/**
 * Trang xem UI Kit (`/__kit`, chỉ khi chạy dev): mọi component với các trạng thái chính, đổi theme để xem cả hai.
 * Dữ liệu mẫu lấy theo bộ giả lập của SC (U-LAN, bài P301…) — đây là dữ liệu, không phải chữ giao diện, nên viết
 * thẳng trong tệp. So từng khối với `preview.html` của design system (docs/resources/design/canvas/design-system/).
 */

const lan = { displayName: 'Phạm Ngọc Lan', username: 'lan_12', avatarUrl: null }
const duc = { displayName: 'Trần Minh Đức', username: 'minhduc_11', avatarUrl: null }
const now = Date.now()
const ago = (minutes: number) => new Date(now - minutes * 60_000).toISOString()

const sampleDoc: JSONContent = {
  type: 'doc',
  content: [
    {
      type: 'paragraph',
      content: [
        { type: 'text', text: 'Giải phương trình ' },
        { type: 'inlineMath', attrs: { latex: 'x^2 + 2x + 1 = 0' } },
        { type: 'text', text: ' bằng ' },
        { type: 'text', marks: [{ type: 'bold' }], text: 'ít nhất hai cách' },
        { type: 'text', text: ', rồi so sánh cách nào ' },
        { type: 'text', marks: [{ type: 'highlight' }], text: 'nhanh hơn' },
        { type: 'text', text: '.' },
      ],
    },
    { type: 'heading', attrs: { level: 1 }, content: [{ type: 'text', text: 'Cách 1: Dùng công thức nghiệm' }] },
    { type: 'blockMath', attrs: { latex: 'x = \\dfrac{-b}{2a} = -1' } },
    { type: 'heading', attrs: { level: 2 }, content: [{ type: 'text', text: 'Nhận dạng hằng đẳng thức' }] },
    {
      type: 'taskList',
      content: [
        { type: 'taskItem', attrs: { checked: true }, content: [{ type: 'paragraph', content: [{ type: 'text', text: 'Làm lại bài 1–5' }] }] },
        { type: 'taskItem', attrs: { checked: false }, content: [{ type: 'paragraph', content: [{ type: 'text', text: 'Hỏi cô về câu có tham số m' }] }] },
      ],
    },
    { type: 'blockquote', content: [{ type: 'paragraph', content: [{ type: 'text', text: 'Phương trình có nghiệm kép khi và chỉ khi Δ = 0.' }] }] },
    {
      type: 'codeBlock',
      attrs: { language: 'python' },
      content: [{ type: 'text', text: '# Đếm số chữ số\ndef dem_chu_so(n):\n    dem = 0\n    while n > 0:\n        n //= 10\n        dem += 1\n    return dem' }],
    },
    {
      type: 'paragraph',
      content: [
        { type: 'text', text: 'Bạn ' },
        { type: 'mention', attrs: { id: '2', label: 'minhduc_11' } },
        { type: 'text', text: ' gợi ý dùng ' },
        { type: 'text', marks: [{ type: 'code' }], text: 'n //= 10' },
        { type: 'text', text: '. Xem ' },
        { type: 'text', marks: [{ type: 'link', attrs: { href: 'https://example.com' } }], text: 'đề cương' },
        { type: 'text', text: '.' },
      ],
    },
  ],
}

const commentDoc: JSONContent = {
  type: 'doc',
  content: [{ type: 'paragraph', content: [{ type: 'text', text: 'Mẹo: nếu a và c là số chính phương thì thử hằng đẳng thức ' }, { type: 'text', marks: [{ type: 'code' }], text: '(x + 1)²' }] }],
}

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <SectionCard title={title}>
      <div className="is-col">{children}</div>
    </SectionCard>
  )
}

export default function KitPage() {
  const { theme, toggleTheme } = useTheme()
  const [dialog, setDialog] = useState(false)
  const [drawer, setDrawer] = useState(false)
  const [tab, setTab] = useState('trending')
  const [seg, setSeg] = useState('top')
  const [sw, setSw] = useState(true)
  const [radio, setRadio] = useState('a')
  const [page, setPage] = useState(0)
  const [combo, setCombo] = useState('')
  const [tags, setTags] = useState([{ id: 'daiso', name: 'daiso' }])
  const [topics, setTopics] = useState<Array<{ id: string; name: string; suggested?: boolean }>>([
    { id: '1', name: 'Toán học', suggested: true },
    { id: '2', name: 'Tin học', suggested: true },
  ])
  const [upvoted, setUpvoted] = useState(false)
  const [saved, setSaved] = useState(false)
  const [when, setWhen] = useState<string | null>(new Date(now + 86_400_000).toISOString())
  const [poll, setPoll] = useState<PollDraft>({ options: ['Phương pháp thế', 'Phân tích nhân tử'], multiple: true, showResultsBeforeVote: false, endsAt: null })

  return (
    <UserPage variant="two">
      <PageHeader
        title="UI Kit"
        subtitle="69 component của UI-KIT.md — chỉ hiện khi chạy dev"
        actions={
          <Button icon="refresh" onClick={toggleTheme}>
            Theme: {theme}
          </Button>
        }
      />

      <Section title="Hiển thị">
        <div className="is-row">
          <Avatar name="Phạm Ngọc Lan" size="sm" />
          <Avatar name="Trần Minh Đức" />
          <Avatar name="Mai Anh" size="lg" />
          <Avatar anonymous label="Ẩn danh" />
          <Avatar deleted size="sm" />
        </div>
        <div className="is-row">
          <Tag name="daiso" />
          <Tag name="bayes" onRemove={() => undefined} />
          <Tag name="dethi2025" off />
          <TopicChip name="Toán học" href="/search?topic=1" />
          <TopicChip name="Tin học" onSuggest={() => undefined} />
          <GradeLabel grade={10} />
          <Counter value={3} label="3 thông báo chưa đọc" />
          <Counter value={120} muted />
          <UnreadDot label="Chưa đọc" />
        </div>
        <div className="is-row">
          <Badge name="Cây bút triển vọng" achievedAt="2026-10-28T03:00:00Z" />
          <WeeklyStar />
        </div>
        <div className="is-row">
          <StatusLabel tone="success" icon="check_circle">Đã đăng</StatusLabel>
          <StatusLabel tone="warning" icon="schedule">Chờ duyệt</StatusLabel>
          <StatusLabel tone="danger" icon="block">Bị từ chối</StatusLabel>
          <StatusLabel tone="info" icon="shield_person">Mod</StatusLabel>
          <StatusLabel icon="visibility_off">Bị ẩn</StatusLabel>
          <StatusLabel plain icon="edit">(đã chỉnh sửa)</StatusLabel>
        </div>
      </Section>

      <Section title="Hành động">
        <div className="is-row">
          <Button variant="primary">Đăng bài</Button>
          <Button>Lưu nháp</Button>
          <Button variant="ghost">Hủy</Button>
          <Button variant="danger">Ban tài khoản</Button>
          <Button variant="primary" busy>
            Đang đăng…
          </Button>
          <Button variant="primary" size="sm" icon="edit">
            Viết bài
          </Button>
          <Button variant="primary" disabled>
            Đăng bài
          </Button>
        </div>
        <div className="is-row">
          <IconButton icon="notifications" label="Thông báo, 3 chưa đọc" badge={3} />
          <IconButton icon="more_horiz" label="Thêm thao tác" />
          <IconButton icon="content_copy" label="Sao chép" outline />
          <IconButton icon="delete" label="Xóa" disabled />
          <Tooltip content="In đậm (Ctrl+B)">
            <IconButton icon="format_bold" size="sm" label="In đậm" />
          </Tooltip>
          <GoogleButton onClick={() => undefined} />
          <Link href="/policy">Chính sách và Điều khoản</Link>
          <Link href="/u/lan_12" quiet>
            Phạm Ngọc Lan
          </Link>
        </div>
      </Section>

      <Section title="Nhập liệu">
        <div className="is-grid2">
          <div className="is-col">
            <TextField label="Email" type="email" placeholder="ban@vidu.com" />
            <TextField label="Username" value="Lan Pham" onChange={() => undefined} maxLength={20} error="Username chỉ gồm chữ thường a–z, số 0–9 và dấu gạch dưới." />
            <TextField label="Mật khẩu" type="password" defaultValue="matkhau123" hint="8–64 ký tự" />
            <TextField label="Link mời nhóm" copyable value="ishare.vn/g/81/moi/Xk29Lp" onCopied={() => showToast({ message: 'Đã sao chép link mời nhóm.', tone: 'info' })} />
            <TextArea label="Bio" optional maxChars={155} value="Thích Toán, đang ôn thi học sinh giỏi cấp trường." onChange={() => undefined} />
          </div>
          <div className="is-col">
            <Select label="Lớp/Khối" options={[{ value: '10', label: 'Lớp 10' }, { value: '11', label: 'Lớp 11' }, { value: '12', label: 'Lớp 12' }]} defaultValue="11" />
            <Checkbox label="Chỉ nội dung đang theo dõi" />
            <RadioGroup legend="Lý do báo cáo" name="kit-r" value={radio} onChange={setRadio} options={[{ value: 'a', label: 'Quấy rối/Bắt nạt' }, { value: 'b', label: 'Spam/Quảng cáo' }]} />
            <Switch label="Công tắc AI tổng" description="Tắt thì tìm kiếm dùng full-text" checked={sw} onCheckedChange={setSw} />
            <SegmentedControl label="Sắp xếp bình luận" value={seg} onChange={setSeg} options={[{ value: 'top', label: 'Top' }, { value: 'new', label: 'Mới nhất' }, { value: 'old', label: 'Cũ nhất' }]} />
            <DateTimeField label="Hạn kết thúc" value={when} onChange={setWhen} hint="Giờ Việt Nam" />
          </div>
        </div>
        <Combobox
          label="Gợi ý (Combobox)"
          value={combo}
          onInputChange={setCombo}
          emptyText={`Không có gợi ý cho "${combo}".`}
          options={['phương trình bậc hai', 'phương trình mũ'].filter((x) => x.includes(combo)).map((x) => ({ id: x, label: x, leading: <Icon name="history" size="sm" /> }))}
          onSelect={(o) => setCombo(String(o.id))}
        />
        <TagInput kind="tag" label="Tag" max={5} values={tags} onAdd={(v) => setTags([...tags, v])} onRemove={(id) => setTags(tags.filter((x) => x.id !== id))} suggestions={[{ id: 'phuongtrinh', name: 'phuongtrinh' }]} hint="Gõ rồi chọn trong gợi ý hoặc nhấn Enter để tạo Tag mới" />
        <TagInput kind="topic" label="Chủ đề" max={3} values={topics} onAdd={(v) => setTopics([...topics, v])} onRemove={(id) => setTopics(topics.filter((x) => x.id !== id))} ai={{ state: 'suggested', onSuggest: () => undefined }} />
        <TagInput kind="topic" label="Chủ đề" max={3} values={[]} onAdd={() => undefined} onRemove={() => undefined} ai={{ state: 'too-short', onSuggest: () => undefined }} />
        <TagInput kind="tag" label="Tag" max={5} values={[{ id: 'bayes', name: 'bayes' }]} onAdd={() => undefined} onRemove={() => undefined} disabledTags={['onthi']} hint="“#onthi” đang bị vô hiệu hóa nên hiện như chữ thường, không thành Tag." />
        <FileDrop accept="image/jpeg,image/png,image/webp" hint="Ảnh JPEG, PNG, WebP ≤5 MB · tối đa 10 ảnh" onFiles={(f) => showToast({ message: `${f.length} tệp`, tone: 'info' })} />
        <AvatarUpload name="Phạm Ngọc Lan" onSelect={() => undefined} />
      </Section>

      <Section title="Cấu trúc">
        <Tabs label="Bảng tin" value={tab} onChange={setTab} tabs={[{ id: 'trending', label: 'Thịnh hành' }, { id: 'following', label: 'Đang theo dõi' }, { id: 'newest', label: 'Mới nhất' }]} />
        <Tabs label="Hồ sơ" sub value="posts" onChange={() => undefined} tabs={[{ id: 'posts', label: 'Bài viết', count: 3 }, { id: 'bookmark', label: 'Bookmark', count: 12 }]} />
        <StepIndicator label="Các bước đăng ký" steps={['Tài khoản', 'Xác minh email', 'Thiết lập hồ sơ']} current={1} />
        <DescriptionList items={[{ term: 'Xử lý', detail: 'Cảnh cáo · mức MEDIUM' }, { term: 'Hạn khiếu nại', detail: '11/11/2026, 10:00' }]} />
        <TableOfContents items={[{ id: 'muc-1', label: 'Cách 1: Dùng công thức nghiệm' }, { id: 'muc-2', label: 'Nhận dạng hằng đẳng thức' }]} current="muc-1" />
        <div className="is-row">
          <Button onClick={() => setDialog(true)}>Mở Dialog</Button>
          <Button onClick={() => setDrawer(true)}>Mở Drawer</Button>
          <Menu
            label="Thao tác với bài viết"
            trigger={<IconButton icon="more_horiz" label="Thêm thao tác với bài viết" />}
            items={[
              { type: 'item', label: 'Sửa bài', icon: 'edit', onSelect: () => undefined },
              { type: 'checkbox', label: 'Khóa bình luận', icon: 'lock', checked: true, onCheckedChange: () => undefined },
              { type: 'separator' },
              { type: 'item', label: 'Xóa bài', icon: 'delete', danger: true, onSelect: () => undefined },
            ]}
          />
          <Popover trigger={<IconButton icon="notifications" label="Thông báo" />} title="Thông báo" width="420px" footer={<Link href="/notifications">Xem tất cả</Link>}>
            <NotificationItem actor={{ name: 'Trần Minh Đức' }} text={<><b>Trần Minh Đức</b> đã bình luận về bài <b>Giải phương trình bậc hai</b></>} time={ago(5)} href="/p/301" unread />
          </Popover>
        </div>
        <Pagination page={page} totalPages={12} onPage={setPage} />
        <LoadMore label="Tải thêm bài" loading={false} done={false} onLoadMore={() => undefined} />
        <Dialog
          open={dialog}
          onClose={() => setDialog(false)}
          title="Báo cáo bài viết"
          footer={
            <>
              <Button variant="ghost" onClick={() => setDialog(false)}>
                Hủy
              </Button>
              <Button variant="primary" onClick={() => setDialog(false)}>
                Gửi báo cáo
              </Button>
            </>
          }
        >
          <TextArea label="Mô tả" optional />
        </Dialog>
        <Drawer open={drawer} onClose={() => setDrawer(false)} title="Tóm tắt bài viết">
          <p className="app-m-0">Bài so sánh hai cách giải x² + 2x + 1 = 0.</p>
        </Drawer>
      </Section>

      <Section title="Phản hồi">
        <div className="is-row">
          <Button onClick={() => showToast({ message: 'Đã lưu bài vào Bookmark.' })}>Toast</Button>
          <Button onClick={() => showToast({ message: 'Chưa gửi được bình luận.', tone: 'danger', action: { label: 'Thử lại', onClick: () => undefined } })}>Toast lỗi</Button>
        </div>
        <InlineAlert tone="warning" title="Bài đang chờ duyệt">
          Bài sẽ hiện với mọi người sau khi Mod duyệt.
        </InlineAlert>
        <InlineAlert tone="danger" title="Bài bị từ chối" actions={<Button size="sm">Sửa bài</Button>}>
          Lý do: chép nguyên đề kiểm tra.
        </InlineAlert>
        <Banner message="Hệ thống bảo trì lúc 22:00–23:00 tối nay." tone="warning" onDismiss={() => undefined} />
        <div className="is-feed">
          <EmptyState icon="group" title="Bạn chưa tham gia nhóm nào" description="Bài trong các nhóm bạn tham gia sẽ hiện ở đây." actions={<Button variant="text-primary">Khám phá nhóm</Button>} />
        </div>
        <div className="is-feed">
          <ErrorState kind="not-found" actions={<Button variant="text-primary">Về trang chủ</Button>} />
        </div>
        <Skeleton variant="title" width="60%" />
        <SkeletonPostList count={1} />
      </Section>

      <Section title="Nội dung">
        <div className="is-feed">
          <PostCard title="Giải phương trình bậc hai" href="/p/301" excerpt="Mình đang ôn chương phương trình bậc hai…" author={lan} time={ago(90)} grade={10} topics={[{ name: 'Toán học', href: '/search?topic=1' }]} tags={['daiso', 'phuongtrinh']} upvotes={24} comments={5} />
          <PostCard title="Áp lực ôn thi cuối kỳ" href="/p/302" author={null} time={ago(400)} grade={12} group={{ name: 'CLB Văn', href: '/g/2' }} topics={[{ name: 'Kỹ năng mềm', href: '/search?topic=7' }]} tags={[]} upvotes={13} comments={14} />
        </div>
        <PostBody title="Giải phương trình bậc hai" author={lan} time={ago(90)} historyHref="/p/301/history" topics={[{ name: 'Toán học', href: '/search?topic=1' }]} grade={10} tags={['daiso']} content={sampleDoc}>
          <Attachment file={{ id: 'a1', name: 'de-cuong-on-tap-hk1.pdf', kind: 'document', url: '#', size: 1_258_291 }} />
        </PostBody>
        <ActionBar upvoted={upvoted} upvotes={24 + (upvoted ? 1 : 0)} onUpvote={() => setUpvoted(!upvoted)} comments={5} canSummarize onSummarize={() => setDrawer(true)} saved={saved} onSave={() => setSaved(!saved)} onReport={() => setDialog(true)} />
        <div className="is-row">
          <UpvoteButton pressed={false} count={24} onToggle={() => undefined} />
          <UpvoteButton pressed count={13} size="sm" onToggle={() => undefined} />
          <UpvoteButton pressed={false} count={24} disabled disabledReason="Bạn không upvote được bài của chính mình" onToggle={() => undefined} />
        </div>
        <div className="is-grid2">
          <Poll options={[{ id: '1', label: 'Phương pháp thế', votes: 7 }, { id: '2', label: 'Phân tích nhân tử', votes: 13 }]} multiple endsAt={new Date(now + 86_400_000).toISOString()} closed={false} myVotes={[]} onVote={() => undefined} />
          <Poll options={[{ id: '1', label: 'Phương pháp thế', votes: 7 }, { id: '2', label: 'Phân tích nhân tử', votes: 13 }]} multiple endsAt={new Date(now + 86_400_000).toISOString()} closed={false} myVotes={['2']} onVote={() => undefined} onRetract={() => undefined} />
          <Poll options={[{ id: '1', label: 'Phương pháp thế', votes: 7 }, { id: '2', label: 'Phân tích nhân tử', votes: 13 }]} multiple endsAt={ago(60)} closed myVotes={['2']} onVote={() => undefined} />
        </div>
        <PollEditor value={poll} onChange={setPoll} onRemove={() => undefined} />
        <Attachment file={{ id: 'a2', name: 'bayes.pdf', kind: 'document', progress: 64 }} editable onRemove={() => undefined} />
        <Attachment file={{ id: 'a3', name: 'bai-giang.pptx', kind: 'document', error: 'Tệp lớn hơn 20 MB.' }} editable onRemove={() => undefined} />
        <CommentList label="Bình luận">
          <Comment
            id={1}
            author={duc}
            time={ago(80)}
            upvotes={12}
            onUpvote={() => undefined}
            onReply={() => undefined}
            menu={<IconButton icon="more_horiz" size="sm" label="Thêm thao tác với bình luận của Trần Minh Đức" />}
            replies={
              <Comment id={2} author={lan} isPostAuthor time={ago(30)} quote="Trần Minh Đức: Mẹo của mình…" upvotes={3} upvoted onUpvote={() => undefined}>
                <RichText content={commentDoc} kind="comment" />
              </Comment>
            }
          >
            <RichText content={commentDoc} kind="comment" />
          </Comment>
          <Comment id={3} author={null} time={ago(20)} removed>
            {null}
          </Comment>
          <Comment id={4} author={null} time={ago(15)} deleted>
            {null}
          </Comment>
          <Comment id={5} author={lan} time={ago(12)} upvotes={2} onUpvote={() => undefined} onReply={() => undefined} lock="all" lockReason="Bài đã bị khóa toàn bộ.">
            <RichText content={commentDoc} kind="comment" />
          </Comment>
        </CommentList>
        <CommentComposer viewer={{ displayName: 'Mai Anh' }} onSubmit={() => showToast({ message: 'Đã gửi bình luận.' })} />
        <CommentComposer viewer={{ displayName: 'Mai Anh' }} blocked={{ reason: 'Tác giả đã khóa bình luận của bài này.' }} onSubmit={() => undefined} />
      </Section>

      <Section title="Danh sách, thông báo và chat">
        <List>
          <ListItem leading={<Icon name="category" size="sm" />} title="Toán học" subtitle="1.284 bài viết" href="/search?topic=1" actions={<Button size="sm">Bỏ theo dõi</Button>} />
          <ListItem leading={<Icon name="history" size="sm" />} title="Bản sửa lúc 08/11/2026, 09:00" subtitle="Bản hiện tại" href="#" current />
        </List>
        <List>
          <UserRow user={{ ...lan, grade: 11 }} roleLabel="Owner" actions={<Button size="sm" aria-pressed>Đang theo dõi</Button>} />
          <UserRow user={null} />
        </List>
        <div className="is-grid3">
          <GroupCard name="CLB Toán" href="/g/1" description="Trao đổi đề luyện tập và lời giải." visibility="PUBLIC" memberCount={128} action={<Button variant="primary" size="sm">Tham gia</Button>} />
          <GroupCard name="CLB Giải trí 12A" href="/g/3" visibility="PRIVATE" memberCount={38} locked />
        </div>
        <List ordered>
          <LeaderboardRow rank={1} user={duc} points={42} weeklyStar />
          <LeaderboardRow rank={2} user={lan} points={18} />
          <LeaderboardRow rank={4} user={null} points={9} />
        </List>
        <List ordered label="Trending Chủ đề">
          <TrendingRow rank={1} kind="topic" name="Ngữ văn" href="/search?topic=2" points={12} />
          <TrendingRow rank={2} kind="tag" name="hinhkhonggian" href="/search?tag=hinhkhonggian" points={9} />
        </List>
        <div className="is-list">
          <NotificationItem actor={{ name: 'Hà Thu' }} text={<><b>Hà Thu</b> và 6 người khác đã upvote bài của bạn</>} time={ago(60)} href="/p/301" />
          <NotificationItem icon="shield_person" text={<>Admin đề xuất bạn làm <b>Moderator</b>.</>} time={ago(1500)} unread proposal={{ state: 'open', onAccept: () => undefined, onReject: () => undefined }} />
          <NotificationItem icon="shield_person" text={<>Admin đề xuất bạn làm <b>Moderator</b>.</>} time={ago(3000)} proposal={{ state: 'answered', answer: 'accepted' }} />
          <NotificationItem icon="shield_person" text={<>Admin đề xuất bạn làm <b>Moderator</b>.</>} time={ago(6000)} proposal={{ state: 'expired' }} />
        </div>
        <div className="is-list">
          <ConversationItem href="/messages/1" name="Trần Minh Đức" lastMessage="Mai mình gửi lời giải câu 6 nhé" time={ago(5)} unread />
          <ConversationItem href="/messages/2" name="Nhóm ôn thi Toán 11" lastMessage="Bạn: Tối nay 8 giờ mình học online" time={ago(1500)} current muted />
        </div>
        <MessageList label="Nhóm ôn thi Toán 11">
          <DateSeparator>Hôm nay</DateSeparator>
          <MessageBubble sender={{ name: 'Trần Minh Đức' }} showSender text="Câu 6 dùng định lý ba đường vuông góc nhé." time={ago(10)} />
          <MessageBubble mine text="Ok mình thử" time={ago(8)} />
          <MessageBubble mine recalled text="" time={ago(7)} />
          <MessageBubble sender={{ name: 'Người cũ' }} senderState="deleted" showSender text="Hẹn gặp ở buổi ôn tối thứ Năm" time={ago(6)} />
          <MessageBubble sender={{ name: 'Phạm Ngọc Lan' }} showSender text="Tối nay 8 giờ học online nhé" time={ago(5)} receipt={[{ name: 'Trần Minh Đức' }, { name: 'Hà Thu' }]} />
        </MessageList>
        <ChatComposer onSend={(text) => { showToast({ message: text, tone: 'info' }) }} />
      </Section>

      <Section title="Quản trị">
        <FilterBar label="Bộ lọc" onClear={() => undefined} active={[{ key: 'topic', label: 'Toán học' }, { key: 'tag', label: 'phuongtrinh', kind: 'tag' }]} onRemove={() => undefined} resultText="· 37 kết quả">
          <Select label="Thời gian" size="sm" options={[{ value: 'week', label: 'Tuần này' }, { value: 'all', label: 'Tất cả' }]} />
        </FilterBar>
        <DataTable
          caption="Hàng chờ báo cáo"
          rowKey={(r) => r.id}
          selectedKey="K79"
          sort={{ key: 'priority', dir: 'desc' }}
          onSortChange={() => undefined}
          columns={[
            { key: 'id', header: 'Vụ', strong: true, render: (r) => r.id },
            { key: 'target', header: 'Đối tượng', truncate: true, render: (r) => <Link href="#" quiet>{r.target}</Link> },
            { key: 'priority', header: 'Ưu tiên', numeric: true, sortable: true, render: (r) => r.priority },
            { key: 'status', header: 'Trạng thái', render: (r) => <StatusLabel tone={r.held ? 'info' : 'warning'}>{r.held ? 'Đang giữ: Mai' : 'Mở · chưa ai giữ'}</StatusLabel> },
          ]}
          rows={[
            { id: 'K81', target: 'Bài P81 — “Ai giải hộ mình bài này với…”', priority: 16, held: false },
            { id: 'K79', target: 'Nhóm G81 — “CLB Giải trí 12A”', priority: 14, held: true },
          ]}
          footer={
            <>
              <span>2 vụ · xếp theo ưu tiên</span>
              <Pagination page={0} totalPages={2} onPage={() => undefined} />
            </>
          }
        />
        <StatTiles label="Tài khoản theo trạng thái">
          <StatTile label="ACTIVE" value={1284} sub="Toàn thời gian" />
          <StatTile label="BANNED" value={4} />
        </StatTiles>
        <TrendChart
          title="Cảnh cáo đã ra theo mức · 7 ngày"
          bucketLabel="Ngày"
          buckets={['19/11', '20/11', '21/11', '22/11', '23/11', '24/11', '25/11']}
          series={[
            { name: 'LIGHT', values: [3, 5, 2, 6, 4, 1, 3] },
            { name: 'MEDIUM', values: [1, 2, 1, 3, 2, 0, 2] },
            { name: 'HEAVY', values: [0, 1, 0, 1, 2, 0, 1] },
          ]}
        />
      </Section>
    </UserPage>
  )
}
