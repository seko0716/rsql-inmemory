package ru.seko0716.rsql.inmemory;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.seko0716.rsql.inmemory.TestVisits.VISITS;

import java.util.List;

import org.junit.jupiter.api.Test;
import ru.seko0716.rsql.inmemory.TestVisits.Visit;

/**
 * Offsets in filters: {@link java.time.OffsetTime} ("10:00+03:00", "08:00Z") and {@link java.time.OffsetDateTime}.
 */
class RSQLInMemoryFilterOffsetTest {

    private static List<String> names(String rsql) {
        return VISITS.stream().filter(RSQLInMemoryFilter.of(rsql)).map(Visit::name).toList();
    }

    @Test
    void offsetTimeEqualsSameInstantOfDayInAnotherOffset() {
        assertThat(names("time=='07:00Z'")).containsExactly("A");
    }

    @Test
    void offsetTimeGreaterThan() {
        assertThat(names("time=gt='08:00Z'")).containsExactly("C");
    }

    @Test
    void offsetTimeBetweenWithMixedOffsets() {
        assertThat(names("time=bt=('07:00+01:00','08:00Z')")).containsExactly("A", "B");
    }

    @Test
    void offsetDateTimeEqualsSameInstant() {
        assertThat(names("at=='2018-01-01T10:00:00Z'")).containsExactly("A");
    }

    @Test
    void offsetDateTimeBetweenInstants() {
        assertThat(names("at=bt=('2018-01-01T09:00:00Z','2018-01-01T12:00:00Z')")).containsExactly("A", "B");
    }
}
