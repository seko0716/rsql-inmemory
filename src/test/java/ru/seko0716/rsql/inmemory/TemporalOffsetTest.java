package ru.seko0716.rsql.inmemory;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TemporalOffsetTest {

    @ParameterizedTest
    @CsvSource({
            "10:15+03:00,OFFSET_TIME",
            "10:15:30.5Z,OFFSET_TIME",
            "10:15-05:30,OFFSET_TIME",
            "10:15,LOCAL_TIME",
            "2018-01-01T04:30:00-05:30,INSTANT"
    })
    void detectsOffsets(String text, TemporalValues.Kind kind) {
        assertThat(TemporalValues.detect(text)).contains(kind);
    }

    @Test
    void offsetTimeComparesByInstantOfDay() {
        assertThat(TemporalValues.compare("10:00+03:00", "07:00Z")).isZero();
        assertThat(TemporalValues.compare("10:00+03:00", "09:00Z")).isNegative();
    }

    @Test
    void instantWithNegativeOffsetEqualsZulu() {
        assertThat(TemporalValues.compare("2018-01-01T04:30:00-05:30", "2018-01-01T10:00:00Z")).isZero();
    }

    @Test
    void compareValuesOfSameKindOnly() {
        assertThat(TemporalValues.compareValues("09:00Z", "10:00:00+00:00").getAsInt()).isNegative();
        assertThat(TemporalValues.compareValues("2018-01-01", "09:00Z")).isEmpty();
    }

    @Test
    void compareValuesOfInstantsWithDifferentOffsetsIsByInstant() {
        assertThat(TemporalValues.compareValues("2018-01-01T13:00:00+03:00", "2018-01-01T10:00:00Z").getAsInt()).isZero();
    }
}
