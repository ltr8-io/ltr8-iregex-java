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
 * Every refusal of a pattern by {@link IRegex#parse} and {@link IRegexParser#parse}, of one of three kinds, each
 * asking its receiver for a different remedy:
 * <ul>
 * <li>{@link IRegexSyntaxException}: the pattern is no I-Regexp, and its text must change;</li>
 * <li>{@link IRegexConstraintException}: the pattern is shorter or longer than an option of the parser admits, and
 * the option can be moved;</li>
 * <li>{@link IRegexLimitException}: the pattern passes a limit of this library's that no option moves, and needs
 * another reader.</li>
 * </ul>
 * A caller catches this and switches over it, with no {@code default}, or catches {@link IllegalArgumentException}.
 * A minor version may add a kind, which a switch checked for completeness then fails to compile against: a new kind
 * is a change a caller sees. {@link IRegex#matches} throws none of them.
 *
 * <p>A refusal holds nothing of the pattern, and has no cause, so it is safe to log whatever the pattern holds. A
 * caller that shows the pattern with the refusal quotes it itself, with {@code io.ltr8.unicode.units.Quote}.
 * Refusals are not meant to be serialized; no serialized form is kept between versions.
 */
public sealed abstract class IRegexParserException extends IllegalArgumentException
        permits IRegexSyntaxException, IRegexConstraintException, IRegexLimitException {

    IRegexParserException(String message) {
        super(message);
    }
}
