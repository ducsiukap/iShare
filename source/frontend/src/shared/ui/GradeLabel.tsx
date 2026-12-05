import { useTranslation } from 'react-i18next'

export interface GradeLabelProps {
  /** 10, 11 hoặc 12. "Chưa khai" thì không render GradeLabel. */
  grade: 10 | 11 | 12
}

/** GradeLabel (UI-KIT 4.1): chữ đầy đủ "Lớp 10", không viết tắt. */
export function GradeLabel({ grade }: GradeLabelProps) {
  const { t } = useTranslation()
  return <span className="is-grade">{t('ui.grade', { grade })}</span>
}
