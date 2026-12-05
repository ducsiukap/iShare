import { useId } from 'react'
import { useTranslation } from 'react-i18next'
import { Button } from './Button'
import { Checkbox } from './Checkbox'
import { DateTimeField } from './DateTimeField'
import { IconButton } from './IconButton'
import { RadioGroup } from './Radio'

export interface PollDraft {
  options: string[]
  /** Chọn nhiều — mặc định bật. */
  multiple: boolean
  /** Hiện kết quả trước khi bình chọn — mặc định tắt. */
  showResultsBeforeVote: boolean
  /** Hạn kết thúc bắt buộc (ISO). */
  endsAt: string | null
}

export interface PollEditorProps {
  value: PollDraft
  onChange: (value: PollDraft) => void
  /** Bỏ bình chọn khỏi bài. */
  onRemove: () => void
  /** Lỗi: thiếu lựa chọn, thiếu hạn, hạn trước hiện tại. */
  errors?: { options?: string; endsAt?: string }
}

const MIN_OPTIONS = 2
const MAX_OPTIONS = 10

/** PollEditor (UI-KIT 4.2): tạo bình chọn trong trình soạn — 2–10 lựa chọn, mỗi bài một bình chọn. */
export function PollEditor({ value, onChange, onRemove, errors }: PollEditorProps) {
  const { t } = useTranslation()
  const baseId = useId()
  const setOption = (i: number, text: string) => onChange({ ...value, options: value.options.map((o, j) => (j === i ? text : o)) })
  return (
    <div className="is-poll">
      <div className="is-poll__head">
        <p className="is-poll__title">{t('ui.pollEditor.title')}</p>
        <Button variant="ghost" size="sm" onClick={onRemove}>
          {t('ui.pollEditor.remove')}
        </Button>
      </div>
      {value.options.map((option, i) => {
        const id = `${baseId}-${i}`
        return (
          <div key={i} className="is-field">
            <label className="is-sr" htmlFor={id}>
              {t('ui.pollEditor.option', { n: i + 1 })}
            </label>
            <div className="is-inputwrap">
              <input id={id} className="is-input" value={option} onChange={(e) => setOption(i, e.target.value)} />
              {value.options.length > MIN_OPTIONS ? (
                <span className="is-inputwrap__end">
                  <IconButton
                    size="sm"
                    icon="close"
                    label={t('ui.pollEditor.removeOption', { n: i + 1 })}
                    onClick={() => onChange({ ...value, options: value.options.filter((_, j) => j !== i) })}
                  />
                </span>
              ) : null}
            </div>
          </div>
        )
      })}
      {errors?.options ? <p className="is-field__error">{errors.options}</p> : null}
      {value.options.length < MAX_OPTIONS ? (
        <div>
          <Button variant="ghost" size="sm" icon="add" onClick={() => onChange({ ...value, options: [...value.options, ''] })}>
            {t('ui.pollEditor.addOption')}
          </Button>
        </div>
      ) : null}
      <div className="is-grid2">
        <RadioGroup
          legend={t('ui.pollEditor.mode')}
          name="poll-mode"
          value={value.multiple ? 'multiple' : 'single'}
          onChange={(v) => onChange({ ...value, multiple: v === 'multiple' })}
          options={[
            { value: 'single', label: t('ui.pollEditor.single') },
            { value: 'multiple', label: t('ui.pollEditor.multiple') },
          ]}
        />
        <div className="is-col">
          <Checkbox
            label={t('ui.pollEditor.showResults')}
            checked={value.showResultsBeforeVote}
            onChange={(e) => onChange({ ...value, showResultsBeforeVote: e.target.checked })}
          />
          <DateTimeField
            label={t('ui.pollEditor.endsAt')}
            value={value.endsAt}
            onChange={(endsAt) => onChange({ ...value, endsAt })}
            hint={t('ui.pollEditor.endsAtHint')}
            error={errors?.endsAt}
          />
        </div>
      </div>
      <span className="is-tiny is-muted">{t('ui.pollEditor.note')}</span>
    </div>
  )
}
