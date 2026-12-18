package ru.seko0716.rsql.inmemory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static ru.seko0716.rsql.inmemory.TestModel.USERS;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import io.github.perplexhub.rsql.ConversionException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import ru.seko0716.rsql.inmemory.TestModel.User;
import tools.jackson.databind.cfg.DateTimeFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Temporal scenarios: {@link LocalDate}, {@link LocalTime} and {@link Instant} are compared by their type,
 * not as text. The type is taken from the RSQL argument.
 */
class RSQLInMemoryFilterTemporalTest {

    record Event(String name, LocalDate date, LocalTime time, Instant at) {
    }

    static final Event MORNING = new Event("morning", LocalDate.of(2018, 1, 1), LocalTime.of(10, 0),
            Instant.parse("2018-01-01T10:00:00Z"));
    static final Event EVENING = new Event("evening", LocalDate.of(2018, 12, 31), LocalTime.of(21, 30, 15, 500_000_000),
            Instant.parse("2018-12-31T21:30:15.5Z"));
    static final List<Event> EVENTS = List.of(MORNING, EVENING);

    private static List<Event> events(String rsql) {
        return EVENTS.stream().filter(RSQLInMemoryFilter.of(rsql)).toList();
    }

    private static List<User> users(String rsql) {
        return USERS.stream().filter(RSQLInMemoryFilter.of(rsql)).toList();
    }

    @Nested
    class LocalDateValues {

        @Test
        void equalOnIsoDate() {
            assertThat(events("date=='2018-01-01'")).containsExactly(MORNING);
        }

        @Test
        void greaterThanIsChronological() {
            assertThat(events("date=gt='2018-06-01'")).containsExactly(EVENING);
            assertThat(users("createDate=ge='2018-10-01'")).hasSize(3);
        }

        @Test
        void betweenIsInclusive() {
            assertThat(events("date=bt=('2017-12-31','2018-01-01')")).containsExactly(MORNING);
        }

        @Test
        void inAndNotIn() {
            assertThat(events("date=in=('2018-01-01','2018-12-31')")).hasSize(2);
            assertThat(events("date=out=('2018-01-01')")).containsExactly(EVENING);
        }
    }

    @Nested
    class LocalTimeValues {

        @Test
        void equalIgnoresMissingSeconds() {
            assertThat(events("time=='10:00'")).containsExactly(MORNING);
        }

        @Test
        void greaterThanWithFractionOfSecond() {
            assertThat(events("time=gt='21:30:15'")).containsExactly(EVENING);
        }

        @Test
        void betweenOnTimes() {
            assertThat(events("time=bt=('09:00','12:00')")).containsExactly(MORNING);
        }
    }

    @Nested
    class InstantValues {

        @Test
        void equalIgnoresOffsetNotation() {
            assertThat(events("at=='2018-01-01T13:00:00+03:00'")).containsExactly(MORNING);
        }

        @Test
        void greaterThanWithZulu() {
            assertThat(events("at=gt='2018-06-01T00:00:00Z'")).containsExactly(EVENING);
        }

        @Test
        void betweenInstants() {
            assertThat(events("at=bt=('2018-01-01T00:00:00Z','2018-06-01T00:00:00Z')")).containsExactly(MORNING);
        }

        @Test
        void instantArgumentAgainstLocalDateValueThrows() {
            var filter = RSQLInMemoryFilter.of("date=gt='2018-01-01T10:00:00Z'");

            assertThatThrownBy(() -> EVENTS.stream().filter(filter).toList())
                    .isInstanceOf(ConversionException.class);
        }
    }

    @Nested
    class Inputs {

        @Test
        void temporalValuesInsideNestedMap() {
            Map<String, Object> input = Map.of("when", Map.of("at", Instant.parse("2018-01-01T10:00:00Z")));

            assertThat(RSQLInMemoryFilter.of("when.at=='2018-01-01T10:00:00Z'").test(input)).isTrue();
        }

        @Test
        void userMapperWithNumericDatesStillComparesIsoText() {
            var mapper = JsonMapper.builder().enable(DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS).build();
            var filter = RSQLInMemoryFilter.builder().rsql("date=='2018-01-01'").objectMapper(mapper).build();

            assertThat(filter.test(MORNING)).isTrue();
            assertThat(filter.test(EVENING)).isFalse();
        }
    }
}
