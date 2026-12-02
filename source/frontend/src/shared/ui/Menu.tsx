import type { ReactElement, ReactNode } from 'react'
import { Menu as BaseMenu } from '@base-ui/react/menu'
import { Link as RouterLink } from 'react-router'
import { cx } from '@/shared/format'
import { Icon, type IconName } from './Icon'

export type MenuEntry =
  | { type: 'item'; label: string; icon?: IconName; onSelect: () => void; danger?: boolean; disabled?: boolean }
  | { type: 'link'; label: string; icon?: IconName; href: string }
  | { type: 'checkbox'; label: string; icon?: IconName; checked: boolean; onCheckedChange: (checked: boolean) => void }
  | { type: 'separator' }

export interface MenuProps {
  /** Nút mở menu (IconButton "…" hoặc nút avatar) — phải nhận ref và props. */
  trigger: ReactElement
  /** Nhãn của menu (`aria-label`). */
  label: string
  items: MenuEntry[]
  /** Phần đầu menu (tên, @username trong menu tài khoản). */
  head?: ReactNode
  align?: 'start' | 'center' | 'end'
}

/** Menu (UI-KIT 4.8): `role="menu"`, phím mũi tên di chuyển, Esc đóng, trả focus về nút mở. */
export function Menu({ trigger, label, items, head, align = 'end' }: MenuProps) {
  return (
    <BaseMenu.Root>
      <BaseMenu.Trigger render={trigger} />
      <BaseMenu.Portal>
        <BaseMenu.Positioner className="app-layer" sideOffset={8} align={align}>
          <BaseMenu.Popup className="is-menu" aria-label={label}>
            {head ? <div className="is-menu__head">{head}</div> : null}
            {items.map((entry, i) => {
              switch (entry.type) {
                case 'separator':
                  return <BaseMenu.Separator key={i} className="is-menu__sep" />
                case 'link':
                  return (
                    <BaseMenu.LinkItem key={i} className="is-mi" render={<RouterLink to={entry.href} />}>
                      {entry.icon ? <Icon name={entry.icon} size="sm" /> : null}
                      {entry.label}
                    </BaseMenu.LinkItem>
                  )
                case 'checkbox':
                  return (
                    <BaseMenu.CheckboxItem
                      key={i}
                      className="is-mi"
                      checked={entry.checked}
                      onCheckedChange={(checked) => entry.onCheckedChange(checked)}
                    >
                      {entry.icon ? <Icon name={entry.icon} size="sm" /> : null}
                      {entry.label}
                    </BaseMenu.CheckboxItem>
                  )
                default:
                  return (
                    <BaseMenu.Item
                      key={i}
                      className={cx('is-mi', entry.danger && 'is-mi--danger')}
                      disabled={entry.disabled}
                      onClick={() => entry.onSelect()}
                    >
                      {entry.icon ? <Icon name={entry.icon} size="sm" /> : null}
                      {entry.label}
                    </BaseMenu.Item>
                  )
              }
            })}
          </BaseMenu.Popup>
        </BaseMenu.Positioner>
      </BaseMenu.Portal>
    </BaseMenu.Root>
  )
}
