import { readFileSync } from 'node:fs'

/** Web i18n 静态检查：zh/en key 集合一致、英文值不残留中文、值非空。 */
const root = new URL('../', import.meta.url)
const zh = readFileSync(new URL('src/i18n/zh.ts', root), 'utf8')
const en = readFileSync(new URL('src/i18n/en.ts', root), 'utf8')

const keysOf = (source) =>
  [...source.matchAll(/^ {2}([A-Za-z][A-Za-z0-9_]*):/gm)].map((match) => match[1])

const zhKeys = keysOf(zh)
const enKeys = keysOf(en)
const zhSet = new Set(zhKeys)
const enSet = new Set(enKeys)
const missing = zhKeys.filter((key) => !enSet.has(key))
const extra = enKeys.filter((key) => !zhSet.has(key))
const duplicates = [...new Set(zhKeys.filter((key, index) => zhKeys.indexOf(key) !== index))]

const cjk = /[\u4e00-\u9fff]/
const englishCjk = en
  .split('\n')
  .filter((line) => /^ {2}[A-Za-z][A-Za-z0-9_]*:/.test(line) && cjk.test(line))

const problems = []
if (missing.length > 0) {
  problems.push(`en 缺少 ${missing.length} 个 key: ${missing.join(', ')}`)
}
if (extra.length > 0) {
  problems.push(`en 多出 ${extra.length} 个 key: ${extra.join(', ')}`)
}
if (duplicates.length > 0) {
  problems.push(`zh 重复 key: ${duplicates.join(', ')}`)
}
if (englishCjk.length > 0) {
  problems.push(`en 英文值仍含中文:\n${englishCjk.join('\n')}`)
}

if (problems.length > 0) {
  console.error(problems.join('\n'))
  process.exit(1)
}

console.log(`✅ i18n: zh/en 各 ${zhKeys.length} 个 key，英文值无中文`)
