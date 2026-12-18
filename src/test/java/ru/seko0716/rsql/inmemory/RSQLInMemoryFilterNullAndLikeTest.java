package ru.seko0716.rsql.inmemory;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.seko0716.rsql.inmemory.TestModel.COMPANIES;
import static ru.seko0716.rsql.inmemory.TestModel.USERS;

import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ru.seko0716.rsql.inmemory.TestModel.Company;
import ru.seko0716.rsql.inmemory.TestModel.User;

/**
 * Null and LIKE scenarios ported from rsql-jpa-specification (RSQLJPASupportTest#testIsNull, testIsNotNull, testLike,
 * testNotLike, testLikeIgnoreCase, testNotLikeIgnoreCase, testLikeOnUuidField, testEscapeFor*).
 */
class RSQLInMemoryFilterNullAndLikeTest {

    private static List<User> users(String rsql) {
        return USERS.stream().filter(RSQLInMemoryFilter.of(rsql)).toList();
    }

    private static List<Company> companies(String rsql) {
        return COMPANIES.stream().filter(RSQLInMemoryFilter.of(rsql)).toList();
    }

    @Nested
    class Nulls {

        @ParameterizedTest
        @ValueSource(strings = {
                "name=isnull=''", "name=isnull=", "name=null=''", "name=null=", "name=na=''", "name=na="
        })
        void isNull(String rsql) {
            assertThat(companies(rsql)).singleElement()
                    .satisfies(company -> {
                        assertThat(company.code()).isEqualTo("null");
                        assertThat(company.name()).isNull();
                    });
        }

        @ParameterizedTest
        @ValueSource(strings = {
                "name=isnotnull=''", "name=isnotnull=", "name=notnull=''", "name=notnull=", "name=nn=''", "name=nn="
        })
        void isNotNull(String rsql) {
            assertThat(companies(rsql)).hasSize(6);
        }

        @Test
        void missingNestedObjectIsTreatedAsNull() {
            assertThat(users("city.parent=na=''")).hasSize(11);
            assertThat(users("city.parent.name=='Hong Kong SAR'")).extracting(User::name).containsExactly("March");
        }

        @Test
        void emptyCollectionIsNull() {
            assertThat(companies("tags=na=")).extracting(Company::code).containsExactly("empty", "null");
        }
    }

    @Nested
    class Like {

        @Test
        void likeContains() {
            assertThat(users("name=like='ber'")).hasSize(4);
            assertThat(users("company.name=like='Inc'")).hasSize(6);
        }

        @Test
        void notLikeContains() {
            assertThat(users("name=notlike='ber'")).hasSize(8);
            assertThat(users("company.name=notlike='Inc'")).hasSize(6);
        }

        @Test
        void ignoreCaseLike() {
            assertThat(users("name=ilike='BER'")).hasSize(4);
            assertThat(users("company.name=ilike='INC'")).hasSize(6);
        }

        @Test
        void ignoreCaseNotLike() {
            assertThat(users("name=inotlike='BER'")).hasSize(8);
            assertThat(users("company.name=inotlike='INC'")).hasSize(6);
        }

        @Test
        void textualOperatorsUseRsqlArgumentOnUuidField() {
            assertThat(users("externalId=like='1111-4111'")).hasSize(1);
            assertThat(users("externalId=notlike='1111-4111'")).hasSize(1);
            assertThat(users("externalId=ilike='AAAAAAAA'")).hasSize(1);
            assertThat(users("externalId=icase='AAAAAAAA'")).isEmpty();
            assertThat(users("externalId=inotlike='AAAAAAAA'")).hasSize(1);
        }

        @Test
        void likeEscapeCharacterTreatsUnderscoreAsLiteral() {
            var filter = RSQLInMemoryFilter.builder()
                    .rsql("code=like='$_'")
                    .likeEscapeCharacter('$')
                    .build();

            assertThat(COMPANIES.stream().filter(filter).toList()).isEmpty();
            assertThat(filter.test(new Company(1, "code_1", "", List.of(), List.of()))).isTrue();
            assertThat(filter.test(new Company(1, "codeX1", "", List.of(), List.of()))).isFalse();
        }

        @Test
        void likeEscapeCharacterTreatsPercentAsLiteral() {
            var filter = RSQLInMemoryFilter.builder()
                    .rsql("code=like='$%'")
                    .likeEscapeCharacter('$')
                    .build();

            assertThat(filter.test(new Company(1, "code%1", "", List.of(), List.of()))).isTrue();
            assertThat(filter.test(new Company(1, "code1", "", List.of(), List.of()))).isFalse();
        }
    }
}
