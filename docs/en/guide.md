# rsql-inmemory: guide

This guide describes the public API of the `rsql-inmemory-filter` module: filtering and sorting objects in memory with RSQL strings, which are accepted exactly as in [rsql-jpa-specification](https://github.com/perplexhub/rsql-jpa-specification).

See also: [README](../../README.en.md) · [Документация на русском](../ru/guide.md)

## Contents

1. [Setup](#1-setup)
2. [Filtering: `RSQLInMemoryFilter`](#2-filtering-rsqlinmemoryfilter)
3. [Operators](#3-operators)
4. [Nested fields and collections](#4-nested-fields-and-collections)
5. [Dates and time](#5-dates-and-time)
6. [Sorting: `RSQLInMemorySort`](#6-sorting-rsqlinmemorysort)
7. [Functions in sorting](#7-functions-in-sorting)
8. [Input objects and Jackson](#8-input-objects-and-jackson)
9. [Errors](#9-errors)
10. [Differences from SQL](#10-differences-from-sql)
11. [Thread safety](#11-thread-safety)

## 1. Setup

The module depends on `rsql-common` from `rsql-jpa-specification`, which is not published to Maven Central under this identifier. Install it locally:

```bash
git clone https://github.com/perplexhub/rsql-jpa-specification.git
cd rsql-jpa-specification
mvn -pl rsql-common -am install -DskipTests
```

> **Important:** building `rsql-common` requires **JDK 17**. Lombok 1.18.24 from the upstream project does not work on JDK 21 and 23.

Then build `rsql-inmemory` and add the dependency:

```bash
cd rsql-inmemory
mvn clean install
```

```xml
<dependency>
    <groupId>ru.seko0716</groupId>
    <artifactId>rsql-inmemory-filter</artifactId>
    <version>1.0-SNAPSHOT</version>
</dependency>
```

Requirements: Java 17+, Jackson 3 (`tools.jackson.core:jackson-databind:3.0.4`), `rsql-common`.

## 2. Filtering: `RSQLInMemoryFilter`

`RSQLInMemoryFilter` implements `java.util.function.Predicate<Object>`. It accepts any object and returns `true` if the object matches the query.

```java
RSQLInMemoryFilter filter = RSQLInMemoryFilter.of("company.id=in=(2,5);userRoles.role.code=='admin'");

boolean matches = filter.test(user);
List<User> result = users.stream().filter(filter).toList();
```

| Call | Description |
|---|---|
| `RSQLInMemoryFilter.of(rsql)` | Filter with default settings. `null` or a blank string matches every object. |
| `RSQLInMemoryFilter.builder()` | Builder with additional settings (below). |

`Builder` methods:

| Method | Default | Description |
|---|---|---|
| `rsql(String)` | — | The RSQL string. |
| `strictEquality(boolean)` | `false` | If `true`, `==` on strings is an exact match, without `*` and `^`. |
| `likeEscapeCharacter(Character)` | `null` | Escape character for LIKE, for example `'$'`. |
| `propertyPathMapper(Map<String,String>)` | empty | Property aliases: `"companyId" -> "company.id"`. |
| `objectMapper(JsonMapper)` | standard | Your own Jackson 3 mapper for converting objects into a tree. |
| `build()` | — | Creates the filter. A syntax error in RSQL is thrown here. |

```java
RSQLInMemoryFilter filter = RSQLInMemoryFilter.builder()
        .rsql("companyId=='*Inc*';code=like='$_'")
        .propertyPathMapper(Map.of("companyId", "company.id"))
        .likeEscapeCharacter('$')
        .build();
```


## 3. Operators

Operators and their syntax match rsql-jpa-specification.

| Operator | Syntax | Example |
|---|---|---|
| equal | `==` | `id==2`, `name=='Zoe'` |
| not equal | `!=` | `id!='2'` |
| greater than | `=gt=` or `>` | `id>'2'`, `id=gt='2'` |
| greater than or equal | `=ge=` or `>=` | `id=ge='2'` |
| less than | `=lt=` or `<` | `id=lt='2'` |
| less than or equal | `=le=` or `<=` | `id=le='2'` |
| in list | `=in=` | `id=in=(2,3)`, `id=in=('2','4')` |
| not in list | `=out=` | `id=out=(2,3)` |
| between (inclusive) | `=bt=` or `=between=` | `id=bt=('2','4')` |
| not between | `=nb=` or `=notbetween=` | `id=nb=(2,'5')` |
| null | `=na=`, `=null=`, `=isnull=` | `name=na=''` |
| not null | `=nn=`, `=notnull=`, `=isnotnull=` | `name=nn=''` |
| LIKE | `=like=` or `=ke=` | `name=like='ber'` |
| NOT LIKE | `=notlike=` or `=nk=` | `name=notlike='ber'` |
| equal, ignore case | `=icase=` or `=ic=` | `name=icase='may'` |
| LIKE, ignore case | `=ilike=` or `=ik=` | `name=ilike='BER'` |
| NOT LIKE, ignore case | `=inotlike=` or `=ni=` | `name=inotlike='BER'` |

Logical operators: `;` and `and` mean AND, `,` and `or` mean OR. Parentheses for grouping are supported by the standard RSQL parser.

### String specifics

- **`==` and `!=` with `*`** is a pattern: `company.name=='*Inc*'` searches for a substring, `'*Inc'` matches the end, `'Inc*'` matches the start.
- **`^` at the start** is a case-insensitive comparison: `company.name=='^fake company'`.
- **`*` and `^` together** give a case-insensitive LIKE: `company.name=='^*INC*'`.
- **`strictEquality(true)`** disables `*` and `^` in `==`.
- **`=like=`** wraps the argument in `%…%`, that is, it searches for a substring.
- **LIKE escaping:** with `likeEscapeCharacter('$')`, `code=like='$_'` searches for a literal `_` rather than any character.

### Empty values

```text
name==''     matches an empty string
name=na=''   matches null
```

`null` does not match any comparison except `=na=`/`=nn=`. So `city.name!='Moon'` does not return objects without a city, as in SQL.

## 4. Nested fields and collections

A dotted path walks through nested objects of any depth: `userRoles.role.code`, `a.b.c.d.e`.

A collection **matches if any of its elements matches**:

```text
userRoles.role.code=='admin'   the user has the admin role
tags=='tech'                   the company has the tech tag
statuses==ACTIVE               at least one status is ACTIVE
```

A missing field, a `null` object reference and an empty collection produce the value `NULL`. For `=na=` this is a match; for other operators it is not.

## 5. Dates and time

The comparison type is determined **by the RSQL argument**. The value from the object is converted to the same type and compared by meaning, not by text.

| Argument in RSQL | Type | Example |
|---|---|---|
| `2018-01-01` | `LocalDate` | `date=gt='2018-06-01'` |
| `10:15`, `10:15:30.5` | `LocalTime` | `time=='10:00'` equals `10:00:00` |
| `10:15+03:00`, `08:00Z` | `OffsetTime` | `time=='07:00Z'` equals `10:00+03:00` |
| `2018-01-01T10:00:00Z`, `2018-01-01T13:00:00+03:00` | `Instant` | `at=='2018-01-01T10:00:00Z'` |

Rules:

- `OffsetTime` is compared by the instant of the day in UTC. `10:00+03:00` equals `07:00Z`, and `09:00Z` is greater than `10:00+03:00`.
- `Instant` is compared by the point in time. Offsets `+03:00`, `-05:30` and `Z` are taken into account.
- Fractional seconds are supported down to nanoseconds.
- A string that is not a valid date or time is compared as text.
- If the value in the object cannot be parsed as the argument's type, `==` gives `false`, while `=gt=`, `=bt=` and similar throw `ConversionException`.
- Dates in the object may be `LocalDate`, `LocalTime`, `OffsetTime`, `Instant` or `String`. The internal mapper disables numeric date output (`WRITE_DATES_AS_TIMESTAMPS`), so dates are always converted to ISO text.

```java
record Event(String name, LocalDate date, OffsetTime time, Instant at) {}

RSQLInMemoryFilter.of("date=bt=('2018-01-01','2018-10-31');at=gt='2018-06-01T00:00:00Z'").test(event);
```

Not supported: `LocalDateTime` without an offset is compared as text. It needs a separate type.


## 6. Sorting: `RSQLInMemorySort`

The syntax matches `RSQLJPASupport.toSort` from rsql-jpa-specification:

```java
List<User> sorted = RSQLInMemorySort.of("company.name,desc;id,asc,ic").sort(users);
```

A sort string consists of keys separated by `;`. Each key is `field[,direction][,ic]`.

- **Direction:** `asc` (case-insensitive) sorts ascending, any other value sorts descending. The default is ascending.
- **`ic`** compares strings ignoring case. It has no effect on non-strings.
- **Empty parts** are skipped: `;;,;,,;` does not change the order, and neither does `null` or an empty string instead of a query.
- **Nested fields** and **`propertyPathMapper`** work as in the filter.
- **Dates and offsets** are sorted by meaning (see section 5).

```java
RSQLInMemorySort.of("status,desc;company.id,desc").sort(users);
RSQLInMemorySort.of("name").sort(users);                 // ascending
RSQLInMemorySort.of("code,desc,ic").sort(companies);     // ignore case

RSQLInMemorySort.builder()
        .sortQuery("userStatus,desc;companyId,desc")
        .propertyPathMapper(Map.of("userStatus", "status", "companyId", "company.id"))
        .build()
        .sort(users);
```

`sort` returns a new `List`; the source collection is not modified.

## 7. Functions in sorting

A sort key may be a function or a static value:

| Expression | Meaning |
|---|---|
| `@upper[code]` | value in upper case |
| `@lower[code]` | value in lower case |
| `@concat[@upper[code]\|name]` | concatenation of arguments; `null` is skipped |
| `@coalesce[name\|code]` | the first non-null value |
| `#123`, `#true`, `#null`, `#text` | static value |

Arguments are separated by `|`, and functions can be nested.

Functions are allowed **explicitly** through the whitelist and blacklist. These are function names, and regular expressions may be used in them:

```java
RSQLInMemorySort.builder()
        .sortQuery("@upper[name],asc")
        .procedureWhiteList(List.of("upper"))      // without a whitelist the function is forbidden
        .procedureBlackList(List.of("lower"))
        .build();
```

The check runs when the `RSQLInMemorySort` object is created, so the error shows up immediately:

- `FunctionNotWhiteListedException`: the function is not in the whitelist, or no whitelist is set;
- `FunctionBlackListedException`: the function is in the blacklist;
- `RSQLException`: the function is allowed but not supported in memory, or it has the wrong number of arguments.

Supported functions: `upper`, `lower`, `concat`, `coalesce`. Arbitrary database functions and procedures are not executed in memory.

## 8. Input objects and Jackson

Both classes accept any object and convert it into a Jackson 3 tree. JavaBeans, `record`, `Map`, `JsonNode` and nested structures of any depth are supported. Field names follow Jackson rules; `@JsonProperty` is respected.

```java
record Person(@JsonProperty("full_name") String name, Address address) {}

RSQLInMemoryFilter.of("full_name=='Zoe';address.city=='Moscow'").test(person); // true
```

Your own mapper is passed via `objectMapper(...)`. Its date settings are overridden: dates are always ISO text, otherwise comparison by meaning would not work. A ready `JsonNode` is used without conversion.

## 9. Errors

| Exception | When |
|---|---|
| `cz.jirutka.rsql.parser.RSQLParserException` | syntactically invalid RSQL string (thrown by `of`/`build`) |
| `ConversionException` (subclass of `RSQLException`) | a value in the object or an argument cannot be converted to the comparison type |
| `FunctionNotWhiteListedException`, `FunctionBlackListedException` | the sort function is not allowed (see section 7) |
| `RSQLException` | the sort function is not supported in memory, or has the wrong number of arguments |

Errors in filter values (for example, an unconvertible date in `=gt=`) are thrown during `test`, not when the filter is created. Therefore validate data or handle exceptions at call time.

## 10. Differences from SQL

Filtering and sorting in memory follow the semantics of the JPA version, with explicit differences.

| Topic | SQL (rsql-jpa-specification) | In memory (rsql-inmemory) |
|---|---|---|
| `null` in sorting | depends on the DBMS | the lowest value: first when ascending, last when descending (as in H2) |
| Sorting by a collection | rows are duplicated, one per element | one key per object: minimum for `asc`, maximum for `desc` |
| `@concat` with `null` | depends on the function | `null` is skipped, as the `CONCAT` function does |
| `@coalesce` | SQL function | the first non-null argument |
| String comparison | depends on the DB collation | `String.compareTo` (by character codes) |
| `ic` case folding | `LOWER` in the DB | `toLowerCase(Locale.ROOT)` |
| Function evaluation | in the DB | in memory, a limited set of functions |
| `propertyWhitelist`/`propertyBlacklist` | supported | not ported |

## 11. Thread safety

`RSQLInMemoryFilter` and `RSQLInMemorySort` are immutable and thread-safe after creation: one instance can be used from several threads. `Builder` objects are not thread-safe and must be used from one thread.

Any object is converted to a Jackson 3 tree: JavaBean, `record`, `Map`, nested structures. A ready `JsonNode` is used as is. `test(null)` does not match any value condition, except `=isnull=` and `=na=`.
