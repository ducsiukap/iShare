# Mxx-00 — [Scope] common detail

Record the confirmed flow list, its design-changing variants, and source versions and statuses.

| Flow | Actor, entry and outcome | Design difference | SC/US coverage | Detail and report |
|---|---|---|---|---|
| […] | […] | […] | […] | […] |

Use the [paired analysis and design examples](../references/class-diagram/README.md) for each shared stage. Give the stage its own control-to-operation and return-to-screen trace so variants can cite it directly.

## Shared contracts and stages

For each shared stage, trace the scenario in actor order. Keep the resulting analysis and static design together with that stage.

| SC step and observed outcome | Screen or dialog | Named input, output or submit control | Logical operation, inputs, result and owner |
|---|---|---|---|
| […] | […] | […] | […] |

| Control and FE handoff state | Component and event | Visible data and hidden state (type, owner, source, reset) | Request or local action | Result or error shown |
|---|---|---|---|---|
| […] | […] | […] | […] | […] |

| Operation | Implementing package, class and method | Typed inputs and output | Repository query, entity operation and fields affected | Transaction and failure behavior |
|---|---|---|---|---|
| […] | […] | […] | […] | […] |

Show the FE and BE call order for this stage. Link each variant to the stage and describe its own branches locally. Record shared gaps by SC GAP ID.

## Client diagrams

Write each shared Mermaid source once and embed its SVG immediately below. Flows embed the same image and link to this section.

## Server diagrams

Apply the same convention to server diagrams. Include transaction and async boundaries where applicable.
