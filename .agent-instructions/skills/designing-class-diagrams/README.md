# Class diagrams for a functional flow

Use the delivered screen inventory, routes, UI kit, design decisions and screen artboards in the current checkout to model the FE. The ARCH v0.5 rerun brief still supplies the agreed backend decisions and run-specific output directory. Earlier UI audit notes provide history when tracing a change.

Use this skill to design complete iShare actor journeys. It reads project sources directly from the current checkout, then lists variants that change the design and asks you to confirm the flow list before detailing each journey. When the flow list is already confirmed or you authorize an uninterrupted run, it proceeds through verification and documents the decisions and open dependencies in the handoff.

Ask the agent to use `designing-class-diagrams` and give the feature scope and report language if needed. Each requested feature has one folder named `Mxx-<feature-name>/` directly under `.agents/.claude/system_analysis/output/class-design/`. A single-flow feature such as `M04-comment-and-reply/` holds its three documents and `diagrams/` at the root. A feature such as `M08-report-handling/` holds its variants in child folders such as `M08_post-report/` and keeps shared content in `M08_common/`.

1. **Analysis and static design results** records SC/US traceability, screen elements, visible and hidden fields, logical operations and typed server method contracts. [Template](output/module-analysis-design-template.md)
2. **Implementation detail** specifies calls, arguments, field assignments, persistence, errors and transaction boundaries. It embeds editable client and server UML exports and includes verification cases. [Template](output/module-design-detail-template.md)
3. **Report summary** embeds the class diagrams and separate client and server sequence diagrams. [Template](output/module-design-template.md)

The bundled M08 example shows how to share stages, contracts, and diagrams across four variants in one feature folder. It includes a worked user-report path with analysis, static design, execution, and report excerpts. [M08 worked example](references/m08-report-handling-example.md)

The skill documents reasonable implementation assumptions for gaps using existing SC GAP IDs where available. It raises only defects and blockers.

Run `python .agent-instructions/skills/designing-class-diagrams/tools/render_mermaid.py <feature-output-directory>` to regenerate SVGs from the adjacent Mermaid and image blocks. The tool uses Mermaid CLI (`mmdc` on PATH, or pass `--mmdc`) and writes a white background into each SVG. It reports each failed Markdown source and SVG path and keeps the existing exports if any diagram fails. Use `--check` to verify image paths and white backgrounds without rendering.

Use `analysis-design.md`, `detail.md`, and `report.md` in each flow folder. Before rendering, run `python .agent-instructions/skills/designing-class-diagrams/tools/sync_sequence_steps.py <feature-output-directory>` to add Mermaid numbering and synchronize the step lists in detail and report. Keep implementation contracts and field mappings in the detail.

The [local reference pack](references/class-diagram/README.md) contains the two source lessons with their figures, an excerpt of the design report and its numbered client (53 steps) and server (44 steps) walkthroughs. Use the grade-entry example across both lessons to see how analysis becomes static design. The worked Tag command shows how to apply the same method to iShare and how to check the FE return path and transaction outcome.
