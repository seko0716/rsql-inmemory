# rsql-inmemory

Filter and sort objects **in memory** with [RSQL](https://github.com/jirutka/rsql-parser) strings: the same syntax that [rsql-jpa-specification](https://github.com/perplexhub/rsql-jpa-specification) accepts, without a database.

```java
RSQLInMemoryFilter filter = RSQLInMemoryFilter.of("company.id=in=(2,5);userRoles.role.code=='admin'");
boolean matches = filter.test(user);                  // true / false
List<User> result = users.stream().filter(filter).toList();

List<User> sorted = RSQLInMemorySort.of("company.name,desc;id,asc,ic").sort(users);
```

## Features

- **Any object**: JavaBean, `record`, `Map`, `JsonNode`, nested structures of any depth. Converted with Jackson 3.
- **Filters**: all operators of rsql-jpa-specification: `==`, `!=`, `=gt=`, `=in=`, `=bt=`, `=na=`, `=like=`, `=ilike=`, `*`/`^` in comparisons, and so on.
- **Collections**: a path walks through the elements; it matches if any element matches.
- **Dates and time** are determined by the RSQL argument and compared by meaning:
  - `LocalDate`: `2018-01-01`;
  - `LocalTime`: `10:15`, `10:15:30.5`;
  - `OffsetTime`: `10:15+03:00`, `08:00Z`;
  - `Instant`: `2018-01-01T10:00:00Z`, `2018-01-01T13:00:00+03:00`.
- **Sorting** with the syntax of `RSQLJPASupport.toSort`: directions, `ic`, nested fields, `propertyPathMapper`, functions `@upper`, `@lower`, `@concat`, `@coalesce` with whitelist and blacklist.

## Quick start

### 1. Install rsql-common

The module depends on `rsql-common` from rsql-jpa-specification, which is not published to Maven Central under this identifier:

```bash
git clone https://github.com/perplexhub/rsql-jpa-specification.git
cd rsql-jpa-specification
mvn -pl rsql-common -am install -DskipTests
```

> The build requires **JDK 17**: Lombok 1.18.24 from upstream does not work on JDK 21 and 23.

### 2. Build the module

```bash
mvn clean install
```

### 3. Add the dependency

```xml
<dependency>
    <groupId>ru.seko0716</groupId>
    <artifactId>rsql-inmemory-filter</artifactId>
    <version>1.0-SNAPSHOT</version>
</dependency>
```

Requirements: Java 17+, Jackson 3 (`tools.jackson.core:jackson-databind:3.0.4`).

## Examples

```java
// Filter with settings
RSQLInMemoryFilter filter = RSQLInMemoryFilter.builder()
        .rsql("companyId=='*Inc*';code=like='$_'")
        .propertyPathMapper(Map.of("companyId", "company.id"))
        .likeEscapeCharacter('$')
        .build();

// Dates with offsets
record Event(LocalDate date, OffsetTime time, Instant at) {}
RSQLInMemoryFilter.of("time=='07:00Z'").test(event);   // true for 10:00+03:00
RSQLInMemoryFilter.of("at=='2018-01-01T10:00:00Z'").test(event);

// Sorting with a function
RSQLInMemorySort.builder()
        .sortQuery("@upper[name],asc")
        .procedureWhiteList(List.of("upper"))
        .build()
        .sort(users);
```

## Documentation

- [Guide (English)](docs/en/guide.md): the full reference for filtering, sorting, dates, functions and errors.
- [Руководство (русский)](docs/ru/guide.md): the same reference in Russian.
- [README (русский)](README.md).

## Project layout

| Path | Contents |
|---|---|
| `pom.xml`, `src/` | the `rsql-inmemory-filter` project: `RSQLInMemoryFilter`, `RSQLInMemorySort` |
| `docs/` | documentation in Russian and English |

## Limitations

- Sort functions are limited to `upper`, `lower`, `concat`, `coalesce`. Database functions and procedures are not executed in memory.
- `propertyWhitelist`/`propertyBlacklist` from the JPA version are not ported.
- `LocalDateTime` without an offset is compared as text.
- Sorting by a collection uses the minimum (`asc`) or maximum (`desc`) element, not duplicated rows as in SQL.
- `null` in sorting is the lowest value (first when ascending).

The full list of differences from SQL is in the [guide](docs/en/guide.md#10-differences-from-sql).

## License

The license is chosen by the repository owner. `rsql-common` and rsql-jpa-specification are distributed under the MIT license.
