// Đồng bộ tài nguyên đã chốt của design system vào frontend (ARCH-001 §7.3, §7.7):
//   1. CSS và font: docs/specs/design/handoff/css/ → src/shared/styles/
//   2. Icon (Material Symbols Sharp, DD-UI-11/28): design system › assets/Icons/*.svg → src/shared/ui/icons.ts
// Không sửa tay các tệp đích; đổi token hay icon thì sửa nguồn rồi chạy lại `npm run sync:design`.
import { cpSync, existsSync, mkdirSync, readdirSync, readFileSync, writeFileSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const repo = resolve(root, '../..')
const cssSrc = join(repo, 'docs/specs/design/handoff/css')
const iconSrc = join(repo, 'docs/resources/design/canvas/design-system/project/assets/Icons')

for (const dir of [cssSrc, iconSrc]) {
  if (!existsSync(dir)) {
    console.error(`sync:design: không thấy ${dir}`)
    process.exit(1)
  }
}

const stylesDest = join(root, 'src/shared/styles')
mkdirSync(stylesDest, { recursive: true })
for (const name of ['tokens.vars.css', 'components.css', 'fonts']) {
  cpSync(join(cssSrc, name), join(stylesDest, name), { recursive: true })
  console.log(`sync:design: ${name}`)
}

const entries = readdirSync(iconSrc)
  .filter((f) => f.endsWith('.svg'))
  .sort()
  .map((f) => {
    const svg = readFileSync(join(iconSrc, f), 'utf8')
    const d = [...svg.matchAll(/ d="([^"]+)"/g)].map((m) => m[1]).join(' ')
    return `  '${f.slice(0, -4)}': '${d}',`
  })
writeFileSync(
  join(root, 'src/shared/ui/icons.ts'),
  `// Sinh bởi scripts/sync-design.mjs từ design system › assets/Icons — không sửa tay.\n` +
    `// Material Symbols Sharp (Apache-2.0), viewBox "0 -960 960 960".\n` +
    `export const ICON_PATHS = {\n${entries.join('\n')}\n} as const\n\n` +
    `export type IconName = keyof typeof ICON_PATHS\n`,
)
console.log(`sync:design: icons.ts (${entries.length} icon)`)
