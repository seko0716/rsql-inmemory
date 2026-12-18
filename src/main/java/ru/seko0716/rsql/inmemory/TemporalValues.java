package ru.seko0716.rsql.inmemory;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Pattern;

import io.github.perplexhub.rsql.ConversionException;

/**
 * Temporal support for RSQL arguments and values.
 * <p>
 * The type of a comparison is taken from the RSQL argument:
 * <ul>
 *     <li>{@code 2018-01-01} - {@link LocalDate}</li>
 *     <li>{@code 10:15} or {@code 10:15:30.5} - {@link LocalTime}</li>
 *     <li>{@code 10:15+03:00}, {@code 08:00Z} - {@link OffsetTime}, compared by the instant of the day in UTC</li>
 *     <li>{@code 2018-01-01T10:00:00Z} or with an offset such as {@code -05:30} - {@link Instant}</li>
 * </ul>
 * A value taken from the object is parsed with the same type and compared by its meaning, so
 * {@code 10:00} equals {@code 10:00:00} and {@code 13:00+03:00} equals {@code 10:00Z}.
 * A literal is temporal only if it is a valid date/time; otherwise it is compared as text.
 */
final class TemporalValues {

    private static final Pattern DATE_SHAPE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern LOCAL_TIME_SHAPE = Pattern.compile("\\d{2}:\\d{2}(:\\d{2}(\\.\\d{1,9})?)?");
    private static final Pattern OFFSET_TIME_SHAPE = Pattern.compile(
            "\\d{2}:\\d{2}(:\\d{2}(\\.\\d{1,9})?)?(Z|[+-]\\d{2}:\\d{2})");
    private static final Pattern INSTANT_SHAPE = Pattern.compile(
            "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}(:\\d{2}(\\.\\d{1,9})?)?(Z|[+-]\\d{2}:\\d{2})");

    enum Kind {
        LOCAL_DATE(LocalDate.class),
        LOCAL_TIME(LocalTime.class),
        OFFSET_TIME(OffsetTime.class),
        INSTANT(Instant.class);

        private final Class<?> type;

        Kind(Class<?> type) {
            this.type = type;
        }
    }

    private TemporalValues() {
    }

    /**
     * @return the temporal type of the literal, or empty if it is not a valid date, time or instant
     */
    static Optional<Kind> detect(String text) {
        if (text == null) {
            return Optional.empty();
        }
        Kind shape = shapeOf(text);
        if (shape == null) {
            return Optional.empty();
        }
        try {
            key(text, shape);
            return Optional.of(shape);
        } catch (ConversionException e) {
            return Optional.empty();
        }
    }

    static boolean isTemporal(String text) {
        return detect(text).isPresent();
    }

    /**
     * Compares {@code value} with {@code argument} using the type of {@code argument}.
     *
     * @throws ConversionException if the value cannot be parsed as the argument's type
     */
    static int compare(String value, String argument) {
        Kind kind = requireKind(argument);
        return compareKeys(key(value, kind), key(argument, kind));
    }

    /**
     * Like {@link #compare(String, String)}, but empty if the value is not of the argument's type.
     */
    static OptionalInt tryCompare(String value, String argument) {
        try {
            return OptionalInt.of(compare(value, argument));
        } catch (ConversionException e) {
            return OptionalInt.empty();
        }
    }

    /**
     * Compares two values if both are temporal of the same type (the type of {@code left} decides).
     *
     * @return empty if the values are not comparable as temporal values
     */
    static OptionalInt compareValues(String left, String right) {
        Optional<Kind> kind = detect(left);
        if (kind.isEmpty()) {
            return OptionalInt.empty();
        }
        try {
            return OptionalInt.of(compareKeys(key(left, kind.get()), key(right, kind.get())));
        } catch (ConversionException e) {
            return OptionalInt.empty();
        }
    }

    private static Kind requireKind(String argument) {
        return detect(argument).orElseThrow(() ->
                new IllegalArgumentException("Not a temporal literal: " + argument));
    }

    private static Kind shapeOf(String text) {
        if (INSTANT_SHAPE.matcher(text).matches()) {
            return Kind.INSTANT;
        }
        if (DATE_SHAPE.matcher(text).matches()) {
            return Kind.LOCAL_DATE;
        }
        if (OFFSET_TIME_SHAPE.matcher(text).matches()) {
            return Kind.OFFSET_TIME;
        }
        if (LOCAL_TIME_SHAPE.matcher(text).matches()) {
            return Kind.LOCAL_TIME;
        }
        return null;
    }

    /**
     * Normalized key: values with equal meaning have equal keys.
     */
    private static Comparable<?> key(String text, Kind kind) {
        try {
            return switch (kind) {
                case LOCAL_DATE -> LocalDate.parse(text);
                case LOCAL_TIME -> LocalTime.parse(text);
                case OFFSET_TIME -> OffsetTime.parse(text).withOffsetSameInstant(ZoneOffset.UTC).toLocalTime();
                case INSTANT -> OffsetDateTime.parse(text).toInstant();
            };
        } catch (DateTimeParseException e) {
            throw new ConversionException(
                    String.format("Failed to convert %s to %s type", text, kind.type.getName()), e);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static int compareKeys(Comparable left, Comparable right) {
        return left.compareTo(right);
    }
}
