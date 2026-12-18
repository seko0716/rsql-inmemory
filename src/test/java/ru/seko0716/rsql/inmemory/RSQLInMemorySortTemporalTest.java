package ru.seko0716.rsql.inmemory;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.seko0716.rsql.inmemory.TestVisits.VISITS;

import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import ru.seko0716.rsql.inmemory.TestVisits.Visit;

/**
 * Sorting of {@link java.time.LocalDate}, {@link java.time.OffsetTime} and {@link java.time.OffsetDateTime} by meaning.
 */
class RSQLInMemorySortTemporalTest {

    private static List<String> names(String sort) {
        return RSQLInMemorySort.of(sort).sort(VISITS).stream().map(Visit::name).toList();
    }

    @Nested
    class Dates {

        @Test
        void localDateAscending() {
            assertThat(names("date,asc")).containsExactly("B", "C", "A");
        }
    }

    @Nested
    class Offsets {

        @Test
        void offsetTimesAreComparedByInstantOfDay() {
            // 07:00Z, 08:00Z, 08:30Z (text order would be C, B, A: "07:30:00-01:00", "08:00Z", "10:00+03:00")
            assertThat(names("time,asc")).containsExactly("A", "B", "C");
        }

        @Test
        void offsetDateTimesAreComparedByInstant() {
            // text order would be B, C, A: "...12:00:00-05:30" sorts before "...13:00:00+03:00"
            assertThat(names("at,asc")).containsExactly("B", "A", "C");
        }

        @Test
        void offsetDateTimesDescending() {
            assertThat(names("at,desc")).containsExactly("C", "A", "B");
        }
    }
}
