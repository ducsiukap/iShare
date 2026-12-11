import i18n from 'i18next'
import { initReactI18next } from 'react-i18next'
import vi from './vi.json'

/**
 * DEC-128: giao diện chỉ tiếng Việt ở MS1 nhưng mọi chữ đi qua khóa i18n (một locale `vi`).
 * Translation keys such as `errors.RATE_LIMITED` are local copy identifiers, not wire error codes.
 * Quy ước khóa: `common.*`, `errors.*`,
 * `enums.<Kiểu>.<GIÁ_TRỊ>` (theo CD-SYS), `<feature>.*` cho chữ riêng của từng feature.
 */
void i18n.use(initReactI18next).init({
  lng: 'vi',
  fallbackLng: 'vi',
  resources: { vi: { translation: vi } },
  interpolation: { escapeValue: false }, // React đã tự escape
  returnNull: false,
})

export const t = i18n.t.bind(i18n)

/** Nhãn hiển thị của một giá trị kiểu liệt kê, ví dụ `tEnum('PublishState', 'PUBLISHED')`. */
export function tEnum(type: string, value: string): string {
  return i18n.t(`enums.${type}.${value}`, { defaultValue: value })
}

export default i18n
