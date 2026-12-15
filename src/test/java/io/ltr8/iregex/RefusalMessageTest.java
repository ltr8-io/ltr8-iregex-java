/*
 * Copyright (c) 2026, Litterat Pty Ltd. All Rights Reserved.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.ltr8.iregex;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.ltr8.unicode.units.CodePoints;
import io.ltr8.unicode.units.Quote;

import java.util.Random;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * {@link IRegexSyntaxException#getMessage()} and {@link IRegexSyntaxException#description()} can be logged whatever
 * the pattern: they quote it by ltr8-unicode-units' quotation, a backslash written as itself but before a {@code u},
 * so that nothing quoted can break a line, reorder one or hide in it, and the message holds no more of it than the 40
 * code points about the position, while {@link IRegexSyntaxException#pattern()} is the pattern whole.
 */
class RefusalMessageTest {

    static Stream<Arguments> messages() {
        return Stream.of(
                arguments("ok\n[INFO] forged log line\n\\d",
                        "'\\d' is not a valid I-Regexp escape (at position 26 in"
                                + " \"ok\\u000A[INFO] forged log line\\u000A\\d\")"),
                // RFC 9485's character ranges exclude the surrogates, so a lone one is no character of a pattern.
                arguments("\uD800",
                        "unexpected '\\uD800' where an atom was expected (at position 0 in \"\\uD800\")"),
                arguments("a\uDC00",
                        "unexpected '\\uDC00' where an atom was expected (at position 1 in \"a\\uDC00\")"),
                arguments("[\uD800]",
                        "'\\uD800' is not valid inside a character class (at position 1 in \"[\\uD800]\")"),
                arguments("\\\u2028",
                        "'\\\\u2028' is not a valid I-Regexp escape (at position 0 in \"\\\\u2028\")"),
                arguments("[\\t-\u0001]",
                        "character range '\\u0009-\\u0001' is out of order (at position 1 in"
                                + " \"[\\t-\\u0001]\")"),
                arguments("\\p{L\r}",
                        "'\\p{L\\u000D}' is not a valid I-Regexp Unicode category (at position 0 in"
                                + " \"\\p{L\\u000D}\")"),
                arguments("\\p{" + "X".repeat(1000) + "}",
                        "'\\p{" + "X".repeat(16) + "...}' is not a valid I-Regexp Unicode category (at position 0 in"
                                + " \"\\p{" + "X".repeat(37) + "...\")"),
                // A right-to-left override would display what follows it backwards, the rest of the message included.
                arguments("\u202E\\d",
                        "'\\d' is not a valid I-Regexp escape (at position 1 in \"\\u202E\\d\")"),
                // The quotation reads back as one: a quote is escaped, and a backslash where a u follows it.
                arguments("\"\\\"",
                        "'\\\\u0022' is not a valid I-Regexp escape (at position 1 in \"\\u0022\\\\u0022\")"),
                arguments("\\\\[a-\\\\]",
                        "character range 'a-\\' is out of order (at position 3 in"
                                + " \"\\\\[a-\\\\]\")"),
                // RFC 9485 escapes no u, so each backslash before a u in a message is the quotation's, a description's too.
                arguments("\\u0041",
                        "'\\u005Cu' is not a valid I-Regexp escape (at position 0 in \"\\u005Cu0041\")"),
                arguments("\\\\u\\d",
                        "'\\d' is not a valid I-Regexp escape (at position 3 in \"\\\\u005Cu\\d\")"),
                arguments("\\p{a\\ub}",
                        "'\\p{a\\u005Cub}' is not a valid I-Regexp Unicode category (at position 0 in"
                                + " \"\\p{a\\u005Cub}\")"),
                // A u the quotation cuts off is not in the message, so the backslash before it is written as itself.
                arguments("\\d" + "a".repeat(37) + "\\u",
                        "'\\d' is not a valid I-Regexp escape (at position 0 in \"\\d" + "a".repeat(37) + "\\...\")"),
                // Printable characters outside ASCII are shown as they are.
                arguments("\u00E9\u00A0\uD83D\uDE00\\d",
                        "'\\d' is not a valid I-Regexp escape (at position 3 in \"\u00E9\u00A0\uD83D\uDE00\\d\")"));
    }

    @ParameterizedTest
    @MethodSource("messages")
    void quotesThePatternShownSafely(String pattern, String message) {
        IRegexSyntaxException e = assertThrows(IRegexSyntaxException.class, () -> IRegex.parse(pattern));
        assertEquals(message, e.getMessage());
        assertSame(pattern, e.pattern());
    }

