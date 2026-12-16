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

import io.ltr8.iregex.IRegexConstraintException.Constraint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.function.IntUnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The least and the greatest length of a pattern, in what the conformance suite's {@code lengths} family leaves to the
 * port: the figures, the refusals' types, and the parser a caller makes.
 */
class PatternLengthTest {

    /** The figures README.md states, in code points, of which a supplementary character is one, two UTF-16 units. */
    @Test
    void aPatternIsAtMost1024CodePointsByDefaultAnd8192AtMost() {
        String smile = "\uD83D\uDE00";
        IRegexParser longest = IRegex.parser().maxLength(8_192).build();
        assertEquals(2_048, IRegex.parse(smile.repeat(1_024)).pattern().length());
        assertEquals(16_384, longest.parse(smile.repeat(8_192)).pattern().length());

        assertRefused("pattern is longer than the maximum length of 1024 in code points", 1_024,
                smile.repeat(1_024) + "a", IRegex.parser().build());
        assertRefused("pattern is longer than the maximum length of 8192 in code points", 8_192,
                smile.repeat(8_192) + "a", longest);
        assertThrows(IllegalArgumentException.class, () -> IRegex.parser().maxLength(8_193).build());
    }

    private static void assertRefused(String description, long bound, String pattern, IRegexParser parser) {
        IRegexConstraintException e = assertThrows(IRegexConstraintException.class, () -> parser.parse(pattern));
        assertEquals(Constraint.MAX_LENGTH, e.constraint());
        assertEquals(bound, e.bound());
        assertEquals(description, e.description());
        assertEquals(description, e.getMessage());
    }

    /** The figure a pattern was held to, through every entry point: the default bound, or the one the caller set. */
    @Test
    void aRefusedLengthCarriesTheBoundItWasHeldTo() {
        String longer = "a".repeat(1_025);
        assertEquals(1_024, assertThrows(IRegexConstraintException.class, () -> IRegex.parse(longer)).bound());
        assertEquals(1_024, assertThrows(IRegexConstraintException.class,
                () -> IRegex.parse(longer, Character::getType)).bound());
        assertEquals(3, assertThrows(IRegexConstraintException.class,
                () -> IRegex.parser().maxLength(3).build().parse("abcd")).bound());
        IRegexConstraintException shorter = assertThrows(IRegexConstraintException.class,
                () -> IRegex.parser().minLength(2).build().parse("a"));
        assertEquals(Constraint.MIN_LENGTH, shorter.constraint());
        assertEquals(2, shorter.bound());
    }

    /**
     * Every width of character counts one, a lone surrogate too, at each edge of a bound set low: a pattern of
     * {@code n} code points is admitted by a {@code maxLength} of {@code n} and a {@code minLength} of {@code n}, and
     * refused by one fewer and one more, whatever its UTF-16 units and bytes of UTF-8.
     */
    @ParameterizedTest
    @ValueSource(strings = {"a", "\u00E9", "\u20AC", "\uD83D\uDE00", "\uD800", "\uDFFF"})
    void everyCodePointCountsOne(String c) {
        String filler = "[" + c + "]";
        for (int n = 3; n <= 6; n++) {
            String pattern = filler + c.repeat(n - 3);
            int length = n;
            if (Character.isSurrogate(c.charAt(0)) && c.length() == 1) {
                pattern = "a".repeat(n - 1) + c;
            }
            String p = pattern;
            Constraint max = assertThrows(IRegexConstraintException.class,
                    () -> IRegex.parser().maxLength(length - 1).build().parse(p)).constraint();
            assertEquals(Constraint.MAX_LENGTH, max);
            Constraint min = assertThrows(IRegexConstraintException.class,
                    () -> IRegex.parser().minLength(length + 1).maxLength(length + 1).build().parse(p)).constraint();
            assertEquals(Constraint.MIN_LENGTH, min);
            IRegexParser exactly = IRegex.parser().minLength(length).maxLength(length).build();
            if (Character.isSurrogate(c.charAt(0)) && c.length() == 1) {
                assertThrows(IRegexSyntaxException.class, () -> exactly.parse(p));
            } else {
                exactly.parse(p);
            }
        }
    }

    /** With a source of categories beside the pattern, the default bound is the same. */
    @Test
    void aParseWithASourceHasTheDefaultBound() {
        IRegex.parse("a".repeat(1_024), Character::getType);
        assertThrows(IRegexConstraintException.class, () -> IRegex.parse("a".repeat(1_025), Character::getType));
    }

    /** So that a caller tells a pattern the library declines from text that is no I-Regexp, by a catch of either. */
    @Test
    void aRefusalForALengthAndOneOfTheSyntaxAreSiblings() {
        assertEquals(IRegexParserException.class, IRegexConstraintException.class.getSuperclass());
        assertEquals(IRegexParserException.class, IRegexSyntaxException.class.getSuperclass());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "-1   | 1024 | minLength is -1, and is 0 or more",
        "0    | 0    | maxLength is 0, and is from 1 to 8192",
        "0    | 8193 | maxLength is 8193, and is from 1 to 8192",
        "1025 | 1024 | minLength is 1025, above the maxLength of 1024"})
    void optionsThatMakeNoParserSayWhy(int minLength, int maxLength, String message) {
        IRegexParser.Builder builder = IRegex.parser().minLength(minLength).maxLength(maxLength);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, builder::build);
        assertEquals(IllegalArgumentException.class, e.getClass());
        assertEquals(message, e.getMessage());
    }

    @Test
    void aParserKeepsTheOptionsItWasMadeWith() {
        IRegexParser.Builder builder = IRegex.parser().minLength(2).maxLength(3);
        IRegexParser parser = builder.build();
        builder.minLength(0).maxLength(1).generalCategory(cp -> Character.UNASSIGNED);
        assertTrue(parser.parse("\\.").matches("."));
        assertEquals(IRegex.parse("abc"), parser.parse("abc"));
        assertThrows(IRegexConstraintException.class, () -> parser.parse("a"));
        assertThrows(IRegexConstraintException.class, () -> parser.parse("abcd"));
    }

    @Test
    void whatAPatternWasReadUnderIsNoPartOfIt() {
        IRegexParser lengths = IRegex.parser().minLength(1).maxLength(8_192).build();
        assertEquals(IRegex.parse("[a-z]+"), lengths.parse("[a-z]+"));
        assertEquals(IRegex.parse("[a-z]+").hashCode(), lengths.parse("[a-z]+").hashCode());

        IntUnaryOperator source = cp -> Character.LOWERCASE_LETTER;
        IRegex judged = IRegex.parser().generalCategory(source).build().parse("\\p{Ll}");
        assertEquals(IRegex.parse("\\p{Ll}", source), judged);
        assertTrue(judged.matches("A"));
        assertFalse(IRegex.parse("\\p{Ll}").matches("A"));
    }

    @Test
    void refusesNull() {
        NullPointerException pattern = assertThrows(NullPointerException.class, () -> IRegex.parser().build().parse(null));
        assertEquals("pattern", pattern.getMessage());
        NullPointerException source = assertThrows(NullPointerException.class,
                () -> IRegex.parser().generalCategory(null));
        assertEquals("generalCategory", source.getMessage());
    }
}
