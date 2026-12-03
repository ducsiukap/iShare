import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { cx, formatFileSize } from '@/shared/format'
import { Button } from './Button'
import { Icon } from './Icon'
import { IconButton } from './IconButton'

export interface AttachmentFile {
  id: string
  name: string
  kind: 'image' | 'document'
  /** URL CDN (Cloudinary) khi đã tải lên. */
  url?: string | null
  size?: number
  /** Đang tải lên: 0–100. */
  progress?: number
  error?: ReactNode
}

export interface AttachmentProps {
  file: AttachmentFile
  /** Trong trình soạn: có nút gỡ / hủy tải. */
  editable?: boolean
  onRemove?: (id: string) => void
}

/** Loại tài liệu hiển thị (PDF, DOCX…) lấy từ đuôi tên tệp. */
function fileType(name: string): string {
  const dot = name.lastIndexOf('.')
  return dot >= 0 ? name.slice(dot + 1).toUpperCase() : ''
}

/** Attachment (UI-KIT 4.2): ảnh xem trước hoặc tài liệu (tên, loại, dung lượng, tải về); đang tải và lỗi trong trình soạn. */
export function Attachment({ file, editable = false, onRemove }: AttachmentProps) {
  const { t } = useTranslation()
  if (file.kind === 'image' && file.url && file.progress === undefined && !file.error) {
    return (
      <figure className="app-attimg">
        <a href={file.url} target="_blank" rel="noreferrer">
          <img src={file.url} alt={file.name} loading="lazy" />
        </a>
        {editable && onRemove ? <IconButton icon="close" size="sm" label={t('ui.attachment.remove', { name: file.name })} onClick={() => onRemove(file.id)} /> : null}
      </figure>
    )
  }
  const uploading = file.progress !== undefined && file.progress < 100 && !file.error
  return (
    <div className={cx('is-att', !!file.error && 'is-att--error')}>
      <span className="is-att__thumb">
        <Icon name={file.kind === 'image' ? 'image' : 'description'} />
      </span>
      <span className="is-att__main">
        <span className="is-att__name">{file.name}</span>
        {uploading ? (
          <div
            className="is-progress"
            role="progressbar"
            aria-label={t('ui.attachment.uploading', { name: file.name })}
            aria-valuenow={file.progress}
            aria-valuemin={0}
            aria-valuemax={100}
          >
            <div className="is-progress__fill" style={{ width: `${file.progress}%` }} />
          </div>
        ) : null}
        {file.error ? (
          <span className="is-field__error">
            <Icon name="error" size="xs" />
            {file.error}
          </span>
        ) : (
          <span className="is-att__meta">
            {uploading
              ? t('ui.attachment.progress', { percent: file.progress })
              : [fileType(file.name), file.size !== undefined ? formatFileSize(file.size) : null].filter(Boolean).join(' · ')}
          </span>
        )}
      </span>
      {editable && onRemove ? (
        uploading ? (
          <Button variant="ghost" size="sm" onClick={() => onRemove(file.id)}>
            {t('ui.attachment.cancel')}
          </Button>
        ) : (
          <IconButton icon="close" label={t('ui.attachment.remove', { name: file.name })} onClick={() => onRemove(file.id)} />
        )
      ) : file.url ? (
        <a className="is-iconbtn" href={file.url} download={file.name} aria-label={t('ui.attachment.download', { name: file.name })}>
          <Icon name="download" />
        </a>
      ) : null}
    </div>
  )
}
