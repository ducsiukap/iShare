import { useId, useRef, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { cx } from '@/shared/format'
import { Button } from './Button'
import { Icon } from './Icon'

export interface FileDropProps {
  /** Loại tệp FR cho phép (thuộc tính `accept`). */
  accept: string
  multiple?: boolean
  /** Dòng giải thích loại, dung lượng, số lượng tối đa. */
  hint?: ReactNode
  error?: ReactNode
  /** Tệp từ nút Chọn tệp hoặc kéo-thả — feature kiểm loại/dung lượng (`checkUpload`) rồi tải lên. */
  onFiles: (files: File[]) => void
  disabled?: boolean
}

/** FileDrop (UI-KIT 4.4): vùng kéo-thả luôn kèm nút Chọn tệp (QF-10). */
export function FileDrop({ accept, multiple = true, hint, error, onFiles, disabled = false }: FileDropProps) {
  const { t } = useTranslation()
  const inputRef = useRef<HTMLInputElement>(null)
  const errorId = useId()
  const [over, setOver] = useState(false)
  return (
    <div className="is-col app-gap-1">
      <div
        className={cx('is-drop', over && 'is-dragover')}
        aria-invalid={error ? true : undefined}
        aria-describedby={error ? errorId : undefined}
        onDragOver={(e) => {
          if (disabled) return
          e.preventDefault()
          setOver(true)
        }}
        onDragLeave={() => setOver(false)}
        onDrop={(e) => {
          e.preventDefault()
          setOver(false)
          if (!disabled && e.dataTransfer.files.length) onFiles(Array.from(e.dataTransfer.files))
        }}
      >
        <Icon name="upload" className="is-drop__ic" />
        {over ? (
          <span className="is-strong">{t('ui.fileDrop.release')}</span>
        ) : (
          <>
            <span>{t('ui.fileDrop.prompt')}</span>
            <Button size="sm" disabled={disabled} onClick={() => inputRef.current?.click()}>
              {t('ui.fileDrop.choose')}
            </Button>
          </>
        )}
        {hint ? <span className="is-tiny is-muted">{hint}</span> : null}
        <input
          ref={inputRef}
          type="file"
          accept={accept}
          multiple={multiple}
          hidden
          onChange={(e) => {
            if (e.target.files?.length) onFiles(Array.from(e.target.files))
            e.target.value = ''
          }}
        />
      </div>
      {error ? (
        <p className="is-field__error" id={errorId}>
          <Icon name="error" size="xs" />
          {error}
        </p>
      ) : null}
    </div>
  )
}
