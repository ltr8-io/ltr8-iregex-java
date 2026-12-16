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

import io.ltr8.iregex.IRegexLimitException.Limit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * Each limit is refused as an {@link IRegexLimitException} carrying its limit and its figure, through every entry point,
 * and the base is a closed set of kinds a caller switches over with no {@code default}.
 */
class LimitRefusalTest {

    /** A pattern past each limit within the default length, so that every entry point reaches the limit. */
    static Stream<Arguments> pastEachLimit() {
        return Stream.of(
                arguments("a{200000}", Limit.EXPANSION, 200_000L, "pattern expands to too many states to compile", 1),
                arguments("x" + "(".repeat(1_001), Limit.NESTING, 1_000L, "groups are nested too deeply", 1_001),
                arguments("a{2147483648}", Limit.QUANTITY, 2_147_483_647L, "quantifier is too large", 1),
                arguments("a{0,2147483648}", Limit.QUANTITY, 2_147_483_647L, "quantifier is too large", 1));
    }

    @ParameterizedTest
    @MethodSource("pastEachLimit")
    void eachLimitIsItsOwnKindWithItsBoundThroughEveryEntryPoint(String pattern, Limit limit, long bound,
            String description, int position) {
        IRegexParser longest = IRegex.parser().maxLength(8_192).build();
        for (Executable parse : List.<Executable>of(
                () -> IRegex.parse(pattern),
                () -> IRegex.parse(pattern, Character::getType),
                () -> IRegex.parser().build().parse(pattern),
                () -> longest.parse(pattern))) {
            IRegexLimitException e = assertThrows(IRegexLimitException.class, parse);
            assertEquals(limit, e.limit());
            assertEquals(bound, e.bound());
            assertEquals(description, e.description());
            assertEquals(position, e.position());
            assertEquals(description + " (at position " + position + ")", e.getMessage());
            assertNull(e.getCause());
        }
    }

    @Test
    void theBoundsAreTheLibrarysFigures() {
        assertEquals(NfaProgram.MAX_INSTRUCTIONS, new IRegexLimitException(Limit.EXPANSION, 0).bound());
        assertEquals(PatternReader.MAX_NESTING, new IRegexLimitException(Limit.NESTING, 0).bound());
        assertEquals(Integer.MAX_VALUE, new IRegexLimitException(Limit.QUANTITY, 0).bound());
        assertEquals(List.of(Limit.EXPANSION, Limit.NESTING, Limit.QUANTITY), List.of(Limit.values()));
    }

    /** Out of order is a fault of the text, which no reader admits, and no limit. */
    @Test
    void quantifierBoundsOutOfOrderAreSyntax() {
        IRegexSyntaxException e = assertThrows(IRegexSyntaxException.class, () -> IRegex.parse("a{2147483647,1}"));
        assertEquals("quantifier bounds are out of order", e.description());
    }

    static Stream<Arguments> oneOfEachKind() {
        return Stream.of(
                arguments("\\d", "syntax 0"),
                arguments("a".repeat(1_025), "constraint MAX_LENGTH 1024"),
                arguments("a{200000}", "limit EXPANSION 200000 1"));
    }

    /** The switch has no {@code default}: the compiler holds it to every kind the base permits. */
    @ParameterizedTest
    @MethodSource("oneOfEachKind")
    void aCallerSwitchesOverTheBaseWithNoDefault(String pattern, String expected) {
        IRegexParserException refused = assertThrows(IRegexParserException.class, () -> IRegex.parse(pattern));
        String kind = switch (refused) {
            case IRegexSyntaxException syntax -> "syntax " + syntax.position();
            case IRegexConstraintException constraint -> "constraint " + constraint.constraint() + " "
                    + constraint.bound();
            case IRegexLimitException limit -> "limit " + limit.limit() + " " + limit.bound() + " "
                    + limit.position();
        };
        assertEquals(expected, kind);
    }
}
