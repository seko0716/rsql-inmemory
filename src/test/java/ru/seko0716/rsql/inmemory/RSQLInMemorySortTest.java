package ru.seko0716.rsql.inmemory;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.seko0716.rsql.inmemory.TestModel.COMPANIES;
import static ru.seko0716.rsql.inmemory.TestModel.USERS;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import ru.seko0716.rsql.inmemory.TestModel.Company;
import ru.seko0716.rsql.inmemory.TestModel.User;

/**
 * Sort scenarios ported from rsql-jpa-specification (RSQLJPASupportTest#testSort*).
 */
class RSQLInMemorySortTest {

    private static List<Integer> userIds(String sort) {
        return RSQLInMemorySort.of(sort).sort(USERS).stream().map(User::id).toList();
    }

    private static List<Integer> companyIds(String sort) {
        return RSQLInMemorySort.of(sort).sort(COMPANIES).stream().map(Company::id).toList();
    }

    @Nested
    class Basics {

        @Test
        void sortByIdDescending() {
            assertThat(userIds("id,desc")).containsExactly(12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
        }

        @Test
        void defaultDirectionIsAscending() {
            assertThat(userIds("id")).containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12);
        }

        @Test
        void sortByMultipleFields() {
            assertThat(userIds("status,desc;company.id,desc")).containsExactly(3, 4, 5, 1, 2, 10, 11, 12, 9, 7, 8, 6);
        }

        @Test
        void sortAfterFilter() {
            List<User> filtered = USERS.stream().filter(RSQLInMemoryFilter.of("status==ACTIVE")).toList();

            assertThat(RSQLInMemorySort.of("company.name,desc").sort(filtered))
                    .extracting(User::id).containsExactly(6, 9, 7, 8);
        }

        @Test
        void defaultAscendingByName() {
            assertThat(RSQLInMemorySort.of("name").sort(USERS)).extracting(User::name)
                    .containsExactly("April", "August", "December", "February", "January", "July",
                            "June", "March", "May", "November", "October", "September");
        }

        @Test
        void customPropertyMapping() {
            var sort = RSQLInMemorySort.builder()
                    .sortQuery("userStatus,desc;companyId,desc")
                    .propertyPathMapper(Map.of("userStatus", "status", "companyId", "company.id"))
                    .build();

            assertThat(sort.sort(USERS)).extracting(User::id)
                    .containsExactly(3, 4, 5, 1, 2, 10, 11, 12, 9, 7, 8, 6);
        }

        @Test
        void sortByNestedCollectionPath() {
            assertThat(userIds("userRoles.role.code,asc;id,asc"))
                    .containsExactly(10, 11, 12, 1, 2, 3, 4, 5, 6, 7, 8, 9);
        }
    }

    @Nested
    class NullsAndMalformed {

        @Test
        void nullsAreLowestWhenAscending() {
            assertThat(userIds("city.name,asc")).containsExactly(4, 5, 6, 7, 8, 9, 10, 11, 12, 3, 2, 1);
        }

        @Test
        void nullsAreLastWhenDescending() {
            assertThat(userIds("city.name,desc")).containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   ", ";;,;,,;"})
        void blankOrMalformedSortKeepsOrder(String sort) {
            assertThat(userIds(sort)).containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12);
        }
    }

    @Nested
    class IgnoreCase {

        @Test
        void ignoreCaseForStrings() {
            assertThat(companyIds("code,desc,ic")).containsExactly(2, 4, 7, 1, 5, 6, 3);
        }

        @Test
        void caseSensitiveByDefault() {
            assertThat(companyIds("code,desc")).containsExactly(7, 1, 5, 6, 3, 2, 4);
        }

        @Test
        void ignoreCaseIsIgnoredForNonStrings() {
            assertThat(companyIds("id,desc,ic")).containsExactly(7, 6, 5, 4, 3, 2, 1);
        }
    }
}
