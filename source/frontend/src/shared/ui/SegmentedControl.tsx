import { useRef, type KeyboardEvent } from 'react'

export interface SegmentedOption {
  value: string
  label: string
}

export interface SegmentedControlProps {
  /** Nhãn nhóm (`radiogroup`). */
  label: string
  options: SegmentedOption[]
  value: string
  onChange: (value: string) => void
}

/** SegmentedControl (UI-KIT 4.4): `radiogroup` 2–5 lựa chọn, phím mũi tên chuyển lựa chọn. */
export function SegmentedControl({ label, options, value, onChange }: SegmentedControlProps) {
  const refs = useRef<Array<HTMLButtonElement | null>>([])
  const index = Math.max(0, options.findIndex((o) => o.value === value))

  function onKeyDown(e: KeyboardEvent) {
    const step = e.key === 'ArrowRight' || e.key === 'ArrowDown' ? 1 : e.key === 'ArrowLeft' || e.key === 'ArrowUp' ? -1 : 0
    if (!step) return
    e.preventDefault()
    const next = (index + step + options.length) % options.length
    onChange(options[next].value)
    refs.current[next]?.focus()
  }

  return (
    <div className="is-seg" role="radiogroup" aria-label={label} onKeyDown={onKeyDown}>
      {options.map((o, i) => (
        <button
          key={o.value}
          ref={(el) => {
            refs.current[i] = el
          }}
          type="button"
          role="radio"
          className="is-seg__opt"
          aria-checked={o.value === value}
          tabIndex={i === index ? 0 : -1}
          onClick={() => onChange(o.value)}
        >
          {o.label}
        </button>
      ))}
    </div>
  )
}