    /** Each code point that can end or forge a line of a log, in a pattern and in a description. */
    @ParameterizedTest
    @ValueSource(ints = {0x00, 0x09, 0x0A, 0x0B, 0x0C, 0x0D, 0x1B, 0x1F, 0x7F, 0x80, 0x85, 0x9F, 0x2028, 0x2029})
    void showsEachCharacterThatCanBreakALineAsItsEscape(int codePoint) {
        assertShownEscaped(codePoint, String.format("\\u%04X", codePoint));
    }

    /** Each code point with Unicode's Bidi_Control property, which changes the order the text about it is shown in. */
    @ParameterizedTest
    @ValueSource(ints = {0x061C, 0x200E, 0x200F, 0x202A, 0x202B, 0x202C, 0x202D, 0x202E, 0x2066, 0x2067, 0x2068, 0x2069})
    void showsEachBidirectionalControlAsItsEscape(int codePoint) {
        assertShownEscaped(codePoint, String.format("\\u%04X", codePoint));
    }

    /**
     * Invisible characters, which a reader cannot see in the message: format characters, the Hangul fillers and the
     * other default ignorables, beyond the Basic Multilingual Plane among them.
     */
    @ParameterizedTest
    @ValueSource(ints = {0x00AD, 0x115F, 0x200B, 0x200D, 0x2060, 0x2065, 0x206A, 0x3164, 0xFEFF, 0xFFA0, 0x1D173})
    void showsEachInvisibleCharacterAsItsEscape(int codePoint) {
        assertShownEscaped(codePoint, String.format("\\u%04X", codePoint).replace("\\u1D173", "\\u{1D173}"));
    }

    @Test
    void showsACharacterBeyondTheBasicMultilingualPlaneByItsLongEscape() {
        assertShownEscaped(0xE0001, "\\u{E0001}");
    }

    private static void assertShownEscaped(int codePoint, String shown) {
        String c = Character.toString(codePoint);
        IRegexSyntaxException e = assertThrows(IRegexSyntaxException.class, () -> IRegex.parse(c + "\\" + c));
        assertEquals("'\\" + shown + "' is not a valid I-Regexp escape", e.description());
        assertEquals(e.description() + " (at position 1 in \"" + shown + "\\" + shown + "\")", e.getMessage());
        assertFalse(e.getMessage().contains(c));
    }

    /**
     * Over patterns of backslashes, {@code u}, hexadecimal digits, braces and characters the quotation escapes, every
     * backslash of the pattern is in the message as itself but before a {@code u}, every backslash of the message that a
     * {@code u} follows begins an escape, the quotation reads back as the pattern, and no character is shown that the
     * quotation escapes.
     */
    @Test
    void aBackslashIsWrittenAsItselfButBeforeAU() {
        String[] pieces = {"\\", "u", "U", "0", "5", "C", "{", "}", "a", "\"", "\n", "\u0000", "\u007F", "\u2028",
            "\u202E", "\u00AD", "\uD800", "\uDC00", "\uD83D\uDE00", "\uDB40\uDC01"};
        IRegexParser parser = IRegex.parser().maxLength(1).build();
        Random random = new Random(9485);
        for (int i = 0; i < 20_000; i++) {
            StringBuilder pattern = new StringBuilder();
            int n = 2 + random.nextInt(38);
            for (int k = 0; k < n; k++) {
                pattern.append(pieces[random.nextInt(pieces.length)]);
            }
            String p = pattern.toString();
            int length = CodePoints.length(p);
            if (length < 2 || length > 40) {
                continue;
            }
            String message = assertThrows(IRegexConstraintException.class, () -> parser.parse(p)).getMessage();
            String quoted = message.substring(message.indexOf(" (in \"") + 6, message.length() - 2);
            assertEquals(p, unquote(quoted), message);
            int literal = 0;
            for (int at = 0; at < quoted.length(); at++) {
                if (quoted.charAt(at) == '\\') {
                    if (at + 1 < quoted.length() && quoted.charAt(at + 1) == 'u') {
                        at += quoted.charAt(at + 2) == '{' ? quoted.indexOf('}', at) - at : 5;
                    } else {
                        literal++;
                    }
                }
            }
            assertEquals(p.split("\\\\(?!u)", -1).length - 1, literal, message);
            quoted.codePoints().mapToObj(Character::toString)
                    .forEach(c -> assertTrue(c.equals("\\") || Quote.escape(c).equals(c), message));
        }
    }

