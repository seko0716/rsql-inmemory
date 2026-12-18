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
 * Comparison, range and set scenarios ported from rsql-jpa-specification
 * (RSQLJPASupportTest#testGreaterThan, testLessThan, testBetween, testIn, testNotIn, ...).
 */
class RSQLInMemoryFilterComparisonTest {

    private static List<User> users(String rsql) {
        return USERS.stream().filter(RSQLInMemoryFilter.of(rsql)).toList();
    }

    private static List<Company> companies(String rsql) {
        return COMPANIES.stream().filter(RSQLInMemoryFilter.of(rsql)).toList();
    }

    @Nested
    class Relational {

        @Test
        void greaterThan() {
            assertThat(users("id>'2'")).hasSize(10);
            assertThat(users("company.id=gt='2'")).hasSize(6);
        }

        @Test
        void greaterThanOrEqual() {
            assertThat(users("id>='2'")).hasSize(11);
            assertThat(users("company.id=ge='2'")).hasSize(10);
            assertThat(users("userRoles.id.roleId>='2'")).hasSize(3);
            assertThat(users("userRoles.role.id>='2'")).hasSize(3);
        }

        @Test
        void lessThan() {
            assertThat(users("id<'2'")).hasSize(1);
            assertThat(users("company.id=lt='2'")).hasSize(2);
        }

        @Test
        void lessThanOrEqual() {
            assertThat(users("id<='2'")).hasSize(2);
            assertThat(users("company.id=le='2'")).hasSize(6);
        }

        @Test
        void comparisonOnCompanyNameIsLexicographic() {
            assertThat(companies("name=lt='B'")).extracting(Company::code).containsExactly("empty");
        }
    }

    @Nested
    class Range {

        @Test
        void between() {
            assertThat(users("id=bt=('2', '4')")).hasSize(3);
            assertThat(users("company.id=bt=(2,'5')")).hasSize(10);
        }

        @Test
        void notBetween() {
            assertThat(users("id=nb=('2', '4')")).hasSize(9);
            assertThat(users("company.id=nb=(2,'5')")).hasSize(2);
        }

        @Test
        void betweenOnIsoDates() {
            assertThat(users("createDate=bt=('2018-01-01','2018-10-31')")).hasSize(10);
        }
    }

    @Nested
    class InAndOut {

        @Test
        void in() {
            assertThat(users("id=in=('2')")).hasSize(1);
            assertThat(users("company.id=in=('2')")).hasSize(4);
            assertThat(users("company.id=in='2'")).hasSize(4);
            assertThat(users("company.id=in=(2,3)")).hasSize(6);
            assertThat(users("company.id=in=('2','4')")).hasSize(5);
        }

        @Test
        void notIn() {
            assertThat(users("id=out=('2')")).hasSize(11);
            assertThat(users("company.id=out=('2')")).hasSize(8);
            assertThat(users("company.id=out='2'")).hasSize(8);
            assertThat(users("company.id=out=(2,3)")).hasSize(6);
            assertThat(users("company.id=out=('2','4')")).hasSize(7);
        }
    }
}
