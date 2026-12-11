import { Fragment } from 'react'
import { policyHeading } from '../policyDocument'
/** A deliberately small text/heading format; React escapes all HTML and Markdown URLs. */
export function SafePolicyRenderer({ content, versionId }: { content: string; versionId: number }) {
  return <div className="is-col">{content.split(/\r?\n/).map((line, index) => {
    const match = line.match(policyHeading)
    if (match) {
      const H = match[1].length === 1 ? 'h2' : match[1].length === 2 ? 'h3' : 'h4'
      return <H id={`policy-${versionId}-${index}`} key={index} tabIndex={-1}>{match[2]}</H>
    }
    return <Fragment key={index}>{line ? <p>{line}</p> : <br />}</Fragment>
  })}</div>
}
