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
import org.junit.jupiter.api.function.Executable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A refusal holds nothing of the pattern, and is safe to log whatever the pattern holds: its message states the reason
 * and the position, or the limit passed, and it has no cause, by every path, the grammar, the nesting and expansion
 * limits and the two lengths.
 */
class RefusalHoldsNothingOfThePatternTest {

    /** The characters a message is written in. A refused pattern's other characters are in none. */
    private static final String SAID = "abcdefghijklmnopqrstuvwxyz0123456789 -()IRU";

    /** Refused patterns, by each description, made of characters no description holds wherever they can be. */
    private static final List<String> REFUSED = List.of(
            "QZ)W", "(".repeat(1_001) + "QZ", "QZ(XW", "QZ]W", "QZ\\", "QZ\\pW", "QZ\\p{LuW", "QZ{3W", "QZ[XW",
            "QZ[]W", "QZ[\\", "QZ[X-W]", "QZ[[W]", "QZ\\WX", "QZ{5,3}W", "QZ{W}", "QZ{99999999999}", "QZ\\p{XW}",
            "QZ{200000}", "QZ\n[INFO] FORGED\n\\W", "\uD800QZ", "QZ[\uDC00]", "QZ‮\\W", "QZ\"\\W",
            "QZXW".repeat(300), "QZXW".repeat(5_000) + "\\W");

    private static final Set<String> DESCRIPTIONS = Set.of(
            "unexpected closing parenthesis", "groups are nested too deeply", "expected a closing parenthesis",
            "unexpected character where an atom was expected", "trailing backslash", "expected an opening brace",
            "expected a closing brace", "unterminated character class", "empty character class",
            "trailing backslash in character class", "character range is out of order",
            "invalid character inside a character class", "invalid I-Regexp escape", "quantifier bounds are out of order",
            "expected a decimal quantity", "quantifier is too large", "invalid I-Regexp Unicode category",
            "pattern expands to too many states to compile");

    @Test
    void noRefusalHoldsAPieceOfThePatternOrACause() {
        Set<String> descriptions = new TreeSet<>();
        Set<Constraint> constraints = EnumSet.noneOf(Constraint.class);
        int refusals = 0;
        for (String pattern : REFUSED) {
            for (IRegexParserException refused : refusals(pattern)) {
                assertNull(refused.getCause(), refused::getMessage);
                assertEquals(0, refused.getSuppressed().length, refused::getMessage);
                String message = refused.getMessage();
                int[] cp = pattern.codePoints().toArray();
                for (int i = 0; i + 3 <= cp.length; i++) {
                    String piece = new String(cp, i, 3);
                    assertFalse(message.contains(piece), () -> "'" + piece + "' in " + message);
                }
                for (int c : cp) {
                    assertTrue(SAID.indexOf(c) >= 0 || message.indexOf(c) < 0,
                            () -> Character.getName(c) + " in " + message);
                }
                switch (refused) {
                    case IRegexSyntaxException syntax -> {
                        assertEquals(syntax.description() + " (at position " + syntax.position() + ")", message);
                        descriptions.add(syntax.description());
                    }
                    case IRegexConstraintException constraint -> {
                        assertEquals(constraint.description(), message);
                        constraints.add(constraint.constraint());
                    }
                    case IRegexLimitException limit -> {
                        assertEquals(limit.description() + " (at position " + limit.position() + ")", message);
                        descriptions.add(limit.description());
                    }
                }
                refusals++;
            }
        }
        assertEquals(new TreeSet<>(DESCRIPTIONS), descriptions);
        assertEquals(EnumSet.allOf(Constraint.class), constraints);
        assertEquals(154, refusals);
    }

    @Test
    void aMessageStatesTheReasonAndThePositionAlone() {
        assertEquals("invalid I-Regexp escape (at position 0)", message(() -> IRegex.parse("\\u0041")));
        assertEquals("unexpected character where an atom was expected (at position 1)",
                message(() -> IRegex.parse("a\uD800")));
        assertEquals("character range is out of order (at position 2)", message(() -> IRegex.parse("x[z-a]")));
        assertEquals("quantifier bounds are out of order (at position 1)", message(() -> IRegex.parse("a{5,3}")));
        assertEquals("invalid I-Regexp Unicode category (at position 0)",
                message(() -> IRegex.parse("\\p{" + "X".repeat(1_000) + "}")));
        assertEquals("pattern is shorter than the minimum length of 3 in code points",
                message(() -> IRegex.parser().minLength(3).build().parse("ab")));
        assertEquals("pattern is longer than the maximum length of 1024 in code points",
                message(() -> IRegex.parse("a".repeat(1_025))));
    }

    private static String message(Executable parse) {
        return assertThrows(RuntimeException.class, parse).getMessage();
    }

    /**
     * {@code pattern} refused by every path that refuses it: each public parse, a parser of the greatest length and one
     * of a least length past it, and the compile beneath them, which judges no length.
     */
    private static List<IRegexParserException> refusals(String pattern) {
        IRegexParser longest = IRegex.parser().maxLength(8_192).build();
        IRegexParser fewest = IRegex.parser().minLength(8_192).maxLength(8_192).build();
        List<IRegexParserException> refused = new ArrayList<>();
        for (Executable parse : List.<Executable>of(
                () -> IRegex.parse(pattern),
                () -> IRegex.parse(pattern, Character::getType),
                () -> IRegex.parser().build().parse(pattern),
                () -> longest.parse(pattern),
                () -> fewest.parse(pattern),
                () -> IRegex.compile(pattern, Character::getType))) {
            try {
                parse.execute();
            } catch (IRegexParserException e) {
                refused.add(e);
            } catch (Throwable e) {
                throw new AssertionError(e);
            }
        }
        assertTrue(refused.size() >= 4, pattern);
        return refused;
    }
}
