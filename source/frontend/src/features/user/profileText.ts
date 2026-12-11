const segmenter = new Intl.Segmenter('vi', { granularity: 'grapheme' })
/** Same saved-value whitespace/newline rules as BioText; never rewrites the input draft. */
export function normalizeBio(raw: string): { value: string; count: number } {
  const value = raw.replace(/\r\n?/g, '\n').replace(/^\p{White_Space}+|\p{White_Space}+$/gu, '')
  return { value, count: Array.from(segmenter.segment(value)).length }
}
