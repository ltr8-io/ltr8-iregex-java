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

/**
 * Thrown by {@link IRegex#parse} and {@link IRegexParser#parse} when a pattern passes one of this library's limits,
 * which no option moves: it may be an I-Regexp, and another reader may read it. {@link IRegex#matches} never throws
 * it.
 *
 * <p>Its message is its {@link #description()} and its {@link #position()}, as an {@link IRegexSyntaxException}'s
 * is.
 */
public final class IRegexLimitException extends IRegexParserException {

    /**
     * The limit a pattern passed, each with the figure {@link #bound()} answers. A minor version may add a limit; a
     * caller that matches every limit keeps a default arm.
     */
    public enum Limit {

        /**
         * What the pattern expands to: an automaton of at most 200,000 instructions, in which a bounded quantifier
         * repeats its atom.
         */
        EXPANSION("pattern expands to too many states to compile", NfaProgram.MAX_INSTRUCTIONS),

        /** Groups open at once: at most 1,000. */
        NESTING("groups are nested too deeply", PatternReader.MAX_NESTING),

        /** A quantifier's count, either of its two: at most 2,147,483,647, which is 2^31 - 1. */
        QUANTITY("quantifier is too large", Integer.MAX_VALUE);

        private final String description;
        private final long bound;

        Limit(String description, long bound) {
            this.description = description;
            this.bound = bound;
        }
    }

    private final Limit limit;
    private final int position;

    IRegexLimitException(Limit limit, int position) {
        super(limit.description + " (at position " + position + ")");
        this.limit = limit;
        this.position = position;
    }

    /** The limit the pattern passed. */
    public Limit limit() {
        return limit;
    }

    /** The figure the pattern passed, as {@link Limit} gives each: 200,000, 1,000 or 2,147,483,647. */
    public long bound() {
        return limit.bound;
    }

    /**
     * Which limit the pattern passed, without its position, for a caller that words its own message: one of
     * {@code pattern expands to too many states to compile}, {@code groups are nested too deeply} and
     * {@code quantifier is too large}.
     */
    public String description() {
        return limit.description;
    }

    /**
     * The index, counted in code points from 0, of the first code point of the construct at which the pattern passes
     * the limit: the {@code (} of the group that nests too deep, the quantifier whose count is too large, or the
     * construct during whose expansion the automaton passes its limit.
     */
    public int position() {
        return position;
    }
}
