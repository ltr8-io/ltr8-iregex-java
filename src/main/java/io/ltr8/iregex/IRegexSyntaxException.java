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

import io.ltr8.unicode.units.CodePoints;
import io.ltr8.unicode.units.Quote;
import io.ltr8.unicode.units.Utf16;

/**
 * Thrown by {@link IRegex#parse} and {@link IRegexParser#parse} when a pattern is not an I-Regexp: outside the grammar
 * RFC 9485 defines, or within it and compiling to more than the expansion limit allows or nesting groups deeper than the
 * nesting limit (see {@link IRegex}). {@link IRegex#matches} never throws it, and a pattern refused for its length is an
 * {@link IRegexConstraintException}.
 */
public final class IRegexSyntaxException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** The code points of the pattern before the position that a message shows, of the 40 it shows at most. */
    private static final int BEFORE = 20;

    /** The code points {@link Quote#of(CharSequence)} shows at most. */
    private static final int SHOWN = 40;

    /** The quotation's escape of a backslash: six characters, the backslash and {@code u005C}. */
    private static final String ESCAPED_BACKSLASH = "\\u005C";

    private final String description;
    private final String pattern;
    private final int position;

    IRegexSyntaxException(String description, String pattern, int position) {
        super(description + " (at position " + position + " in " + excerpt(pattern, position) + ")");
        this.description = description;
        this.pattern = pattern;
        this.position = position;
    }

    /**
     * {@link #description()}, then the position and the pattern, as in
     * <code>'&#92;d' is not a valid I-Regexp escape (at position 0 in "&#92;d{4}")</code>. It can be logged whatever the
     * pattern: the pattern is quoted as every {@code ltr8} library quotes text it refused, by ltr8-unicode-units'
     * quotation, in double quotes, each control, separator, invisible character and lone surrogate and {@code "}
     * escaped as <code>&#92;uXXXX</code>, or <code>&#92;u{XXXXX}</code> beyond the Basic Multilingual Plane. A
     * backslash is written as itself, and as <code>&#92;u005C</code> only directly before a {@code u}: RFC 9485 has no
     * <code>&#92;u</code> escape, so a pattern's escapes read as written, and every <code>&#92;u</code> of a message is
     * the quotation's. A pattern of more than 40 code points is shown as the 40 about the position refused, each end
     * cut off marked {@code ...} inside the quotes: a pattern is never secret, and a refusal is read by the text about
     * it. A description writes the pieces of the pattern it quotes alike. The message is for reading;
     * {@link #pattern()} is the pattern exactly as passed.
     */
    @Override
    public String getMessage() {
        return super.getMessage();
    }

    /**
     * Why the pattern was refused, without its position or the pattern, for a caller that words its own message. A
     * fragment of the pattern it quotes is shown as {@link #getMessage()} shows the pattern.
     */
    public String description() {
        return description;
    }

    /** The pattern refused, as passed to the parse. */
    public String pattern() {
        return pattern;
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

    /**
     * The quotation of the 40 code points about {@code position}, {@value #BEFORE} before it where the pattern allows,
     * which {@link Quote#of(CharSequence, int, int)} cuts and marks at the end; a start after the pattern's is marked
     * after the opening quote.
     */
    private static String excerpt(String pattern, int position) {
        int from = Math.max(0, Math.min(position - BEFORE, CodePoints.length(pattern) - SHOWN));
        String quoted = backslashes(Quote.of(pattern, Utf16.index(pattern, from), pattern.length()));
        return from == 0 ? quoted : "\"..." + quoted.substring(1);
    }

    /**
     * {@code quoted}, an output of {@link Quote}, with each escaped backslash written as itself but where a {@code u}
     * follows. Every backslash of such an output begins an escape, so each <code>&#92;u005C</code> in it is one.
     */
    static String backslashes(String quoted) {
        int at = quoted.indexOf(ESCAPED_BACKSLASH);
        if (at < 0) {
            return quoted;
        }
        StringBuilder out = new StringBuilder(quoted.length());
        int from = 0;
        for (; at >= 0; at = quoted.indexOf(ESCAPED_BACKSLASH, from)) {
            out.append(quoted, from, at);
            from = at + ESCAPED_BACKSLASH.length();
            boolean beforeU = from < quoted.length() && quoted.charAt(from) == 'u';
            out.append(beforeU ? ESCAPED_BACKSLASH : "\\");
        }
        return out.append(quoted, from, quoted.length()).toString();
    }
}
