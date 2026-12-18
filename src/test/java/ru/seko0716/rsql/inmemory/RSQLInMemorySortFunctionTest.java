package ru.seko0716.rsql.inmemory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static ru.seko0716.rsql.inmemory.TestModel.COMPANIES;

import java.util.List;

import io.github.perplexhub.rsql.FunctionBlackListedException;
import io.github.perplexhub.rsql.FunctionNotWhiteListedException;
import io.github.perplexhub.rsql.RSQLException;
import org.junit.jupiter.api.Test;
import ru.seko0716.rsql.inmemory.TestModel.Company;

/**
 * Function scenarios ported from rsql-jpa-specification (RSQLJPASupportTest#testSortWithFunction,
 * testSortNotInWhitelist, testSortInBlacklist, ...).
 */
class RSQLInMemorySortFunctionTest {

    private static List<Integer> companyIds(RSQLInMemorySort sort) {
        return sort.sort(COMPANIES).stream().map(Company::id).toList();
    }

    @Test
    void upperSortsByUpperCaseValue() {
        var sort = RSQLInMemorySort.builder()
                .sortQuery("@upper[code],asc")
                .procedureWhiteList(List.of("upper"))
                .build();

        assertThat(companyIds(sort)).containsExactly(3, 6, 5, 1, 7, 4, 2);
    }

    @Test
    void coalesceFallsBackToSecondArgumentForNull() {
        var sort = RSQLInMemorySort.builder()
                .sortQuery("@coalesce[name|code],asc")
                .procedureWhiteList(List.of("coalesce"))
                .build();

        // "" (6), Demo Central (3), Fake Company (5), Hello Inc (1), Test Lab (4), World Inc (2),
        // and company 7 whose name is NULL falls back to code "null", which sorts after "World Inc" (case-sensitive)
        assertThat(companyIds(sort)).containsExactly(6, 3, 5, 1, 4, 2, 7);
    }

    @Test
    void nestedFunctionsAndStaticArguments() {
        var sort = RSQLInMemorySort.builder()
                .sortQuery("@concat[@upper[code]|#123],asc")
                .procedureWhiteList(List.of("concat", "upper"))
                .build();

        assertThat(companyIds(sort)).containsExactly(3, 6, 5, 1, 7, 4, 2);
    }

    @Test
    void whitelistIsRegularExpression() {
        assertThatExceptionOfType(FunctionNotWhiteListedException.class).isThrownBy(() ->
                RSQLInMemorySort.builder().sortQuery("@upper[code],asc").procedureWhiteList(List.of("low.*")).build())
                .withMessage("Function 'upper' is not whitelisted");
    }

    @Test
    void functionWithoutWhitelistIsRejected() {
        assertThatExceptionOfType(FunctionNotWhiteListedException.class)
                .isThrownBy(() -> RSQLInMemorySort.of("@upper[code],asc"))
                .withMessage("Function 'upper' is not whitelisted");
    }

    @Test
    void nestedFunctionMustBeWhitelistedToo() {
        assertThatExceptionOfType(FunctionNotWhiteListedException.class).isThrownBy(() ->
                RSQLInMemorySort.builder().sortQuery("@upper[@lower[code]],asc").procedureWhiteList(List.of("upper")).build())
                .withMessage("Function 'lower' is not whitelisted");
    }

    @Test
    void blacklistedNestedFunctionIsRejected() {
        assertThatExceptionOfType(FunctionBlackListedException.class).isThrownBy(() ->
                RSQLInMemorySort.builder().sortQuery("@upper[@lower[name]],asc")
                        .procedureWhiteList(List.of(".*er")).procedureBlackList(List.of("lower")).build())
                .withMessage("Function 'lower' is blacklisted");
    }

    @Test
    void whitelistedButUnsupportedFunctionIsRejected() {
        assertThatExceptionOfType(RSQLException.class).isThrownBy(() ->
                RSQLInMemorySort.builder().sortQuery("@foo[code],asc").procedureWhiteList(List.of("foo")).build())
                .withMessage("Function 'foo' is not supported in memory");
    }
}
