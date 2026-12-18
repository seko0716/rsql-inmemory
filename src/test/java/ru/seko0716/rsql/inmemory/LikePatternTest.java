package ru.seko0716.rsql.inmemory;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LikePatternTest {

    @Test
    void percentMatchesAnySequence() {
        assertThat(LikePattern.matches("code_1", "%_1", null)).isTrue();
        assertThat(LikePattern.matches("", "%", null)).isTrue();
    }

    @Test
    void underscoreMatchesSingleCharacter() {
        assertThat(LikePattern.matches("abc", "a_c", null)).isTrue();
        assertThat(LikePattern.matches("abbc", "a_c", null)).isFalse();
    }

    @Test
    void regexSpecialCharactersAreLiterals() {
        assertThat(LikePattern.matches("a+b", "a+b", null)).isTrue();
        assertThat(LikePattern.matches("aab", "a+b", null)).isFalse();
    }

    @Test
    void escapeCharacterMakesWildcardLiteral() {
        assertThat(LikePattern.matches("code_1", "code$_1", '$')).isTrue();
        assertThat(LikePattern.matches("codeX1", "code$_1", '$')).isFalse();
        assertThat(LikePattern.matches("code%1", "code$%1", '$')).isTrue();
    }

    @Test
    void matchIsWholeString() {
        assertThat(LikePattern.matches("xabcx", "abc", null)).isFalse();
    }

    @Test
    void wildcardMatchesNewLines() {
        assertThat(LikePattern.matches("a\nb", "a%b", null)).isTrue();
    }
}
