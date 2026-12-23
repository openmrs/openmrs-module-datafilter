# Data Filter
Provides a mechanism for filtering persistent data as a way to restrict access to data based on business rules.

Documentation for this module can be found [on the Wiki](https://wiki.openmrs.org/display/docs/Data+Filter).

## Building for OpenMRS 2.8.8

Run `mvn clean verify` with JDK 11. The OMOD is written to `omod/target/`.
OpenMRS supplies Hibernate Search 6 and Lucene 8.

Custom full-text filters must implement `org.openmrs.module.datafilter.FullTextFilter`.
Keep the JSON registration and parameter setters, remove `cacheMode`, and return
a Hibernate Search predicate from `getFilter`.
