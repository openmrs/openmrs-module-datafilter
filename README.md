# Data Filter
Provides a mechanism for filtering persistent data as a way to restrict access to data based on business rules.

Documentation for this module can be found [on the Wiki](https://wiki.openmrs.org/display/docs/Data+Filter).

## Core Compatibility

| OpenMRS Core  | Data Filter |
|---------------|-------------|
| `[2.3.1 - 2.3.5)` | `[1.x.x)`    |
| `2.4.x–2.7.x` | `2.0.x–2.2.x` |
| `2.8.8` | `2.3.0-SNAPSHOT` |

Full-text filter implementations for Core 2.8.8 implement `FullTextFilterPredicateProvider`.
The `implClass` in each `filters/fulltext/*.json` registration names a stateless provider with a public
no-argument constructor. Existing listeners supply parameters through `FullTextDataFilterContext`.
The legacy Sample Patients filter maps to the built-in patient ID provider.
