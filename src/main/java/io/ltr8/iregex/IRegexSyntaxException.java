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
 * Thrown by {@link IRegex#parse} and {@link IRegexParser#parse} when a pattern is not an I-Regexp: outside the grammar
 * RFC 9485 defines, or within it and compiling to more than the expansion limit allows or nesting groups deeper than the
 * nesting limit (see {@link IRegex}). {@link IRegex#matches} never throws it, and a pattern refused for its length is an
 * {@link IRegexConstraintException}.
 *
 * <p>It holds nothing of the pattern, and has no cause, so it is safe to log whatever the pattern holds. A caller that
 * shows the pattern with the refusal quotes it itself, with {@code io.ltr8.unicode.units.Quote}.
 */
public final class IRegexSyntaxException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String description;
    private final int position;

    IRegexSyntaxException(String description, int position) {
        super(description + " (at position " + position + ")");
        this.description = description;
        this.position = position;
    }

    /**
     * {@link #description()}, then the position, as in
     * {@code invalid I-Regexp escape (at position 0)}.
     */
    @Override
    public String getMessage() {
        return super.getMessage();
    }

    /**
     * Why the pattern was refused, without its position, for a caller that words its own message: the kind of fault,
     * naming no character of the pattern.
     */
    public String description() {
        return description;
    }

    /**
     * The index, counted in code points from 0, of the first code point of the construct refused: the {@code \} of
     * an escape, the {@code [} of a class, the {@code (} of a group, the first character of a class range, the
     * quantifier of a piece, or the character the grammar admits nowhere. A construct cut short by the end of the
     * pattern is reported at its start, never at the end.
     */
    public int position() {
        return position;
    }
}
