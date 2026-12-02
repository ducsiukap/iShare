// Chép CSS và font đã chốt của design system vào src/shared/styles (ARCH-001 §7.3, §7.7).
// Nguồn sự thật: docs/specs/design/handoff/css/ — không sửa tay các tệp đích; đổi token thì sửa nguồn rồi chạy lại.
import { cpSync, existsSync, mkdirSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const src = resolve(root, '../../docs/specs/design/handoff/css')
const dest = join(root, 'src/shared/styles')

if (!existsSync(src)) {
  console.error(`sync:design: không thấy ${src}`)
  process.exit(1)
}
mkdirSync(dest, { recursive: true })
for (const name of ['tokens.vars.css', 'components.css', 'fonts']) {
  cpSync(join(src, name), join(dest, name), { recursive: true })
  console.log(`sync:design: ${name}`)
}
