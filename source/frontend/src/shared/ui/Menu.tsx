import type { ReactElement, ReactNode } from 'react'
import { Menu as BaseMenu } from '@base-ui/react/menu'
import { Link as RouterLink } from 'react-router'
import { cx } from '@/shared/format'
import { Icon, type IconName } from './Icon'

export type MenuEntry =
  /** `disabled` kèm `note`: mục tắt có dòng giải thích (ví dụ Thu hồi tin quá 5 phút). */
  | { type: 'item'; label: string; icon?: IconName; onSelect: () => void; danger?: boolean; disabled?: boolean; note?: string }
  | { type: 'link'; label: string; icon?: IconName; href: string }
  /** `menuitemcheckbox` (Tắt thông báo cho bài này). */
  | { type: 'checkbox'; label: string; icon?: IconName; checked: boolean; onCheckedChange: (checked: boolean) => void }
  /** Nhóm `menuitemradio` chọn một (Mod chọn mức khóa: Không khóa / Khóa bình luận / Khóa toàn bộ). */
  | { type: 'radio'; label: string; value: string; options: Array<{ value: string; label: string }>; onValueChange: (value: string) => void }
  /** Dòng chữ nhỏ không bấm được. */
  | { type: 'note'; text: string }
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

/**
 * Menu (UI-KIT 4.8): `role="menu"`, phím mũi tên di chuyển, Esc đóng, trả focus về nút mở. Mục theo quyền của người
 * xem; mục không có quyền thì không đưa vào `items`. Mục nguy hiểm (Xóa, Ban, Gỡ khỏi nhóm) đặt cuối.
 */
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
                case 'note':
                  return (
                    <p key={i} className="is-tiny is-muted app-menu-note">
                      {entry.text}
                    </p>
                  )
                case 'radio':
                  return (
                    <BaseMenu.RadioGroup key={i} aria-label={entry.label} value={entry.value} onValueChange={(v) => entry.onValueChange(String(v))}>
                      {entry.options.map((o) => (
                        <BaseMenu.RadioItem key={o.value} className="is-mi" value={o.value} closeOnClick>
                          {o.label}
                        </BaseMenu.RadioItem>
                      ))}
                    </BaseMenu.RadioGroup>
                  )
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
                  return [
                    <BaseMenu.Item
                      key={i}
                      className={cx('is-mi', entry.danger && 'is-mi--danger')}
                      disabled={entry.disabled}
                      onClick={() => entry.onSelect()}
                    >
                      {entry.icon ? <Icon name={entry.icon} size="sm" /> : null}
                      {entry.label}
                    </BaseMenu.Item>,
                    entry.note ? (
                      <p key={`${i}-note`} className="is-tiny is-muted app-menu-note">
                        {entry.note}
                      </p>
                    ) : null,
                  ]
              }
            })}
          </BaseMenu.Popup>
        </BaseMenu.Positioner>
      </BaseMenu.Portal>
    </BaseMenu.Root>
  )
}
