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
import io.ltr8.unicode.units.CodePoints;

import java.util.Objects;
import java.util.function.IntUnaryOperator;

/**
 * Parses patterns as {@link IRegex#parse(String)} does, with options of the caller's for its defaults: from
 * {@link IRegex#parser()}. It is made once and parses any number of patterns. Immutable, and safe to share between
 * threads, provided its category source is.
 */
public final class IRegexParser {

    private static final int DEFAULT_MAX_LENGTH = 1_024;
    private static final int GREATEST_MAX_LENGTH = 8_192;

    private final int minLength;
    private final int maxLength;
    private final IntUnaryOperator generalCategory;

    private IRegexParser(Builder builder) {
        this.minLength = builder.minLength;
        this.maxLength = builder.maxLength;
        this.generalCategory = builder.generalCategory;
    }

    /**
     * Parses {@code pattern} as an I-Regexp. Its length, in code points, is judged first, before the grammar is. The
     * {@link IRegex} is equal to one of the same pattern and the same category source, whatever the lengths each was
     * parsed under.
     *
     * @throws IRegexConstraintException if {@code pattern} is shorter or longer than this parser admits
     * @throws IRegexSyntaxException if {@code pattern} is not an I-Regexp
     * @throws IRegexLimitException if {@code pattern} passes the expansion or the nesting limit, or a quantifier's
     *         count passes its own
     * @throws NullPointerException if {@code pattern} is null
     */
    public IRegex parse(String pattern) {
        Objects.requireNonNull(pattern, "pattern");
        if (CodePoints.isShorterThan(pattern, minLength)) {
            throw new IRegexConstraintException(Constraint.MIN_LENGTH, minLength,
                    "pattern is shorter than the minimum length of " + minLength + " in code points");
        }
        if (CodePoints.isLongerThan(pattern, maxLength)) {
            throw new IRegexConstraintException(Constraint.MAX_LENGTH, maxLength,
                    "pattern is longer than the maximum length of " + maxLength + " in code points");
        }
        return IRegex.compile(pattern, generalCategory);
    }

    /**
     * The options of an {@link IRegexParser}, each at its default until set: from {@link IRegex#parser()}. A length
     * is the pattern's in code points, a lone surrogate one. A limit of n code points is answered from the pattern's
     * length in UTF-16 units wherever that settles it, and otherwise from at most 2n of them.
     */
    public static final class Builder {

        private int minLength = 0;
        private int maxLength = DEFAULT_MAX_LENGTH;
        private IntUnaryOperator generalCategory = IRegex.JDK_CATEGORIES;

        Builder() {
        }

        /** The least length of a pattern: 0 or more, and 0, which is every length, by default. */
        public Builder minLength(int minLength) {
            this.minLength = minLength;
            return this;
        }

        /** The greatest length of a pattern: 1 to 8,192, and 1,024 by default. No value lifts the bound. */
        public Builder maxLength(int maxLength) {
            this.maxLength = maxLength;
            return this;
        }

        /**
         * The source of general categories that judges {@code \p{..}} and {@code \P{..}}, as
         * {@link IRegex#parse(String, IntUnaryOperator)} takes it, and the running JDK's by default.
         *
         * @throws NullPointerException if {@code generalCategory} is null
         */
        public Builder generalCategory(IntUnaryOperator generalCategory) {
            this.generalCategory = Objects.requireNonNull(generalCategory, "generalCategory");
            return this;
        }

        /**
         * The parser of these options.
         *
         * @throws IllegalArgumentException if {@code minLength} is below 0, {@code maxLength} is below 1 or above
         *         8,192, or {@code minLength} is above {@code maxLength}, set or by default
         */
        public IRegexParser build() {
            if (minLength < 0) {
                throw new IllegalArgumentException("minLength is " + minLength + ", and is 0 or more");
            }
            if (maxLength < 1 || maxLength > GREATEST_MAX_LENGTH) {
                throw new IllegalArgumentException("maxLength is " + maxLength + ", and is from 1 to "
                        + GREATEST_MAX_LENGTH);
            }
            if (minLength > maxLength) {
                throw new IllegalArgumentException("minLength is " + minLength + ", above the maxLength of "
                        + maxLength);
            }
            return new IRegexParser(this);
        }
    }
}
