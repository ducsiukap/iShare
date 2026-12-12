import { useTranslation } from 'react-i18next'
import '../user.css'

/** Divider from SCR-M01-01 / SCR-M01-04; decorative rules use the shared line token. */
export function AuthDivider() {
 const { t } = useTranslation()
 return <div className="user-auth-divider"><span className="is-small">{t('user.onboarding.or')}</span></div>
}
