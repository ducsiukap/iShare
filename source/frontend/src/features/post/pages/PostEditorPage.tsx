import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react'
import { EditorContent } from '@tiptap/react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams, useSearchParams } from 'react-router'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { UserPage } from '@/app/layouts/UserPage'
import { formatFileSize } from '@/shared/format'
import {
  Attachment,
  Button,
  EditorToolbar,
  ErrorState,
  FileDrop,
  Icon,
  IconButton,
  InlineAlert,
  Link,
  PollEditor,
  SectionCard,
  Select,
  StatusLabel,
  Switch,
  TextField,
  useRichEditor,
} from '@/shared/ui'
import type { PollDraft } from '@/shared/ui/PollEditor'
import { getGroup } from '@/features/group/api'
import { createPostDraft, getPostDetail, submitPost, updatePost, uploadTempAttachment } from '../api'
import { createMentionSuggestion } from '../components/mentionSuggestion'
import { emptyRichTextDocument, parseRichText, serializeRichText } from '../richText'
import type { AttachmentView, GradeLevel, PollDraftInput, PostDetailView, UploadView } from '../types'

const ALLOWED_ACCEPT =
  'image/jpeg,image/png,image/webp,application/pdf,.docx,.xlsx,.pptx'

const GRADE_OPTIONS: GradeLevel[] = ['GRADE_10', 'GRADE_11', 'GRADE_12']

function parsePositiveId(raw: string | null | undefined): number | null {
  if (!raw) return null
  const num = Number(raw)
  return Number.isInteger(num) && num > 0 ? num : null
}

function toPollInput(poll: PollDraft | null): PollDraftInput | null {
  if (!poll || !poll.endsAt) return null
  const parsed = new Date(poll.endsAt)
  return {
    options: poll.options,
    allowMultiple: poll.multiple,
    showResultBeforeVote: poll.showResultsBeforeVote,
    expiresAt: Number.isNaN(parsed.getTime()) ? poll.endsAt : parsed.toISOString(),
  }
}

export default function PostEditorPage() {
  const session = useSession()
  const { id } = useParams<{ id?: string }>()
  if (id === undefined) return <PostEditorForm key={`${session.epoch}:new`} />
  const postId = parsePositiveId(id)
  if (postId === null) return <UserPage><ErrorState kind="not-found" fullPage /></UserPage>
  return <LoadPostForEdit key={`${session.epoch}:${postId}`} postId={postId} epoch={session.epoch} />
}

function LoadPostForEdit({ postId, epoch }: { postId: number; epoch: string | null }) {
  const { t } = useTranslation()
  const [post, setPost] = useState<PostDetailView | null>(null)
  const [error, setError] = useState<'not-found' | 'forbidden' | 'error' | null>(null)
  const [request, setRequest] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    const generation = authCoordinator.captureGeneration()
    const isCurrent = () => !controller.signal.aborted &&
      authCoordinator.getSession().epoch === epoch &&
      authCoordinator.captureGeneration() === generation
    void getPostDetail(postId, controller.signal).then((view) => {
      if (!isCurrent()) return
      if (view.id !== postId || !view.isAuthor || view.lockLevel === 'FULLY_LOCKED' || view.publishState === 'DELETED') {
        setError('forbidden')
      } else if (view.content?.trim() && !parseRichText(view.content)) {
        setError('error')
      } else {
        setPost(view)
      }
    }).catch((failure: unknown) => {
      if (!isCurrent()) return
      if (failure instanceof ApiError && failure.status === 404) setError('not-found')
      else if (failure instanceof ApiError && (failure.status === 403 || failure.status === 401)) setError('forbidden')
      else setError('error')
    })
    return () => controller.abort()
  }, [postId, epoch, request])

  if (error) return <UserPage variant="three"><ErrorState kind={error} fullPage actions={error === 'error' ?
    <Button variant="text-primary" onClick={() => { setError(null); setRequest((value) => value + 1) }}>
      {t('ui.error.retry')}
    </Button> : undefined} /></UserPage>
  if (!post) return <UserPage variant="three"><p role="status">{t('post.detail.loading')}</p></UserPage>
  return <PostEditorForm initial={post} />
}

