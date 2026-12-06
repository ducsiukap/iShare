<!-- Replace x with the flow's position in the report. Localize the headings to match the report language. -->

# 5. Design by module

## 5.x. [Functional flow]

Summarize the actor, trigger, outcome and scope. Link to the approved requirements, the analysis and static design results, and the implementation detail.

Use [the report excerpt](../references/class-diagram/report-5.1.2-5.1.3.pdf) when choosing participants. Printed pages 19–26 show classes and method contracts, 26–30 show the client journey and 30–36 show the server calls. The [numbered walkthrough](../references/class-diagram/analysis-service-sequence.md) demonstrates how construction and returns remain visible in the report.

### 5.x.2. Class diagrams

Summarize the principal technical responsibilities. Link to the analysis and static design results for the full screen inventory and operation mapping.

For a client flow, include a class diagram with participating screens, reusable UI components, callbacks, and presentation state. Include the shared API module when the flow uses it. Describe these as technical responsibilities. Put HTTP requests and responses in the sequence diagram. Omit the standalone interface-design section.

[![Client class diagram for this flow](diagrams/client-classes.svg)](diagrams/client-classes.svg)

For a server flow, show controllers, workflow, services, repositories, entities, and integration boundaries together in one class diagram. Represent HTTP endpoints on their controllers. Explain any invariants, proposed decisions, or unresolved design dependencies that affect the flow.

[![Consolidated server class diagram for this flow](diagrams/server-classes.svg)](diagrams/server-classes.svg)

### 5.x.3. Sequence diagrams

Under each sequence SVG, give the numbered messages from entry to outcome, including named calls, mapping, object construction, persistence, returns and relevant alternatives. Use the same step numbers as the image. Link to the detail's implementation contracts and cite the corresponding SC branches.

#### Client

[![Client sequence](diagrams/flow-client-sequence.svg)](diagrams/flow-client-sequence.svg)

#### Server

[![Server sequence](diagrams/flow-server-sequence.svg)](diagrams/flow-server-sequence.svg)

<!-- Derive the summary sequences from the detail. Retain the principal participants, decisions, state changes, meaningful construction and returns. Consolidate implementation-only calls when they obscure the journey. Give a condensed sequence its own Mermaid source, SVG and numbering. Reuse an existing SVG when its scope and level of detail already fit. -->
