import { useEffect, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { ErrorPage } from '@/app/pages/ErrorPage'
import { ApiError } from '@/shared/api'
import { authCoordinator } from '@/shared/authCoordinator'
import {
  Button,
  DataTable,
  EmptyState,
  ErrorState,
  PageHeader,
  PageLayout,
  Pagination,
  SearchField,
  Skeleton,
  StatusLabel,
  showToast,
  type Column,
} from '@/shared/ui'
import {
  MOD_TAG_PAGE_SIZE,
  normalizeTagQuery,
  topicKeys,
  useDisableTagMutation,
  useEnableTagMutation,
  useModTags,
} from '../api'
import { TagStateDialog } from '../components/TagStateDialog'
import type { DialogError, ModTagItem, TagDialogTarget, TagStateAction } from '../types'

const SEARCH_DEBOUNCE_MS = 300

/** SCR-M05-04 — /mod/tags: danh mục quản trị Tag (vô hiệu hóa / kích hoạt lại). */
export default function ModTagsPage() {
  const { t } = useTranslation()
  const queryClient = useQueryClient()

  const [queryInput, setQueryInput] = useState('')
  const [debouncedQuery, setDebouncedQuery] = useState('')
  const [page, setPage] = useState(0)
  const [dialogTarget, setDialogTarget] = useState<TagDialogTarget | null>(null)
  const [submitError, setSubmitError] = useState<DialogError | null>(null)
  const [forbidden, setForbidden] = useState(false)

  // Gõ xong 300 ms mới tải lại danh sách (SCR-M05-04); đổi từ khóa thì về trang đầu ngay lúc gõ.
  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedQuery(queryInput), SEARCH_DEBOUNCE_MS)
    return () => window.clearTimeout(timer)
  }, [queryInput])

  const tagsQuery = useModTags({ query: debouncedQuery }, page, MOD_TAG_PAGE_SIZE)
  const disableMutation = useDisableTagMutation()
  const enableMutation = useEnableTagMutation()
  const pending = disableMutation.isPending || enableMutation.isPending

  function handleSearchChange(value: string) {
    setQueryInput(value)
    setPage(0)
  }

  function handleSearchSubmit(value: string) {
    setQueryInput(value)
    setDebouncedQuery(value)
    setPage(0)
  }

  function handleOpenDialog(tag: ModTagItem, action: TagStateAction) {
    setSubmitError(null)
    setDialogTarget({ tag, action })
  }

  function handleCloseDialog() {
    if (pending) return
    setDialogTarget(null)
    setSubmitError(null)
  }

  async function handleConfirmStateChange(tagId: number, action: TagStateAction, reason: string) {
    setSubmitError(null)
    try {
      const updated =
        action === 'DISABLE'
          ? await disableMutation.mutateAsync({ tagId, reason })
          : await enableMutation.mutateAsync({ tagId, reason })
      setDialogTarget(null)
      showToast({
        message: t(action === 'DISABLE' ? 'topic.modTags.toast.disabled' : 'topic.modTags.toast.enabled', {
          name: updated.name,
        }),
        tone: 'success',
      })
    } catch (error) {
      if (error instanceof ApiError) {
        if (error.status === 401) {
          // Giữ nguyên dialog và lý do; AppGate xử lý phiên hết hạn.
          return
        }
        if (error.status === 403) {
          void authCoordinator.refreshOnce()
          setDialogTarget(null)
          setForbidden(true)
          return
        }
        if (error.status === 404) {
          setDialogTarget(null)
          showToast({ message: t('topic.modTags.toast.notFound'), tone: 'warning' })
          void queryClient.invalidateQueries({ queryKey: topicKeys.modTagsRoot })
          return
        }
      }

      const errorTitle =
        action === 'DISABLE'
          ? t('topic.modTags.dialog.disableErrorTitle')
          : t('topic.modTags.dialog.enableErrorTitle')
      const fieldError = error instanceof ApiError && error.errors.length > 0 ? error.errors[0].message : null
      const detail =
        error instanceof ApiError && error.status === 400
          ? error.message
          : t('topic.modTags.dialog.networkErrorDetail')

      setSubmitError({ title: errorTitle, detail, fieldError })
    }
  }

  if (forbidden || (tagsQuery.error instanceof ApiError && tagsQuery.error.status === 403)) {
    return <ErrorPage kind="forbidden" />
  }

  const normalizedQuery = normalizeTagQuery(debouncedQuery)
  const items = tagsQuery.data?.items ?? []
  const totalPages = tagsQuery.data?.totalPages ?? 0

  const columns: Column<ModTagItem>[] = [
    {
      key: 'name',
      header: t('topic.modTags.colTag'),
      render: (row) => `#${row.name}`,
    },
    {
      key: 'postCount',
      header: t('topic.modTags.colPosts'),
      numeric: true,
      render: (row) => row.postCount,
    },
    {
      key: 'status',
      header: t('topic.modTags.colStatus'),
      render: (row) =>
        row.status === 'ACTIVE' ? (
          <StatusLabel tone="success">{t('topic.modTags.statusActive')}</StatusLabel>
        ) : (
          <StatusLabel icon="block">{t('topic.modTags.statusDisabled')}</StatusLabel>
        ),
    },
    {
      key: 'action',
      header: '',
      render: (row) => (
        <span className="is-row app-justify-end">
          {row.status === 'ACTIVE' ? (
            <Button variant="ghost" size="sm" className="app-tag-disable" aria-label={t('topic.modTags.rowDisable', { name: `#${row.name}` })} onClick={() => handleOpenDialog(row, 'DISABLE')}>
              {t('topic.modTags.actionDisable')}
            </Button>
          ) : (
            <Button variant="ghost" size="sm" className="app-tag-enable" aria-label={t('topic.modTags.rowEnable', { name: `#${row.name}` })} onClick={() => handleOpenDialog(row, 'ENABLE')}>
              {t('topic.modTags.actionEnable')}
            </Button>
          )}
        </span>
      ),
    },
  ]

  return (
    <PageLayout variant="admin">
      <PageHeader title={t('topic.modTags.title')} />

      <div className="app-topic-search">
        <SearchField
          defaultValue={queryInput}
          placeholder={t('topic.modTags.searchPlaceholder')}
          label={t('topic.modTags.searchLabel')}
          onQueryChange={handleSearchChange}
          onSubmit={handleSearchSubmit}
        />
      </div>

      {tagsQuery.isPending ? (
        <div className="is-col app-topic-loading" aria-busy="true">
          <span className="is-sr">{t('ui.loading')}</span>
          <Skeleton width="100%" />
          <Skeleton width="100%" />
          <Skeleton width="100%" />
          <Skeleton width="85%" />
        </div>
      ) : tagsQuery.isError ? (
        <ErrorState
          kind="error"
          title={t('topic.modTags.loadErrorTitle')}
          description={t('topic.modTags.loadErrorText')}
          actions={
            <Button variant="text-primary" onClick={() => void tagsQuery.refetch()}>
              {t('topic.modTags.retry')}
            </Button>
          }
        />
      ) : items.length === 0 ? (
        <EmptyState
          icon="tag"
          headingLevel={2}
          title={
            normalizedQuery
              ? t('topic.modTags.noResultTitle', { query: debouncedQuery.trim() })
              : t('topic.modTags.emptyTitle')
          }
          description={normalizedQuery ? t('topic.modTags.noResultDescription') : undefined}
        />
      ) : (
        <DataTable
          caption={t('topic.modTags.tableCaption')}
          columns={columns}
          rows={items}
          rowKey={(row) => row.id}
          loading={tagsQuery.isFetching}
          footer={totalPages > 1 ? <Pagination page={page} totalPages={totalPages} onPage={setPage} /> : undefined}
        />
      )}

      <TagStateDialog
        key={dialogTarget ? `${dialogTarget.action}-${dialogTarget.tag.id}` : 'closed'}
        target={dialogTarget}
        pending={pending}
        error={submitError}
        onClose={handleCloseDialog}
        onConfirm={handleConfirmStateChange}
      />
    </PageLayout>
  )
}
