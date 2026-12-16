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
 * <p><b>The length bound.</b> A pattern is at most 1,024 code points long, a lone surrogate one, and a parser made
 * by {@link #parser()} may admit up to 8,192. The bound is this library's, and not RFC 9485's. A longer pattern is
 * refused with an {@link IRegexConstraintException}, before its grammar is judged.
 * <p><b>The limits.</b> Three bounds no option moves are this library's limits, and a pattern past one is refused at
 * {@link #parse} with an {@link IRegexLimitException}; {@link #matches} never throws one:
 * <ul>
 * <li>{@link IRegexLimitException.Limit#EXPANSION}: a pattern is compiled to an automaton of at most 200,000
 * instructions, in which a bounded quantifier repeats its atom, so {@code a{0,1000000}} and
 * {@code (a{1000}){1000}} exceed it. RFC 9485 allows an implementation to limit bounded quantifiers.</li>
 * <li>{@link IRegexLimitException.Limit#NESTING}: groups nest at most 1,000 deep, and a pattern nesting deeper is
 * refused at the {@code (} that passes the limit. Neither {@link #parse} nor {@link #matches} takes more of the
 * thread's stack for a longer or deeper pattern.</li>
 * <li>{@link IRegexLimitException.Limit#QUANTITY}: a quantifier's count is at most 2,147,483,647, which is
 * 2^31 - 1.</li>
 * </ul>
 * <p>An {@code IRegex} is immutable and safe to share between threads, provided its category source is: the
 * automaton is built by {@link #parse}, and every field is final.
 */
public final class IRegex {

    static final IntUnaryOperator JDK_CATEGORIES = Character::getType;
    private static final IRegexParser DEFAULT = parser().build();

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
     * Unicode data, {@link Character#getType(int)}. Two patterns parsed this way are equal when their text is.
     *
     * @throws IRegexConstraintException if {@code pattern} is longer than 1,024 code points
     * @throws IRegexSyntaxException if {@code pattern} is not an I-Regexp
     * @throws IRegexLimitException if {@code pattern} passes the expansion or the nesting limit, or a quantifier's
     *         count passes its own
     * @throws NullPointerException if {@code pattern} is null
     */
    public static IRegex parse(String pattern) {
        return DEFAULT.parse(pattern);
    }

    /**
     * Parses {@code pattern} as an I-Regexp whose {@code \p{..}} and {@code \P{..}} are judged by
     * {@code generalCategory}, a function from a code point to its general category as one of
     * {@link Character#getType(int)}'s constants ({@link Character#UPPERCASE_LETTER} and so on). It lets a caller
     * judge by a Unicode version other than the running JDK's.
     * <p>The function must be pure, safe to call from any thread, and total over every Unicode scalar value. It is
     * called only by {@link #matches}, only when a category escape, alone or in a class, is tested against a code
     * point of the input; it may be called more than once for one code point and not at all for another, and it is
     * never asked about a surrogate. An answer that is no {@code Character.getType} constant, or is
     * {@link Character#SURROGATE}, makes {@link #matches} throw {@link IllegalArgumentException}; an exception the
     * function throws propagates from {@link #matches}.
     *
     * @throws IRegexConstraintException if {@code pattern} is longer than 1,024 code points
     * @throws IRegexSyntaxException if {@code pattern} is not an I-Regexp
     * @throws IRegexLimitException if {@code pattern} passes the expansion or the nesting limit, or a quantifier's
     *         count passes its own
     * @throws NullPointerException if either argument is null
     */
    public static IRegex parse(String pattern, IntUnaryOperator generalCategory) {
        Objects.requireNonNull(pattern, "pattern");
        return parser().generalCategory(generalCategory).build().parse(pattern);
    }

    /**
     * The options of a parser, each at its default: a pattern of at most 1,024 code points, judged by the running
     * JDK's Unicode data, as {@link #parse(String)} takes it.
     */
    public static IRegexParser.Builder parser() {
        return new IRegexParser.Builder();
    }

    /** {@code pattern} read and compiled whatever its length, which {@link IRegexParser#parse} judges. */
    static IRegex compile(String pattern, IntUnaryOperator generalCategory) {
        RegexNode tree = new PatternReader(pattern).parse();
        return new IRegex(pattern, generalCategory, NfaProgram.compile(tree, generalCategory));
    }

    /**
     * Whether the whole of {@code input} matches this pattern, the one operation RFC 9485 defines: the pattern is
     * not searched for within the input. RFC 9485 matches sequences of Unicode scalar values, so an input holding a lone
     * surrogate matches no pattern. Time is linear in the length of the input, at a cost per character the expansion
     * limit bounds (see {@link IRegex}).
     *
     * @throws IllegalArgumentException if the category source answers with a value that is no
     *         {@code Character.getType} constant, or is {@code SURROGATE}
     * @throws NullPointerException if {@code input} is null
     */
    public boolean matches(CharSequence input) {
        Objects.requireNonNull(input, "input");
        return program.matches(input);
    }

    /** The pattern, as passed to the parse. */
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
     * lambda or a method reference is identity. Every pattern parsed by {@link #parse(String)} shares one source.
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
