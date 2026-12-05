import { routes } from '@/features/post/routes'

export function Bad() {
  return <div className="is-card is-ghost">{String(routes.length)}</div>
}
