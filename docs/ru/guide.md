# rsql-inmemory: руководство

Это руководство описывает публичный API модуля `rsql-inmemory-filter`: фильтрацию и сортировку объектов в памяти по строкам RSQL, которые принимаются так же, как в [rsql-jpa-specification](https://github.com/perplexhub/rsql-jpa-specification).

См. также: [README](../../README.md) · [Documentation in English](../en/guide.md)

## Содержание

1. [Подключение](#1-подключение)
2. [Фильтрация: `RSQLInMemoryFilter`](#2-фильтрация-rsqlinmemoryfilter)
3. [Операторы](#3-операторы)
4. [Вложенные поля и коллекции](#4-вложенные-поля-и-коллекции)
5. [Даты и время](#5-даты-и-время)
6. [Сортировка: `RSQLInMemorySort`](#6-сортировка-rsqlinmemorysort)
7. [Функции в сортировке](#7-функции-в-сортировке)
8. [Входные объекты и Jackson](#8-входные-объекты-и-jackson)
9. [Ошибки](#9-ошибки)
10. [Отличия от SQL](#10-отличия-от-sql)
11. [Потокобезопасность](#11-потокобезопасность)

## 1. Подключение

Модуль зависит от `rsql-common` из `rsql-jpa-specification`, которого нет в Maven Central под этим идентификатором. Установите его локально:

```bash
git clone https://github.com/perplexhub/rsql-jpa-specification.git
cd rsql-jpa-specification
mvn -pl rsql-common -am install -DskipTests
```

> **Важно:** сборка `rsql-common` требует **JDK 17**. Lombok 1.18.24 из upstream-проекта не работает на JDK 21 и 23.

Затем соберите `rsql-inmemory`:

```bash
cd rsql-inmemory
mvn clean install
```

Зависимость в проекте, который использует модуль:

```xml
<dependency>
    <groupId>ru.seko0716</groupId>
    <artifactId>rsql-inmemory-filter</artifactId>
    <version>1.0-SNAPSHOT</version>
</dependency>
```

Требования: Java 17+, Jackson 3 (`tools.jackson.core:jackson-databind:3.0.4`), `rsql-common`.

## 2. Фильтрация: `RSQLInMemoryFilter`

`RSQLInMemoryFilter` реализует `java.util.function.Predicate<Object>`. Он принимает любой объект и возвращает `true`, если объект подходит под запрос.

```java
RSQLInMemoryFilter filter = RSQLInMemoryFilter.of("company.id=in=(2,5);userRoles.role.code=='admin'");

boolean matches = filter.test(user);
List<User> result = users.stream().filter(filter).toList();
```

### Создание

| Вызов | Описание |
|---|---|
| `RSQLInMemoryFilter.of(rsql)` | Фильтр с настройками по умолчанию. `null` или пустая строка совпадают со всеми объектами. |
| `RSQLInMemoryFilter.builder()` | Построитель с дополнительными настройками (см. ниже). |

Методы `Builder`:

| Метод | По умолчанию | Описание |
|---|---|---|
| `rsql(String)` | — | Строка RSQL. |
| `strictEquality(boolean)` | `false` | Если `true`, `==` на строках — точное сравнение, без `*` и `^`. |
| `likeEscapeCharacter(Character)` | `null` | Символ экранирования для LIKE, например `'$'`. |
| `propertyPathMapper(Map<String,String>)` | пусто | Псевдонимы свойств: `"companyId" -> "company.id"`. |
| `objectMapper(JsonMapper)` | стандартный | Свой Jackson 3 mapper для преобразования объектов в дерево. |
| `build()` | — | Создаёт фильтр. Синтаксическая ошибка RSQL выбрасывается здесь. |

Пример с настройками:

```java
RSQLInMemoryFilter filter = RSQLInMemoryFilter.builder()
        .rsql("companyId=='*Inc*';code=like='$_'")
        .propertyPathMapper(Map.of("companyId", "company.id"))
        .likeEscapeCharacter('$')
        .build();
```

### Поддерживаемые входные объекты

Любой объект преобразуется в дерево Jackson 3: JavaBean, `record`, `Map`, объекты с вложенностью. Уже готовый `JsonNode` используется как есть.

```java
filter.test(new Person("Zoe", new Address("Moscow")));   // record
filter.test(Map.of("a", Map.of("b", "c")));              // Map
filter.test(objectMapper.readTree(json));                 // JsonNode
```

`test(null)` не совпадает ни с одним значением, кроме `=isnull=` и `=na=`.

## 3. Операторы

Операторы и их синтаксис совпадают с rsql-jpa-specification.

| Оператор | Синтаксис | Пример |
|---|---|---|
| равно | `==` | `id==2`, `name=='Zoe'` |
| не равно | `!=` | `id!='2'` |
| больше | `=gt=` или `>` | `id>'2'`, `id=gt='2'` |
| больше или равно | `=ge=` или `>=` | `id=ge='2'` |
| меньше | `=lt=` или `<` | `id=lt='2'` |
| меньше или равно | `=le=` или `<=` | `id=le='2'` |
| в списке | `=in=` | `id=in=(2,3)`, `id=in=('2','4')` |
| не в списке | `=out=` | `id=out=(2,3)` |
| между (включительно) | `=bt=` или `=between=` | `id=bt=('2','4')` |
| не между | `=nb=` или `=notbetween=` | `id=nb=(2,'5')` |
| null | `=na=`, `=null=`, `=isnull=` | `name=na=''` |
| не null | `=nn=`, `=notnull=`, `=isnotnull=` | `name=nn=''` |
| LIKE | `=like=` или `=ke=` | `name=like='ber'` |
| NOT LIKE | `=notlike=` или `=nk=` | `name=notlike='ber'` |
| равно без учёта регистра | `=icase=` или `=ic=` | `name=icase='may'` |
| LIKE без учёта регистра | `=ilike=` или `=ik=` | `name=ilike='BER'` |
| NOT LIKE без учёта регистра | `=inotlike=` или `=ni=` | `name=inotlike='BER'` |

Логические операторы: `;` и `and` — И, `,` и `or` — ИЛИ. Скобки для группировки поддерживаются стандартным парсером RSQL.

### Особенности строк

- **`==` и `!=` с `*`** — шаблон: `company.name=='*Inc*'` ищет подстроку, `'*Inc'` — окончание, `'Inc*'` — начало.
- **`^` в начале** — сравнение без учёта регистра: `company.name=='^fake company'`.
- **`*` и `^` вместе** — LIKE без учёта регистра: `company.name=='^*INC*'`.
- **`strictEquality(true)`** отключает `*` и `^` в `==`.
- **`=like=`** оборачивает аргумент в `%…%`, то есть ищет подстроку. `=like='Inc'` совпадает с любым вхождением.
- **Экранирование LIKE.** Задайте `likeEscapeCharacter('$')`, и тогда `code=like='$_'` ищет символ `_` буквально, а не любой символ.

### Пустые значения

```text
name==''     совпадает с пустой строкой
name=na=''   совпадает с null
```

Значение `null` не совпадает ни с одним сравнением, кроме `=na=`/`=nn=`. Поэтому `city.name!='Moon'` не возвращает объекты без города, как и SQL.

## 4. Вложенные поля и коллекции

Путь через точку проходит по вложенным объектам любой глубины: `userRoles.role.code`, `a.b.c.d.e`.

Коллекция **совпадает, если совпал любой её элемент**:

```text
userRoles.role.code=='admin'   у пользователя есть роль admin
tags=='tech'                   у компании есть тег tech
statuses==ACTIVE               хотя бы один статус ACTIVE
```

Отсутствующее поле, `null`-ссылка на объект и пустая коллекция дают значение `NULL`. Для `=na=` это совпадение, для остальных операторов — нет.

## 5. Даты и время

Тип сравнения определяется **по аргументу RSQL**. Значение из объекта приводится к тому же типу и сравнивается по смыслу, а не по тексту.

| Аргумент в RSQL | Тип | Пример |
|---|---|---|
| `2018-01-01` | `LocalDate` | `date=gt='2018-06-01'` |
| `10:15`, `10:15:30.5` | `LocalTime` | `time=='10:00'` равно `10:00:00` |
| `10:15+03:00`, `08:00Z` | `OffsetTime` | `time=='07:00Z'` равно `10:00+03:00` |
| `2018-01-01T10:00:00Z`, `2018-01-01T13:00:00+03:00` | `Instant` | `at=='2018-01-01T10:00:00Z'` |

Правила:

- `OffsetTime` сравнивается по моменту времени суток в UTC. `10:00+03:00` равно `07:00Z`, а `09:00Z` больше `10:00+03:00`.
- `Instant` сравнивается по моменту времени. Офсеты `+03:00`, `-05:30` и `Z` учитываются.
- Дробные секунды поддерживаются до наносекунд.
- Строка, которая не является корректной датой или временем, сравнивается как текст.
- Если значение в объекте не парсится как тип аргумента, `==` даёт `false`, а `=gt=`, `=bt=` и подобные выбрасывают `ConversionException`.
- Даты в объекте можно передавать как `LocalDate`, `LocalTime`, `OffsetTime`, `Instant` или `String`. Внутренний mapper отключает числовой формат дат (`WRITE_DATES_AS_TIMESTAMPS`), поэтому даты всегда превращаются в ISO-текст.

Пример:

```java
record Event(String name, LocalDate date, OffsetTime time, Instant at) {}

RSQLInMemoryFilter.of("date=bt=('2018-01-01','2018-10-31');at=gt='2018-06-01T00:00:00Z'").test(event);
```

Не поддерживается: `LocalDateTime` без офсета сравнивается как текст. Для него нужен отдельный тип.




## 6. Сортировка: `RSQLInMemorySort`

Синтаксис повторяет `RSQLJPASupport.toSort` из rsql-jpa-specification:

```java
List<User> sorted = RSQLInMemorySort.of("company.name,desc;id,asc,ic").sort(users);
```

Строка сортировки состоит из ключей, разделённых `;`. Каждый ключ — это `поле[,направление][,ic]`.

- **Направление:** `asc` (без учёта регистра) — по возрастанию, любое другое значение — по убыванию. По умолчанию возрастание.
- **`ic`** сравнивает строки без учёта регистра. Для не-строк не действует.
- **Пустые части** пропускаются: `;;,;,,;` не меняет порядок, так же как `null` или пустая строка вместо запроса.
- **Вложенные поля** и **`propertyPathMapper`** работают как в фильтре.
- **Даты и офсеты** сортируются по смыслу (см. раздел 5).

```java
RSQLInMemorySort.of("status,desc;company.id,desc").sort(users);
RSQLInMemorySort.of("name").sort(users);                 // по возрастанию
RSQLInMemorySort.of("code,desc,ic").sort(companies);     // без учёта регистра

RSQLInMemorySort.builder()
        .sortQuery("userStatus,desc;companyId,desc")
        .propertyPathMapper(Map.of("userStatus", "status", "companyId", "company.id"))
        .build()
        .sort(users);
```

`sort` возвращает новый `List`, исходная коллекция не меняется.

## 7. Функции в сортировке

Ключом сортировки может быть функция или статическое значение:

| Выражение | Смысл |
|---|---|
| `@upper[code]` | значение в верхнем регистре |
| `@lower[code]` | значение в нижнем регистре |
| `@concat[@upper[code]\|name]` | склейка аргументов, `null` пропускается |
| `@coalesce[name\|code]` | первое непустое значение |
| `#123`, `#true`, `#null`, `#text` | статическое значение |

Аргументы разделяются `|`, функции можно вкладывать.

Функции разрешаются **явно** через whitelist и blacklist. В их именах можно использовать регулярные выражения:

```java
RSQLInMemorySort.builder()
        .sortQuery("@upper[name],asc")
        .procedureWhiteList(List.of("upper"))      // без whitelist функция запрещена
        .procedureBlackList(List.of("lower"))
        .build();
```

Проверка выполняется при создании объекта `RSQLInMemorySort`, поэтому ошибка видна сразу:

- `FunctionNotWhiteListedException`: функции нет в whitelist, или whitelist не задан;
- `FunctionBlackListedException`: функция попала в blacklist;
- `RSQLException`: функция разрешена, но в памяти не поддерживается, или у неё неверное число аргументов.

Поддерживаемые функции: `upper`, `lower`, `concat`, `coalesce`. Произвольные функции базы данных и процедуры в памяти не выполняются.

## 8. Входные объекты и Jackson

Оба класса принимают любой объект и переводят его в дерево Jackson 3. Поддерживаются JavaBean, `record`, `Map`, `JsonNode` и вложенные структуры любой глубины. Имена полей берутся по правилам Jackson, аннотации `@JsonProperty` учитываются.

```java
record Person(@JsonProperty("full_name") String name, Address address) {}

RSQLInMemoryFilter.of("full_name=='Zoe';address.city=='Moscow'").test(person); // true
```

Свой mapper передаётся через `objectMapper(...)`. Его настройки дат перезаписываются: даты всегда ISO-текстом, иначе сравнение по смыслу не работает.

Если на вход передаётся готовый `JsonNode`, он используется без преобразования.

## 9. Ошибки

| Исключение | Когда |
|---|---|
| `cz.jirutka.rsql.parser.RSQLParserException` | синтаксически неверная строка RSQL (при `of`/`build`) |
| `ConversionException` (наследник `RSQLException`) | значение в объекте или аргумент нельзя привести к типу сравнения |
| `FunctionNotWhiteListedException`, `FunctionBlackListedException` | функция сортировки не разрешена (см. раздел 7) |
| `RSQLException` | функция сортировки не поддерживается в памяти, неверное число аргументов |

Ошибки значений фильтра (например, неконвертируемая дата в `=gt=`) выбрасываются при `test`, а не при создании фильтра. Поэтому проверяйте данные или обрабатывайте исключения при вызове.

## 10. Отличия от SQL

Фильтрация и сортировка в памяти повторяют семантику JPA-версии с явными различиями.

| Тема | SQL (rsql-jpa-specification) | В памяти (rsql-inmemory) |
|---|---|---|
| `null` в сортировке | зависит от СУБД | наименьшее значение: первым при возрастании, последним при убывании (как в H2) |
| Сортировка по коллекции | строки дублируются, по одной на элемент | один ключ на объект: минимум при `asc`, максимум при `desc` |
| `@concat` с `null` | зависит от функции | `null` пропускается, как функция `CONCAT` |
| `@coalesce` | SQL-функция | первый не-`null` аргумент |
| Сравнение строк | зависит от collation БД | `String.compareTo` (по кодам символов) |
| Регистр `ic` | `LOWER` в БД | `toLowerCase(Locale.ROOT)` |
| Вычисление функций | в БД | в памяти, ограниченный набор функций |
| `propertyWhitelist`/`propertyBlacklist` | поддерживаются | не перенесены |

## 11. Потокобезопасность

`RSQLInMemoryFilter` и `RSQLInMemorySort` неизменяемы и потокобезопасны после создания: один экземпляр можно использовать из нескольких потоков. Объекты `Builder` не потокобезопасны и должны использоваться в одном потоке.
