export const policyHeading = /^(#{1,3})\s+(.+)$/
export function policyHeadings(content: string, versionId: number) {
  return content.split(/\r?\n/).flatMap((line, index) => {
    const match = line.match(policyHeading)
    return match ? [{ id: `policy-${versionId}-${index}`, label: match[2] }] : []
  })
}
