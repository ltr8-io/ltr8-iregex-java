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

import java.util.function.IntUnaryOperator;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The least and the greatest length of a pattern, in what the conformance suite's {@code lengths} family leaves to the
 * port: how a length is counted, the refusals' types, and the parser a caller makes.
 */
class PatternLengthTest {

    /** The figures README.md states, in bytes of UTF-8, of which a supplementary character is four. */
    @Test
    void aPatternIsAtMost1024BytesByDefaultAnd8192AtMost() {
        String smile = "😀";
        IRegexParser longest = IRegex.parser().maxLength(8_192).build();
        assertEquals(1_024, IRegex.parse(smile.repeat(256)).pattern().getBytes(UTF_8).length);
        assertEquals(8_192, longest.parse(smile.repeat(2_048)).pattern().getBytes(UTF_8).length);

        assertRefused("pattern is longer than the maximum length of 1024 in UTF-8 bytes", smile.repeat(256) + "a",
                IRegex.parser().build());
        assertRefused("pattern is longer than the maximum length of 8192 in UTF-8 bytes", smile.repeat(2_048) + "a",
                longest);
        assertThrows(IllegalArgumentException.class, () -> IRegex.parser().maxLength(8_193).build());
    }

    /**
     * Every text of up to four characters, of one to four bytes and the lone surrogate's three, under every limit
     * about its length: the count is the same whether a comparison of its {@code char}s or a count of bytes judges it.
     */
    @Test
    void aLengthIsCountedInBytesOfUtf8() {
        String[] characters = {"a", "\u00E9", "\u20AC", "\uD83D\uDE00", "\uD800"};
        int[] bytes = {1, 2, 3, 4, 3};
        for (int text = 0; text < 5 * 5 * 5 * 5; text++) {
            StringBuilder pattern = new StringBuilder();
            int length = 0;
            for (int rest = text; rest > 0; rest /= 5) {
                pattern.append(characters[rest % 5]);
                length += bytes[rest % 5];
            }
            for (int limit = 1; limit <= 18; limit++) {
                assertEquals(length > limit ? Constraint.MAX_LENGTH : null,
                        refusal(IRegex.parser().maxLength(limit), pattern.toString()), pattern + " at most " + limit);
                assertEquals(length < limit ? Constraint.MIN_LENGTH : null,
                        refusal(IRegex.parser().minLength(limit), pattern.toString()), pattern + " at least " + limit);
            }
        }
    }

    /** The constraint that refuses {@code pattern}, or null: one with a lone surrogate is no I-Regexp either way. */
    private static Constraint refusal(IRegexParser.Builder options, String pattern) {
        try {
            options.build().parse(pattern);
            return null;
        } catch (IRegexConstraintException e) {
            return e.constraint();
        } catch (IRegexSyntaxException e) {
            return null;
        }
    }

    private static void assertRefused(String description, String pattern, IRegexParser parser) {
        IRegexConstraintException e = assertThrows(IRegexConstraintException.class, () -> parser.parse(pattern));
        assertEquals(Constraint.MAX_LENGTH, e.constraint());
        assertEquals(description, e.description());
        assertEquals(description + " (in \"" + "😀".repeat(64) + "...\")", e.getMessage());
        assertSame(pattern, e.pattern());
    }

    /** With a source of categories beside the pattern, the default limit is the same. */
    @Test
    void aParseWithASourceHasTheDefaultLimit() {
        IRegex.parse("a".repeat(1_024), Character::getType);
        assertThrows(IRegexConstraintException.class, () -> IRegex.parse("a".repeat(1_025), Character::getType));
    }

    /** So that a caller tells a pattern the library declines from text that is no I-Regexp, by a catch of either. */
    @Test
    void aRefusalForALengthAndOneOfTheSyntaxAreSiblings() {
        assertEquals(IllegalArgumentException.class, IRegexConstraintException.class.getSuperclass());
        assertEquals(RuntimeException.class, IRegexSyntaxException.class.getSuperclass());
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
