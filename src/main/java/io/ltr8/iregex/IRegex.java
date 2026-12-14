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

import java.util.Objects;
import java.util.function.IntUnaryOperator;

/**
 * A pattern in I-Regexp, the interoperable regular expression format of RFC 9485, tested against whole strings.
 * <p>{@link #parse} accepts the grammar RFC 9485 defines and refuses everything outside it, never reinterpreting:
 * {@code \d}, {@code \w} and {@code \s}, character-class subtraction, back-references, lookaround, Unicode blocks.
 * It also refuses a class range whose start is above its end, such as {@code [z-a]}, and a quantifier {@code {n,m}}
 * with {@code n} above {@code m}, such as {@code a{2,1}}: the grammar alone admits them, but the RFC gives a pattern
 * the meaning XML Schema gives its regular expressions, and XML Schema makes such a range invalid and defines a
 * quantifier only where {@code n} is at most {@code m}. {@code ^} and {@code $} are literal characters, as the RFC
 * has them.
 * <p><b>The cost of matching.</b> {@link #matches} returns the RFC's Boolean result without backtracking, in time
 * linear in the length of the input: each character costs at most one step through each instruction of the
 * automaton, which the expansion limit holds to 200,000. So a pattern near the limit makes every character
 * expensive: measured on JDK 25, such a pattern took 0.5 to 0.8 seconds per 1,000 characters of input, a figure that
 * depends on the machine and is only indicative. A caller that takes both patterns and inputs from untrusted sources
 * bounds the length of the input as well.
 * <p><b>The expansion limit.</b> A pattern is compiled to an automaton of at most 200,000 instructions, in which
 * a bounded quantifier repeats its atom, so {@code a{0,1000000}} and {@code (a{1000}){1000}} exceed it. RFC 9485
 * allows an implementation to limit bounded quantifiers; this one refuses such a pattern at {@link #parse}, with
 * an {@link IRegexSyntaxException}, and {@link #matches} never throws one.
 * <p><b>The nesting limit.</b> Groups nest at most 1,000 deep; a pattern nesting deeper is refused at
 * {@link #parse}, at the {@code (} that passes the limit. Neither {@link #parse} nor {@link #matches} takes more
 * of the thread's stack for a longer or deeper pattern.
 * <p>An {@code IRegex} is immutable and safe to share between threads, provided its category source is: the
 * automaton is built by {@link #parse}, and every field is final.
 */
public final class IRegex {

    private static final IntUnaryOperator JDK_CATEGORIES = Character::getType;

    private final String pattern;
    private final IntUnaryOperator generalCategory;
    private final NfaProgram program;

    private IRegex(String pattern, IntUnaryOperator generalCategory, NfaProgram program) {
        this.pattern = pattern;
        this.generalCategory = generalCategory;
        this.program = program;
    }

    /**
     * Parses {@code pattern} as an I-Regexp whose {@code \p{..}} and {@code \P{..}} are judged by the running JDK's
     * Unicode data, {@link Character#getType(int)}. Two patterns parsed this way are equal when their text is. The
     * pattern must not change during the call, and is copied once, into the {@code String} that {@link #pattern()}
     * answers: a {@code String} is kept as it is.
     *
     * @throws IRegexSyntaxException if {@code pattern} is not an I-Regexp, or passes the expansion or the nesting
     *         limit
     * @throws NullPointerException if {@code pattern} is null
     */
    public static IRegex parse(CharSequence pattern) {
        return parse(pattern, JDK_CATEGORIES);
    }

    /**
     * Parses {@code pattern} as an I-Regexp whose {@code \p{..}} and {@code \P{..}} are judged by
     * {@code generalCategory}, a function from a code point to its general category as one of
     * {@link Character#getType(int)}'s constants ({@link Character#UPPERCASE_LETTER} and so on). It lets a caller
     * judge by a Unicode version other than the running JDK's. The pattern is copied as {@link #parse(CharSequence)}
     * copies it.
     * <p>The function must be pure, safe to call from any thread, and total over every Unicode scalar value. It is
     * called only by {@link #matches}, only when a category escape, alone or in a class, is tested against a code
     * point of the input; it may be called more than once for one code point and not at all for another, and it is
     * never asked about a surrogate. An answer that is no {@code Character.getType} constant, or is
     * {@link Character#SURROGATE}, makes {@link #matches} throw {@link IllegalArgumentException}; an exception the
     * function throws propagates from {@link #matches}.
     *
     * @throws IRegexSyntaxException if {@code pattern} is not an I-Regexp, or passes the expansion or the nesting
     *         limit
     * @throws NullPointerException if either argument is null
     */
    public static IRegex parse(CharSequence pattern, IntUnaryOperator generalCategory) {
        Objects.requireNonNull(pattern, "pattern");
        Objects.requireNonNull(generalCategory, "generalCategory");
        String source = pattern.toString();
        RegexNode tree = new IRegexParser(source).parse();
        return new IRegex(source, generalCategory, NfaProgram.compile(tree, source, generalCategory));
    }

    /**
     * Whether the whole of {@code input} matches this pattern, the one operation RFC 9485 defines: the pattern is
     * not searched for within the input. RFC 9485 matches sequences of Unicode scalar values, so an input holding a lone
     * surrogate matches no pattern. Time is linear in the length of the input, at a cost per character the expansion
     * limit bounds (see {@link IRegex}). {@code input} is read in place, by index, and must not change during the
     * call.
     *
     * @throws IllegalArgumentException if the category source answers with a value that is no
     *         {@code Character.getType} constant, or is {@code SURROGATE}
     * @throws NullPointerException if {@code input} is null
     */
    public boolean matches(CharSequence input) {
        Objects.requireNonNull(input, "input");
        return program.matches(input, 0, input.length());
    }

    /**
     * Whether the whole of {@code input[from, to)} matches this pattern, as {@link #matches(CharSequence)} judges the
     * text the range holds: for text standing in a larger one, which is neither copied nor read outside the range. A
     * range that cuts a surrogate pair holds a lone surrogate, and so matches no pattern.
     *
     * @throws IllegalArgumentException if the category source answers with a value that is no
     *         {@code Character.getType} constant, or is {@code SURROGATE}
     * @throws IndexOutOfBoundsException if {@code [from, to)} is not a range of {@code input}
     * @throws NullPointerException if {@code input} is null
     */
    public boolean matches(CharSequence input, int from, int to) {
        Objects.requireNonNull(input, "input");
        Objects.checkFromToIndex(from, to, input.length());
        return program.matches(input, from, to);
    }

    /** The text of the pattern as passed to {@link #parse}. */
    public String pattern() {
        return pattern;
    }

    /** Returns the pattern, as {@link #pattern()} does. */
    @Override
    public String toString() {
        return pattern;
    }

    /**
     * Equal when the patterns are equal and the category sources are equal by their own {@code equals}, which for a
     * lambda or a method reference is identity. Every pattern parsed by {@link #parse(CharSequence)} shares one source.
     */
    @Override
    public boolean equals(Object o) {
        return o instanceof IRegex other && pattern.equals(other.pattern)
                && generalCategory.equals(other.generalCategory);
    }

    @Override
    public int hashCode() {
        return 31 * pattern.hashCode() + generalCategory.hashCode();
    }
}
