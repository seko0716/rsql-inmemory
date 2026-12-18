package ru.seko0716.rsql.inmemory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static ru.seko0716.rsql.inmemory.TestModel.COMPANIES;
import static ru.seko0716.rsql.inmemory.TestModel.USERS;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.perplexhub.rsql.ConversionException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import ru.seko0716.rsql.inmemory.TestModel.Company;
import ru.seko0716.rsql.inmemory.TestModel.User;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Logical operators (testAnd, testOr, testElementCollection1WithJoinHints) and inputs of arbitrary shape.
 */
class RSQLInMemoryFilterLogicalAndInputTest {

    @Nested
    class Logical {

        @Test
        void andWithSemicolonAndKeyword() {
            assertThat(USERS.stream().filter(RSQLInMemoryFilter.of("company.id=in=(2,5);userRoles.role.code=='admin'")).toList())
                    .hasSize(3);
            assertThat(USERS.stream().filter(RSQLInMemoryFilter.of("company.id=in=(2,5) and userRoles.role.code=='admin'")).toList())
                    .hasSize(3);
        }

        @Test
        void orWithCommaAndKeyword() {
            assertThat(USERS.stream().filter(RSQLInMemoryFilter.of("company.id=in=(2,5),userRoles.role.code=='admin'")).toList())
                    .hasSize(7);
            assertThat(USERS.stream().filter(RSQLInMemoryFilter.of("company.id=in=(2,5) or userRoles.role.code=='admin'")).toList())
                    .hasSize(7);
        }

        @Test
        void orOnElementCollectionMatchesAnyElement() {
            assertThat(COMPANIES.stream().filter(RSQLInMemoryFilter.of("tags!=tech,tags=na=")).toList()).hasSize(4);
        }
    }

    @Nested
    class AnyInputObject {

        @Test
        void matchesEverythingForNullOrBlankRsql() {
            assertThat(USERS.stream().filter(RSQLInMemoryFilter.of(null)).toList()).hasSize(12);
            assertThat(COMPANIES.stream().filter(RSQLInMemoryFilter.of("   ")).toList()).hasSize(7);
        }

        @Test
        void deeplyNestedMap() {
            Map<String, Object> input = Map.of("a", Map.of("b", Map.of("c", Map.of("d", Map.of("e", "deep")))));

            assertThat(RSQLInMemoryFilter.of("a.b.c.d.e=='deep'").test(input)).isTrue();
            assertThat(RSQLInMemoryFilter.of("a.b.c.d.e=='shallow'").test(input)).isFalse();
        }

        @Test
        void usesJacksonPropertyNames() {
            record Address(String city) {
            }
            record Person(@JsonProperty("full_name") String name, Address address) {
            }
            var person = new Person("Zoe", new Address("Moscow"));

            assertThat(RSQLInMemoryFilter.of("full_name=='Zoe';address.city=='Moscow'").test(person)).isTrue();
            assertThat(RSQLInMemoryFilter.of("name=='Zoe'").test(person)).isFalse();
        }

        @Test
        void jsonNodeInputIsUsedAsIs() {
            JsonNode node = JsonMapper.builder().build().readTree("{\"name\":\"Zoe\",\"tags\":[\"a\",\"b\"]}");

            assertThat(RSQLInMemoryFilter.of("name=='Zoe';tags=='b'").test(node)).isTrue();
            assertThat(RSQLInMemoryFilter.of("tags=='c'").test(node)).isFalse();
        }

        @Test
        void nullInputDoesNotMatchValueConditions() {
            assertThat(RSQLInMemoryFilter.of("name=='Zoe'").test(null)).isFalse();
            assertThat(RSQLInMemoryFilter.of("name=isnull=''").test(null)).isTrue();
        }
    }

    @Nested
    class Errors {

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        void blankRsqlMatchesEverything(String rsql) {
            assertThat(USERS.stream().filter(RSQLInMemoryFilter.of(rsql)).toList()).hasSize(12);
        }

        @Test
        void invalidRsqlFailsOnBuild() {
            assertThatThrownBy(() -> RSQLInMemoryFilter.of("id=q=1"))
                    .isInstanceOf(RuntimeException.class);
        }

        @Test
        void notConvertibleArgumentThrows() {
            var filter = RSQLInMemoryFilter.of("id=='abc'");

            assertThatThrownBy(() -> USERS.stream().filter(filter).toList())
                    .isInstanceOf(ConversionException.class);
        }

    }
}
