package ru.seko0716.rsql.inmemory;

import java.util.regex.Pattern;

/**
 * SQL LIKE semantics for in-memory matching: {@code %} matches any sequence, {@code _} matches one character,
 * the optional escape character makes the following character literal. The whole value must match.
 */
final class LikePattern {

    private static final String REGEX_SPECIAL_CHARACTERS = "\\.[]{}()*+?^$|";

    private LikePattern() {
    }

    static boolean matches(String value, String pattern, Character escapeCharacter) {
        return Pattern.compile(toRegex(pattern, escapeCharacter), Pattern.DOTALL)
                .matcher(value)
                .matches();
    }

    private static String toRegex(String pattern, Character escapeCharacter) {
        StringBuilder regex = new StringBuilder();
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (escapeCharacter != null && c == escapeCharacter && i + 1 < pattern.length()) {
                appendLiteral(regex, pattern.charAt(++i));
            } else if (c == '%') {
                regex.append(".*");
            } else if (c == '_') {
                regex.append('.');
            } else {
                appendLiteral(regex, c);
            }
        }
        return regex.toString();
    }

    private static void appendLiteral(StringBuilder regex, char c) {
        if (REGEX_SPECIAL_CHARACTERS.indexOf(c) >= 0) {
            regex.append('\\');
        }
        regex.append(c);
    }
}
