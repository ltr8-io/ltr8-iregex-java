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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class Utf8LengthTest {

    /** The first and the last code point of each width, and the surrogates, which make a pair or stand alone. */
    private static final String[] UNITS = {"\0", "\u007F", "\u0080", "\u07FF", "\u0800", "\uFFFF", "\uD800", "\uDBFF",
        "\uDC00", "\uDFFF"};

    /** Every text of up to four of them, against every limit about its length, so that each stops at every place it can. */
    @Test
    void judgesATextByItsBytesOfUtf8() {
        judge("", 4);
    }

    private static void judge(String text, int more) {
        int length = text.codePoints().map(c -> c < 0x80 ? 1 : c < 0x800 ? 2 : c < 0x10000 ? 3 : 4).sum();
        for (int limit = 0; limit <= 14; limit++) {
            assertEquals(length > limit, Utf8Length.isLongerThan(text, limit), length + " more than " + limit);
            assertEquals(length < limit, Utf8Length.isShorterThan(text, limit), length + " fewer than " + limit);
        }
        if (more > 0) {
            for (String unit : UNITS) {
                judge(text + unit, more - 1);
            }
        }
    }
}
