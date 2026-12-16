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
 * Thrown by {@link IRegex#parse} and {@link IRegexParser#parse} when a pattern is shorter or longer than the parser
 * admits. Such a pattern is not malformed, and may be an I-Regexp: the library declines it before its grammar is
 * judged, so this is no {@link IRegexSyntaxException} and has no position. {@link IRegex#matches} never throws it.
 *
 * <p>Its message is its {@link #description()}, which states the bound passed, and {@link #bound()} gives the figure.
 */
public final class IRegexConstraintException extends IRegexParserException {

    /**
     * The option that refused a pattern. A minor version may add a constraint; a caller that matches every constraint
     * keeps a default arm. A new kind of refusal is a change a caller sees too (see {@link IRegexParserException}).
     */
    public enum Constraint {

        /** The pattern is shorter than {@link IRegexParser.Builder#minLength(int)}. */
        MIN_LENGTH,

        /** The pattern is longer than {@link IRegexParser.Builder#maxLength(int)}, set or by default. */
        MAX_LENGTH
    }

    private final Constraint constraint;
    private final long bound;

    IRegexConstraintException(Constraint constraint, long bound, String description) {
        super(description);
        this.constraint = constraint;
        this.bound = bound;
    }

    /** The option that refused the pattern. */
    public Constraint constraint() {
        return constraint;
    }

    /**
     * The figure the pattern was held to, in code points: the parser's least length for {@code MIN_LENGTH}, its
     * greatest for {@code MAX_LENGTH}. Every constraint of this version has one; one with none would answer -1.
     */
    public long bound() {
        return bound;
    }

    /**
     * Why the pattern was refused, as in {@code pattern is shorter than the minimum length of 3 in code points}: the
     * message, for a caller that words its own.
     */
    public String description() {
        return getMessage();
    }
}
