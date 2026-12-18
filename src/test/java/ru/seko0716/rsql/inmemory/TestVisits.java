package ru.seko0716.rsql.inmemory;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.util.List;

/**
 * Temporal fixture with offsets. Instants in local time, so sorting by text and sorting by meaning give different results.
 */
final class TestVisits {

    private TestVisits() {
    }

    public record Visit(String name, LocalDate date, OffsetTime time, OffsetDateTime at) {
    }

    // time 07:00Z, at 10:00Z
    static final Visit A = new Visit("A", LocalDate.of(2018, 3, 1),
            OffsetTime.parse("10:00+03:00"), OffsetDateTime.parse("2018-01-01T13:00:00+03:00"));
    // time 08:00Z, at 09:00Z
    static final Visit B = new Visit("B", LocalDate.of(2018, 1, 1),
            OffsetTime.parse("08:00Z"), OffsetDateTime.parse("2018-01-01T09:00:00Z"));
    // time 08:30Z, at 17:30Z
    static final Visit C = new Visit("C", LocalDate.of(2018, 2, 1),
            OffsetTime.parse("07:30:00-01:00"), OffsetDateTime.parse("2018-01-01T12:00:00-05:30"));

    static final List<Visit> VISITS = List.of(A, B, C);
}
