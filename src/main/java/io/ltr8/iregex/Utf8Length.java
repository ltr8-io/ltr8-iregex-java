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
 * The length of a text in UTF-8, in bytes, against a limit. A {@code char} is one byte to three: a surrogate pair is
 * four, and a lone surrogate, which UTF-8 does not have, counts as three. So each is counted as one and has at most two
 * more, and a check stops as soon as the {@code char}s left can change nothing either way: at once, for most texts.
 */
final class Utf8Length {

    private Utf8Length() {
    }

    /** Whether {@code text} is more than {@code maxBytes} bytes of UTF-8. */
    static boolean isLongerThan(CharSequence text, int maxBytes) {
        int length = text.length();
        int spare = maxBytes - length;
        for (int i = 0; spare >= 0 && spare < 2L * (length - i); i++) {
            char c = text.charAt(i);
            if (c >= 0x800) {
                spare -= 2;
                if (isPair(text, i)) {
                    i++;
                }
            } else if (c >= 0x80) {
                spare--;
            }
        }
        return spare < 0;
    }

    /** Whether {@code text} is fewer than {@code minBytes} bytes of UTF-8. */
    static boolean isShorterThan(CharSequence text, int minBytes) {
        int length = text.length();
        int missing = minBytes - length;
        for (int i = 0; missing > 0 && missing <= 2L * (length - i); i++) {
            char c = text.charAt(i);
            if (c >= 0x800) {
                missing -= 2;
                if (isPair(text, i)) {
                    i++;
                }
            } else if (c >= 0x80) {
                missing--;
            }
        }
        return missing > 0;
    }

    /** Whether a surrogate pair starts at {@code i}: four bytes, of two {@code char}s and two more. */
    private static boolean isPair(CharSequence text, int i) {
        return Character.isHighSurrogate(text.charAt(i)) && i + 1 < text.length()
                && Character.isLowSurrogate(text.charAt(i + 1));
    }
}
