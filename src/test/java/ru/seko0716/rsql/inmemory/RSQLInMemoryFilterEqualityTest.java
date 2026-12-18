package ru.seko0716.rsql.inmemory;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.seko0716.rsql.inmemory.TestModel.COMPANIES;
import static ru.seko0716.rsql.inmemory.TestModel.USERS;

import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import ru.seko0716.rsql.inmemory.TestModel.Company;
import ru.seko0716.rsql.inmemory.TestModel.User;

/**
 * Equality scenarios ported from rsql-jpa-specification (RSQLJPASupportTest#testEqual, testNotEqual, testEqualsIgnoreCase, ...).
 */
class RSQLInMemoryFilterEqualityTest {

    private static List<User> users(String rsql) {
        return USERS.stream().filter(RSQLInMemoryFilter.of(rsql)).toList();
    }

    private static List<Company> companies(String rsql) {
        return COMPANIES.stream().filter(RSQLInMemoryFilter.of(rsql)).toList();
    }

    @Nested
    class Equal {

        @Test
        void equalOnNumericField() {
            assertThat(users("id==2")).extracting(User::name).containsExactly("February");
        }

        @Test
        void equalOnQuotedNumericField() {
            assertThat(companies("id=='2'")).extracting(Company::name).containsExactly("World Inc");
        }

        @Test
        void equalOnNestedField() {
            assertThat(users("company.id=='2'")).extracting(User::name)
                    .containsExactly("March", "April", "May", "June");
        }

        @Test
        void equalOnEmptyString() {
            assertThat(companies("name==''")).extracting(Company::code).containsExactly("empty");
        }

        @Test
        void equalOnDeepCollectionPath() {
            assertThat(users("userRoles.id.roleId=='2'")).hasSize(3);
            assertThat(users("userRoles.role.code=='admin'")).hasSize(3);
        }

        @Test
        void equalOnElementCollection() {
            assertThat(companies("tags=='tech'")).hasSize(4);
        }

        @Test
        void equalOnEnumElementCollection() {
            assertThat(companies("statuses==ACTIVE")).hasSize(2);
        }
    }

    @Nested
    class NotEqual {

        @Test
        void notEqual() {
            assertThat(users("id!='2'")).hasSize(11);
            assertThat(users("company.id!='2'")).hasSize(8);
        }

        @Test
        void notEqualExcludesNullValuesLikeSql() {
            assertThat(users("city.name!='Moon'")).extracting(User::name).containsExactly("February", "March");
        }
    }

    @Nested
    class Wildcards {

        @Test
        void starMatchesContains() {
            assertThat(users("company.name=='*Inc*'")).hasSize(6);
        }

        @Test
        void starAtStartMatchesSuffix() {
            assertThat(users("company.name=='*Inc'")).hasSize(6);
        }

        @Test
        void starAtEndMatchesPrefixOnly() {
            assertThat(users("company.name=='Inc*'")).isEmpty();
        }

        @Test
        void caretMakesEqualityIgnoreCase() {
            assertThat(users("company.name=='^fake company'")).hasSize(3);
        }

        @Test
        void caretAndStarMakeLikeIgnoreCase() {
            assertThat(users("company.name=='^*INC*'")).hasSize(6);
            assertThat(users("company.name=='^*INC'")).hasSize(6);
            assertThat(users("company.name=='^INC*'")).isEmpty();
        }

        @Test
        void strictEqualityDisablesWildcards() {
            var strict = RSQLInMemoryFilter.builder()
                    .rsql("company.name=='*Inc'")
                    .strictEquality(true)
                    .build();

            assertThat(USERS.stream().filter(strict).toList()).isEmpty();
            assertThat(users("company.name=='*Inc'")).hasSize(6);
        }
    }

    @Nested
    class IgnoreCase {

        @Test
        void icaseEquality() {
            assertThat(users("name=icase='may'")).extracting(User::name).containsExactly("May");
            assertThat(users("company.name=icase='fake company'")).hasSize(3);
        }
    }
}
