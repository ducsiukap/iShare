import { useId } from 'react'
import { useTranslation } from 'react-i18next'
import { formatNumber } from '@/shared/format'

export interface TrendSeries {
  name: string
  /** Một giá trị cho mỗi mốc trong `buckets`. */
  values: number[]
}

export interface TrendChartProps {
  title: string
  /** Cấp tiêu đề theo ngữ cảnh (`h2` khi nằm ngay dưới `h1`). */
  headingLevel?: 2 | 3
  /** Tối đa 3 chuỗi, màu `chart-1…3`; cột chồng. */
  series: TrendSeries[]
  /** Nhãn cột theo giờ, ngày hoặc tháng tùy khoảng thời gian (FR-M15-01.19). */
  buckets: string[]
  /** Tiêu đề cột đầu của bảng số liệu ("Ngày", "Giờ", "Tháng"). */
  bucketLabel: string
}

const W = 870
const H = 240
const LEFT = 32
const TOP = 8
const BASE = 212
const BAR = 48

/** Mốc trên trục tung: số "tròn" ≥ giá trị lớn nhất, chia đôi được. */
function niceMax(value: number): number {
  if (value <= 2) return 2
  const pow = 10 ** Math.floor(Math.log10(value))
  for (const step of [1, 2, 2.5, 5, 10]) {
    const candidate = step * pow
    if (candidate >= value && candidate % 2 === 0) return candidate
  }
  return Math.ceil(value / 2) * 2
}

/**
 * TrendChart (UI-KIT 4.7): biểu đồ cột chồng theo thời gian, SVG tự vẽ; luôn kèm bảng số liệu tương đương trong
 * `details` (không chỉ dựa vào hình).
 */
export function TrendChart({ title, headingLevel = 2, series, buckets, bucketLabel }: TrendChartProps) {
  const { t } = useTranslation()
  const titleId = useId()
  const shown = series.slice(0, 3)
  const totals = buckets.map((_, i) => shown.reduce((sum, s) => sum + (s.values[i] ?? 0), 0))
  const max = niceMax(Math.max(0, ...totals))
  const scale = (BASE - TOP) / max
  const slot = (W - LEFT) / Math.max(1, buckets.length)
  const Heading = headingLevel === 2 ? 'h2' : 'h3'
  return (
    <figure className="is-chart app-m-0">
      <div className="is-chart__head">
        <Heading className="is-chart__title" id={titleId}>
          {title}
        </Heading>
        <div className="is-legend">
          {shown.map((s, i) => (
            <span key={s.name} className="is-legend__item">
              <span className={`is-legend__sw is-legend__sw--${i + 1}`} />
              {s.name}
            </span>
          ))}
        </div>
      </div>
      <svg viewBox={`0 0 ${W} ${H}`} role="img" aria-labelledby={titleId}>
        {[0, max / 2, max].map((tick) => {
          const y = BASE - tick * scale
          return (
            <g key={tick}>
              <line className="is-chart__grid" x1={LEFT} x2={W} y1={y} y2={y} />
              <text className="is-chart__axis" x={LEFT - 8} y={y + 4} textAnchor="end">
                {formatNumber(tick)}
              </text>
            </g>
          )
        })}
        {buckets.map((bucket, i) => {
          const x = LEFT + slot * i + (slot - BAR) / 2
          let bottom = BASE
          return (
            <g key={bucket}>
              {shown.map((s, si) => {
                const v = s.values[i] ?? 0
                if (v <= 0) return null
                const h = v * scale
                bottom -= h
                return <rect key={s.name} className={`is-chart__s${si + 1}`} x={x} y={bottom} width={BAR} height={Math.max(0, h - 1)} />
              })}
              <text className="is-chart__axis" x={x + BAR / 2} y={H - 8} textAnchor="middle">
                {bucket}
              </text>
            </g>
          )
        })}
      </svg>
      <details className="is-details">
        <summary>{t('ui.chart.table')}</summary>
        <div className="is-tablebox app-mt-2">
          <table className="is-table is-table--compact">
            <thead>
              <tr>
                <th scope="col">{bucketLabel}</th>
                {shown.map((s) => (
                  <th key={s.name} scope="col" className="is-num">
                    {s.name}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {buckets.map((bucket, i) => (
                <tr key={bucket}>
                  <td>{bucket}</td>
                  {shown.map((s) => (
                    <td key={s.name} className="is-num">
                      {formatNumber(s.values[i] ?? 0)}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </details>
    </figure>
  )
}
