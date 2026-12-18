# rsql-inmemory

Фильтрация и сортировка объектов **в памяти** по строкам [RSQL](https://github.com/jirutka/rsql-parser) — тем же самым, что принимает [rsql-jpa-specification](https://github.com/perplexhub/rsql-jpa-specification), но без базы данных.

```java
RSQLInMemoryFilter filter = RSQLInMemoryFilter.of("company.id=in=(2,5);userRoles.role.code=='admin'");
boolean matches = filter.test(user);                  // true / false
List<User> result = users.stream().filter(filter).toList();

List<User> sorted = RSQLInMemorySort.of("company.name,desc;id,asc,ic").sort(users);
```

## Возможности

- **Любой объект**: JavaBean, `record`, `Map`, `JsonNode`, вложенные структуры любой глубины. Преобразование через Jackson 3.
- **Фильтры** — все операторы rsql-jpa-specification: `==`, `!=`, `=gt=`, `=in=`, `=bt=`, `=na=`, `=like=`, `=ilike=`, `*`/`^` в сравнениях и т. д.
- **Коллекции**: путь проходит по элементам, совпадение — если совпал любой элемент.
- **Даты и время** определяются по аргументу RSQL и сравниваются по смыслу:
  - `LocalDate` — `2018-01-01`;
  - `LocalTime` — `10:15`, `10:15:30.5`;
  - `OffsetTime` — `10:15+03:00`, `08:00Z`;
  - `Instant` — `2018-01-01T10:00:00Z`, `2018-01-01T13:00:00+03:00`.
- **Сортировка** с синтаксисом `RSQLJPASupport.toSort`: направления, `ic`, вложенные поля, `propertyPathMapper`, функции `@upper`, `@lower`, `@concat`, `@coalesce` с whitelist и blacklist.

## Быстрый старт

### 1. Установите rsql-common

Модуль зависит от `rsql-common` из rsql-jpa-specification, в Maven Central под этим идентификатором его нет:

```bash
git clone https://github.com/perplexhub/rsql-jpa-specification.git
cd rsql-jpa-specification
mvn -pl rsql-common -am install -DskipTests
```

> Сборка требует **JDK 17**: Lombok 1.18.24 из upstream не работает на JDK 21 и 23.

### 2. Соберите модуль

```bash
mvn clean install
```

### 3. Подключите зависимость

```xml
<dependency>
    <groupId>ru.seko0716</groupId>
    <artifactId>rsql-inmemory-filter</artifactId>
    <version>1.0-SNAPSHOT</version>
</dependency>
```

Требования: Java 17+, Jackson 3 (`tools.jackson.core:jackson-databind:3.0.4`).

## Примеры

```java
// Фильтр с настройками
RSQLInMemoryFilter filter = RSQLInMemoryFilter.builder()
        .rsql("companyId=='*Inc*';code=like='$_'")
        .propertyPathMapper(Map.of("companyId", "company.id"))
        .likeEscapeCharacter('$')
        .build();

// Даты с офсетами
record Event(LocalDate date, OffsetTime time, Instant at) {}
RSQLInMemoryFilter.of("time=='07:00Z'").test(event);   // true для 10:00+03:00
RSQLInMemoryFilter.of("at=='2018-01-01T10:00:00Z'").test(event);

// Сортировка с функцией
RSQLInMemorySort.builder()
        .sortQuery("@upper[name],asc")
        .procedureWhiteList(List.of("upper"))
        .build()
        .sort(users);
```

## Документация

- [Руководство (русский)](docs/ru/guide.md) — полный справочник по фильтрации, сортировке, датам, функциям и ошибкам.
- [Guide (English)](docs/en/guide.md) — the same reference in English.
- [README (English)](README.en.md).

## Структура проекта

| Путь | Содержимое |
|---|---|
| `pom.xml`, `src/` | проект `rsql-inmemory-filter`: `RSQLInMemoryFilter`, `RSQLInMemorySort` |
| `docs/` | документация на русском и английском |

## Ограничения

- Функции в сортировке ограничены `upper`, `lower`, `concat`, `coalesce`. Функции БД и процедуры в памяти не выполняются.
- `propertyWhitelist`/`propertyBlacklist` из JPA-версии не перенесены.
- `LocalDateTime` без офсета сравнивается как текст.
- Сортировка по коллекции использует минимум (`asc`) или максимум (`desc`) элементов, а не дубликаты строк, как SQL.
- `null` в сортировке — наименьшее значение (первым при возрастании).

Полный список отличий от SQL — в [руководстве](docs/ru/guide.md#10-отличия-от-sql).

## Лицензия

Проект распространяется под лицензией, которую укажет владелец репозитория. `rsql-common` и rsql-jpa-specification распространяются по лицензии MIT.
