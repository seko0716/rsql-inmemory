package ru.seko0716.rsql.inmemory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.perplexhub.rsql.ConversionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TemporalValuesTest {

    @ParameterizedTest
    @CsvSource({
            "2018-01-01,LOCAL_DATE",
            "10:15,LOCAL_TIME",
            "10:15:30.5,LOCAL_TIME",
            "2018-01-01T10:00:00Z,INSTANT",
            "2018-01-01T13:00:00+03:00,INSTANT"
    })
    void detectsKindOfLiteral(String text, TemporalValues.Kind kind) {
        assertThat(TemporalValues.detect(text)).contains(kind);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "2", "2018-1-1", "2018-01-01T10:00:00", "12:61", ""})
    void nonTemporalLiteralsAreNotDetected(String text) {
        assertThat(TemporalValues.detect(text)).isEmpty();
        assertThat(TemporalValues.isTemporal(text)).isFalse();
    }

    @Test
    void comparesByTypeNotByText() {
        assertThat(TemporalValues.compare("10:00:00", "10:00")).isZero();
        assertThat(TemporalValues.compare("2018-01-01T13:00:00+03:00", "2018-01-01T10:00:00Z")).isZero();
        assertThat(TemporalValues.compare("09:30:00", "10:00")).isNegative();
        assertThat(TemporalValues.compare("2018-01-01T10:00:00.5Z", "2018-01-01T10:00:00Z")).isPositive();
    }

    @Test
    void valueThatCannotBeParsedAsArgumentTypeThrows() {
        assertThatThrownBy(() -> TemporalValues.compare("2018-01-01", "2018-01-01T10:00:00Z"))
                .isInstanceOf(ConversionException.class)
                .hasMessage("Failed to convert 2018-01-01 to java.time.Instant type");
    }
}