    /** {@code quoted} read back: an escape where a backslash precedes a {@code u}, and any other backslash itself. */
    private static String unquote(String quoted) {
        StringBuilder out = new StringBuilder();
        for (int at = 0; at < quoted.length(); at++) {
            char c = quoted.charAt(at);
            if (c != '\\' || at + 1 == quoted.length() || quoted.charAt(at + 1) != 'u') {
                out.append(c);
            } else if (quoted.charAt(at + 2) == '{') {
                int end = quoted.indexOf('}', at);
                out.appendCodePoint(Integer.parseInt(quoted, at + 3, end, 16));
                at = end;
            } else {
                out.append((char) Integer.parseInt(quoted, at + 2, at + 6, 16));
                at += 5;
            }
        }
        return out.toString();
    }

    /** The code points beside those escaped, none of which hides or reorders text. */
    @ParameterizedTest
    @ValueSource(ints = {0x061B, 0x061D, 0x00AC, 0x00AE, 0x2010, 0x202F, 0x3163, 0xFFA1, 0x1D172})
    void showsACodePointBesideAnEscapedOneAsItIs(int codePoint) {
        String c = Character.toString(codePoint);
        IRegexSyntaxException e = assertThrows(IRegexSyntaxException.class, () -> IRegex.parse(c + "\\" + c));
        assertEquals("'\\" + c + "' is not a valid I-Regexp escape", e.description());
        assertEquals(e.description() + " (at position 1 in \"" + c + "\\" + c + "\")", e.getMessage());
    }

    static Stream<Arguments> longPatterns() {
        String smile = "\uD83D\uDE00";
        return Stream.of(
                arguments("a".repeat(38) + "\\d", 38, "a".repeat(38) + "\\d"),
                arguments("a".repeat(39) + "\\d", 39, "..." + "a".repeat(38) + "\\d"),
                arguments("a".repeat(62) + "\\d", 62, "..." + "a".repeat(38) + "\\d"),
                arguments("\\d" + "b".repeat(100), 0, "\\d" + "b".repeat(38) + "..."),
                arguments("a".repeat(20) + "\\d" + "b".repeat(100), 20, "a".repeat(20) + "\\d" + "b".repeat(18)
                        + "..."),
                arguments("a".repeat(21) + "\\d" + "b".repeat(100), 21, "..." + "a".repeat(20) + "\\d"
                        + "b".repeat(18) + "..."),
                arguments("a".repeat(100) + "\\d" + "b".repeat(100), 100,
                        "..." + "a".repeat(20) + "\\d" + "b".repeat(18) + "..."),
                arguments(smile.repeat(100) + "\\d", 100, "..." + smile.repeat(38) + "\\d"),
                arguments("a".repeat(1_000_000) + "\\d", 1_000_000, "..." + "a".repeat(38) + "\\d"));
    }

    /**
     * A pattern longer than 40 code points is shown as the 40 about the position, 20 before it where there are 20, a
     * cut end marked inside the quotes; the last is longer than any parser admits.
     */
    @ParameterizedTest
    @MethodSource("longPatterns")
    void showsALongPatternAboutThePosition(String pattern, int position, String shown) {
        IRegexSyntaxException e = assertThrows(IRegexSyntaxException.class,
                () -> IRegex.compile(pattern, Character::getType));
        assertEquals(position, e.position());
        assertEquals("'\\d' is not a valid I-Regexp escape (at position " + position + " in \"" + shown + "\")",
                e.getMessage());
        assertSame(pattern, e.pattern());
    }

    @Test
    void showsTheEndOfALongPatternRefusedForItsExpansion() {
        String pattern = "x".repeat(70) + "a{200000}";
        IRegexSyntaxException e = assertThrows(IRegexSyntaxException.class, () -> IRegex.parse(pattern));
        assertEquals("pattern expands to too many states to compile (at position 71 in \"..."
                + "x".repeat(31) + "a{200000}\")", e.getMessage());
    }

    /**
     * A message holds nothing of the pattern but its quotation of 40 code points and what the description quotes:
     * a marker standing outside the window, at either end, is in neither, for a refusal of the grammar and one of a
     * length.
     */
    @Test
    void aMessageHoldsNoMoreOfThePatternThanItsQuotation() {
        String pattern = "Z" + "a".repeat(60) + "\\d" + "b".repeat(60) + "Z";
        IRegexSyntaxException syntax = assertThrows(IRegexSyntaxException.class, () -> IRegex.parse(pattern));
        assertFalse(syntax.getMessage().contains("Z"), syntax.getMessage());
        String quoted = syntax.getMessage().substring(syntax.getMessage().indexOf(" in \"") + 4);
        assertEquals(40 + "\"......\")".length(), quoted.length(), quoted);

        String longer = "a".repeat(40) + "Z".repeat(1_000);
        IRegexConstraintException length = assertThrows(IRegexConstraintException.class, () -> IRegex.parse(longer));
        assertEquals("pattern is longer than the maximum length of 1024 in code points (in \"" + "a".repeat(40)
                + "...\")", length.getMessage());
    }
}
