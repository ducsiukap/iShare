<!-- Localize this template. Fill the analysis section before refining the static design. -->

# [Functional flow] — analysis and static design results

Record the confirmed variant, why it changes the design, the full journey, related FR/US/SC identifiers, and source versions and status. Link the shared detail, implementation detail and report.

Work through the [analysis lesson](../references/class-diagram/analysis.md) and the [corresponding static-design example](../references/class-diagram/static-design.md). For one screen, demonstrate how each field shown is obtained and how each submit control becomes an operation. Carry those controls and operations into section 2 by name.

## 1. Analysis results

### 1.1 Screen order and logical boundaries

Walk the SC events. State which screen or dialogue is reached at each step, its logical class, and any reuse.

### 1.2 Inputs, outputs, and submit controls

| SC ID and step or branch, US/FR source | Logical boundary | Component or attribute | Role (`in`, `out`, `sub`) | Data displayed or operation triggered |
|---|---|---|---|---|
| […] | [Screen or dialog] | […] | […] | […] |

### 1.3 Derived operations and ownership

| Operation ID and logical name | Trigger | Inputs and their source | Output or business state change | Logical owner and reason |
|---|---|---|---|---|
| A01 […] | […] | […] | […] | […] |

### 1.4 Logical class diagram

Document relevant entities and multiplicities. When a common diagram covers the structure, link to its single source and describe the variant's operations locally.

## 2. Static design results

### 2.1 Screen composition

Specify screen regions, data and visibility conditions using the handoff and analysis controls.

Name the screen ID, route, applicable DESIGN decision and delivered artboard states. For each state, record the entering event, the controls or copy that change, and the exit on success, retry or cancellation. Mark any interaction inferred for a related command as a design proposal.

### 2.2 Concrete client classes and attributes

| Boundary and concrete page or parent | Visible component or attribute, type | Data binding and display condition | Event, callback and destination |
|---|---|---|---|
| […] | […] | […] | […] |

| Owner | Hidden attribute, type and optionality | Initial value and source | Update or reset | Consumer, propagation or request mapping |
|---|---|---|---|---|
| […] | […] | […] | […] | […] |

### 2.3 Server classes, methods, and data access

| Module, package and layer | Class or contract, implementation owner | Responsibility |
|---|---|---|
| […] | […] | […] |

| Analysis operation | Declaring class and method | Typed inputs and source | Typed return and meaning | Purpose, caller and relevant errors or writes |
|---|---|---|---|---|
| […] | […] | […] | […] | […] |

### 2.4 Entities and resulting class diagrams

Map each entity operation and field to the CD/DB model. Reference the canonical client diagram and the consolidated backend diagram in the detail. Include those images in the report. Document implementation assumptions by existing SC GAP ID.