function PostEditorForm({ initial }: { initial?: PostDetailView }) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const session = useSession()
  const [searchParams] = useSearchParams()

  const [postId, setPostId] = useState(initial?.id ?? null)
  const groupId = initial ? initial.groupId : parsePositiveId(searchParams.get('group'))
  const isEdit = postId !== null

  const [title, setTitle] = useState(initial?.title ?? '')
  const [gradeLevel, setGradeLevel] = useState<GradeLevel | ''>(initial?.gradeLevel ?? '')
  const [isAnonymous, setIsAnonymous] = useState(initial?.isAnonymous ?? false)
  const [publishState, setPublishState] = useState(initial?.publishState ?? 'DRAFT')
  const [initialContent] = useState(() => parseRichText(initial?.content) ?? emptyRichTextDocument())
  const [groupAnonymousOn, setGroupAnonymousOn] = useState(false)
  const [savedAttachments, setSavedAttachments] = useState<AttachmentView[]>(initial?.attachments ?? [])
  const [savedPollOptions, setSavedPollOptions] = useState(initial?.poll?.options.map((option) => option.label) ?? null)
  const [attachments, setAttachments] = useState<UploadView[]>([])
  const [poll, setPoll] = useState<PollDraft | null>(null)
  const [uploadError, setUploadError] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [savedMessage, setSavedMessage] = useState(false)
  const [fields, setFields] = useState<Record<string, string>>({})
  const [busy, setBusy] = useState(false)
  const [uploading, setUploading] = useState(false)

  const pending = useRef(false)
  const active = useRef(true)
  const canPublish = publishState === 'DRAFT' || publishState === 'REJECTED'
  const canAddPoll = publishState === 'DRAFT' && savedPollOptions === null && poll === null

  useEffect(() => {
    active.current = true
    return () => {
      active.current = false
    }
  }, [])

  useEffect(() => {
    if (groupId === null) {
      setGroupAnonymousOn(false)
      setIsAnonymous(false)
      return
    }
    let mounted = true
    void Promise.resolve(getGroup(groupId))
      .then((g) => {
        if (mounted) setGroupAnonymousOn(Boolean(g?.isAnonymousOn))
      })
      .catch(() => {
        if (mounted) setGroupAnonymousOn(false)
      })
    return () => {
      mounted = false
    }
  }, [groupId])

  const mentionSuggestion = useMemo(
    () => createMentionSuggestion({ contextKind: 'POST', postId, groupId }),
    [postId, groupId],
  )

  const editor = useRichEditor({
    kind: 'post',
    content: initialContent,
    label: t('post.editor.contentLabel'),
    placeholder: t('post.editor.contentPlaceholder'),
    className: 'is-composer__doc',
    mentionSuggestion,
  })

  async function handleFiles(files: File[]) {
    if (pending.current || uploading || !files.length) return
    const epoch = session.epoch
    const generation = authCoordinator.captureGeneration()
    setUploading(true)
    setUploadError(null)
    try {
      for (const file of files) {
        const uploaded = await uploadTempAttachment(file)
        if (
          !active.current ||
          authCoordinator.getSession().epoch !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        setAttachments((prev) => [...prev, uploaded])
      }
    } catch (failure) {
      if (!active.current) return
      setUploadError(
        failure instanceof ApiError ? failure.message : t('post.editor.uploadFailed'),
      )
    } finally {
      if (active.current) setUploading(false)
    }
  }

  function handleAddPoll() {
    if (!canAddPoll) return
    setPoll({
      options: ['', ''],
      multiple: true,
      showResultsBeforeVote: false,
      endsAt: null,
    })
  }

  async function savePost(shouldPublish: boolean) {
    if (pending.current || uploading || !session.epoch || !editor || (shouldPublish && !canPublish)) return

    const epoch = session.epoch
    const generation = authCoordinator.captureGeneration()
    const isCurrent = () =>
      active.current &&
      authCoordinator.getSession().epoch === epoch &&
      authCoordinator.captureGeneration() === generation &&
      authCoordinator.getSession().status === 'ready'

    const contentJson = serializeRichText(editor.getJSON())
    const tempIds = attachments.map((item) => item.tempId)
    const pollInput = toPollInput(poll)

    pending.current = true
    setBusy(true)
    setError(null)
    setSavedMessage(false)
    setFields({})

    try {
      const saved = isEdit
        ? await updatePost(postId, {
            title,
            content: contentJson,
            gradeLevel: gradeLevel || null,
            isAnonymous: groupId !== null && isAnonymous,
            attachmentTempIds: tempIds,
            poll: pollInput,
          })
        : await createPostDraft({
            title,
            content: contentJson,
            gradeLevel: gradeLevel || null,
            isAnonymous: groupId !== null && groupAnonymousOn ? isAnonymous : false,
            groupId,
            attachmentTempIds: tempIds,
            poll: pollInput,
          })

      if (!isCurrent()) return
      setPostId(saved.id)
      setPublishState(saved.publishState)
      setSavedAttachments(saved.attachments.map(({ tempId, ...item }) => ({ id: tempId, ...item })))
      setAttachments([])
      if (pollInput) {
        setSavedPollOptions(pollInput.options)
        setPoll(null)
      }
      if (shouldPublish) {
        const result = await submitPost(saved.id)
        if (!isCurrent()) return
        navigate(`/p/${result.id}`, { replace: true })
        return
      }
      setSavedMessage(true)
    } catch (failure) {
      if (!isCurrent()) return
      if (failure instanceof ApiError && failure.status < 500) {
        setFields(
          Object.fromEntries(failure.errors.map((item) => [item.field, item.message])),
        )
        setError(failure.message)
      } else {
        setError(t('post.editor.saveUnknown'))
      }
    } finally {
      pending.current = false
      if (active.current) setBusy(false)
    }
  }

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    void savePost(false)
  }

  const aside = (
    <SectionCard compact title={t('post.editor.classifySection')}>
      <div className="is-col app-gap-4">
        <Select
          label={t('post.editor.gradeLabel')}
          value={gradeLevel}
          error={fields.gradeLevel}
          onChange={(event) => setGradeLevel(event.target.value as GradeLevel | '')}
          options={[
            { value: '', label: t('post.editor.noGrade') },
            ...GRADE_OPTIONS.map((value) => ({
              value,
              label: t(`enums.GradeLevel.${value}`),
            })),
          ]}
        />

        {groupId !== null && groupAnonymousOn ? (
          <Switch
            label={t('post.editor.anonymousLabel')}
            checked={isAnonymous}
            onCheckedChange={setIsAnonymous}
          />
        ) : null}

        <div className="is-row app-gap-2">
          <Button
            type="submit"
            form="post-editor-form"
            variant="ghost"
            busy={busy}
            disabled={uploading || !editor}
          >
            {isEdit ? t('post.editor.saveChanges') : t('post.editor.saveDraft')}
          </Button>
          {canPublish ? <Button
            type="button"
            variant="primary"
            busy={busy}
            disabled={uploading || !editor}
            onClick={() => void savePost(true)}
          >
            {t('post.editor.submit')}
          </Button> : null}
        </div>
      </div>
    </SectionCard>
  )

  return (
    <UserPage variant="three" aside={aside}>
      <div className="is-pagehead">
        <div className="is-row">
          <h1 className="is-h1">
            {isEdit ? t('post.editor.editTitle') : t('post.editor.newTitle')}
          </h1>
          <StatusLabel tone="neutral">{isEdit ? t(`user.profile.state.${publishState}`) : t('post.editor.draftBadge')}</StatusLabel>
        </div>
      </div>

      <form
        id="post-editor-form"
        className="is-layout__main"
        onSubmit={(event) => void handleSubmit(event)}
      >
        {error ? <InlineAlert tone="danger" title={error} /> : null}
        {savedMessage ? (
          <InlineAlert tone="success" title={t('post.editor.saved')}>
            {!initial && postId !== null ? <Link href={`/p/${postId}/edit`}>{t('post.editor.openSavedDraft')}</Link> : null}
          </InlineAlert>
        ) : null}

        <TextField
          label={t('post.editor.titleLabel')}
          maxLength={150}
          hint={t('post.editor.titleHint')}
          value={title}
          error={fields.title}
          onChange={(event) => setTitle(event.target.value)}
        />

        <div className="is-field">
          <span className="is-field__label">{t('post.editor.contentLabel')}</span>
          <div className="is-composer__box">
            <EditorToolbar
              editor={editor}
              kind="post"
              pollDisabled={!canAddPoll}
              onPoll={handleAddPoll}
              disabled={busy}
            />
            <EditorContent editor={editor} />
          </div>
        </div>

        <section className="is-col">
          <h2 className="is-label">{t('post.editor.attachmentsSection')}</h2>
          {savedAttachments.map((item) => (
            <Attachment key={item.id} file={{ id: String(item.id), name: item.fileName,
              kind: item.kind === 'IMAGE' ? 'image' : 'document', size: item.fileSize, url: item.fileUrl }} />
          ))}
          <FileDrop
            accept={ALLOWED_ACCEPT}
            hint={t('post.editor.attachmentsHint')}
            error={uploadError ?? undefined}
            disabled={busy || uploading}
            onFiles={(files) => void handleFiles(files)}
          />
          {attachments.length > 0 ? (
            <div className="is-col app-gap-2">
              {attachments.map((item) => (
                <div key={item.tempId} className="is-att">
                  <span className="is-att__thumb" aria-hidden="true">
                    <Icon name={item.kind === 'IMAGE' ? 'image' : 'description'} size="sm" />
                  </span>
                  <span className="is-att__main">
                    <span className="is-att__name">{item.fileName}</span>
                    <span className="is-att__meta">
                      {item.fileFormat} · {formatFileSize(item.fileSize)}
                    </span>
                  </span>
                  <IconButton
                    icon="close"
                    label={t('post.editor.removeAttachment')}
                    size="sm"
                    onClick={() =>
                      setAttachments((prev) =>
                        prev.filter((att) => att.tempId !== item.tempId),
                      )
                    }
                  />
                </div>
              ))}
            </div>
          ) : null}
        </section>

        {savedPollOptions ? (
          <section className="is-col">
            <h2 className="is-label">{t('post.editor.pollSection')}</h2>
            <ul>{savedPollOptions.map((label, index) => <li key={index}>{label}</li>)}</ul>
          </section>
        ) : null}

        {poll ? (
          <section className="is-col">
            <h2 className="is-label">{t('post.editor.pollSection')}</h2>
            <PollEditor
              value={poll}
              onChange={setPoll}
              onRemove={() => setPoll(null)}
              errors={{
                options: fields['poll.options'],
                endsAt: fields['poll.expiresAt'],
              }}
            />
          </section>
        ) : null}
      </form>
    </UserPage>
  )
}
