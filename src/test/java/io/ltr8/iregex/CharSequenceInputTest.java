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
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.CharBuffer;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A match over any {@link CharSequence}, whole or as a range of a larger one, answers as it does over the
 * {@code String} of the same characters, reads nothing outside the range and copies nothing; and a pattern is parsed
 * from any sequence as from its {@code String}, and kept as one.
 * {@link ConformanceSuiteTest} judges each input of the suite as a range too.
 */
class CharSequenceInputTest {

    private static final String ALPHABET = "aabbc\uD83D😀\uDE00\n";

    /** Patterns of each way {@link NfaProgram} has of matching: one word of bits, several words, the thread lists. */
    @ParameterizedTest
    @ValueSource(strings = {"[a-c]*😀?", "(a|b😀)*c?", "\\p{So}*[^b]*", ".{0,3}",
        "([ab]|😀){0,40}c?.{0,2}", "[^a]{0,100}", "([a-c]|😀){0,300}", "[^\\p{So}b]{0,300}"})
    void aRangeIsJudgedAsItsSubstring(String pattern) {
        IRegex regex = IRegex.parse(pattern);
        Random random = new Random(17);
        int matched = 0;
        int judged = 0;
        for (int t = 0; t < 500; t++) {
            String text = randomText(random);
            for (int from = 0; from <= text.length(); from++) {
                for (int to = from; to <= text.length(); to++) {
                    String what = "\"" + pattern + "\" over [" + from + ", " + to + ") of "
                            + text.chars().boxed().toList();
                    boolean expected = regex.matches(text.substring(from, to));
                    assertEquals(expected, regex.matches(new Guarded(text, from, to), from, to), what);
                    matched += expected ? 1 : 0;
                    judged++;
                }
            }
        }
        assertTrue(matched > judged / 10 && matched < judged * 9 / 10, matched + " of " + judged);
    }

    private static String randomText(Random random) {
        StringBuilder text = new StringBuilder();
        for (int length = random.nextInt(9); length > 0; length--) {
            text.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return text.toString();
    }

    @Test
    void aSequenceOtherThanAStringIsReadAsTheString() {
        IRegex regex = IRegex.parse("[A-Z]{3}-[0-9]{4}");
        for (String text : List.of("ABC-1234", "ABC-123", "", "ABC-1234\uD83D")) {
            String larger = "A" + text + "5";
            for (CharSequence sequence : List.of(new StringBuilder(text), CharBuffer.wrap(text),
                    CharBuffer.wrap(text.toCharArray()), new Guarded(text, 0, text.length()))) {
                assertEquals(regex.matches(text), regex.matches(sequence), text + " as " + sequence.getClass());
            }
            for (CharSequence sequence : List.of(larger, new StringBuilder(larger), CharBuffer.wrap(larger),
                    CharBuffer.wrap(larger.toCharArray()))) {
                assertEquals(regex.matches(text), regex.matches(sequence, 1, 1 + text.length()),
                        text + " within " + sequence.getClass());
            }
        }
    }

    @Test
    void aRangeThatCutsASurrogatePairMatchesNothing() {
        IRegex any = IRegex.parse(".*");
        String text = "a😀b";
        assertTrue(any.matches(new Guarded(text, 1, 3), 1, 3));
        assertFalse(any.matches(new Guarded(text, 0, 2), 0, 2));
        assertFalse(any.matches(new Guarded(text, 2, 4), 2, 4));
    }

    @Test
    void anEmptyRangeIsTheEmptyText() {
        for (int at = 0; at <= 3; at++) {
            assertTrue(IRegex.parse("a*").matches(new Guarded("aaa", at, at), at, at));
            assertFalse(IRegex.parse("a+").matches(new Guarded("aaa", at, at), at, at));
        }
    }

    @Test
    void aRangeOutsideTheTextIsRefusedAtEntry() {
        IRegex regex = IRegex.parse("a*");
        assertThrows(IndexOutOfBoundsException.class, () -> regex.matches("aaa", -1, 2));
        assertThrows(IndexOutOfBoundsException.class, () -> regex.matches("aaa", 0, 4));
        assertThrows(IndexOutOfBoundsException.class, () -> regex.matches("aaa", 2, 1));
        NullPointerException input = assertThrows(NullPointerException.class, () -> regex.matches(null, 0, 0));
        assertEquals("input", input.getMessage());
    }

    @Test
    void aPatternIsParsedFromAnySequenceAndKeptAsItsOwnText() {
        StringBuilder buffer = new StringBuilder("\\p{Lu}+");
        IRegex regex = IRegex.parse(buffer);
        buffer.setLength(0);
        assertEquals("\\p{Lu}+", regex.pattern());
        assertEquals(IRegex.parse("\\p{Lu}+"), regex);
        assertTrue(regex.matches("AB"));

        IRegex shared = IRegex.parse(CharBuffer.wrap("\\p{Lu}+"), cp -> Character.UPPERCASE_LETTER);
        assertTrue(shared.matches("ab"));

        IRegexSyntaxException refused = assertThrows(IRegexSyntaxException.class,
                () -> IRegex.parse(new StringBuilder("a\\d")));
        assertEquals(List.of(1, "a\\d"), List.of(refused.position(), refused.pattern()));
    }

    /** A sequence that fails the test where it is read outside {@code [from, to)}, or copied. */
    private record Guarded(String backing, int from, int to) implements CharSequence {

        @Override
        public int length() {
            return backing.length();
        }

        @Override
        public char charAt(int index) {
            if (index < from || index >= to) {
                throw new AssertionError("read index " + index + " outside [" + from + ", " + to + ")");
            }
            return backing.charAt(index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            throw new AssertionError("subSequence(" + start + ", " + end + ")");
        }

        @Override
        public String toString() {
            throw new AssertionError("toString()");
        }
    }
}
