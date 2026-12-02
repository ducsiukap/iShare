import { Tabs as BaseTabs } from '@base-ui/react/tabs'
import { Counter } from './Counter'

export interface TabItem {
  id: string
  label: string
  /** Hiện Counter trầm cạnh nhãn (tab hồ sơ). */
  count?: number
}

export interface TabsProps {
  /** Nhãn của `tablist`. */
  label: string
  tabs: TabItem[]
  value: string
  /** Tab đổi URL khi FR có (`/?tab=following`): trang gọi `setSearchParams` trong hàm này. */
  onChange: (id: string) => void
  /** Tab phụ (dạng chip nhỏ dưới tab chính, ví dụ Thịnh hành › Bài viết/Chủ đề/Tag). */
  sub?: boolean
}

/** Tabs (UI-KIT 4.8): `tablist`/`tab` với `aria-selected`, phím mũi tên chuyển tab. Nội dung tab do trang render. */
export function Tabs({ label, tabs, value, onChange, sub = false }: TabsProps) {
  return (
    <BaseTabs.Root value={value} onValueChange={(next) => onChange(String(next))}>
      <BaseTabs.List className={sub ? 'is-subtabs' : 'is-tabs'} aria-label={label}>
        {tabs.map((tab) => (
          <BaseTabs.Tab key={tab.id} value={tab.id} className={sub ? 'is-subtab' : 'is-tab'}>
            {tab.label}
            {tab.count !== undefined ? <Counter value={tab.count} muted /> : null}
          </BaseTabs.Tab>
        ))}
      </BaseTabs.List>
    </BaseTabs.Root>
  )
}
