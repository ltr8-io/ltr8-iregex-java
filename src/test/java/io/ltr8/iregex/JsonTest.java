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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The conformance suite's JSON reader takes RFC 8259's grammar exactly: a reader laxer than the suite's files are
 * would pass a file the suite's checker refuses, and the reader is a test only while it refuses what is not JSON.
 */
class JsonTest {

    @Test
    void eachKindOfValueIsDecoded() {
        Object value = Json.parse(" {\"a\": [1, -0, 2.5, 1e2, true, false, null, \"x\"], \"b\": {}, \"c\": []}\n");
        Map<?, ?> object = assertInstanceOf(Map.class, value);
        assertEquals(List.of("a", "b", "c"), List.copyOf(object.keySet()));
        List<?> a = assertInstanceOf(List.class, object.get("a"));
        assertEquals(BigInteger.ONE, a.get(0));
        assertEquals(BigInteger.ZERO, a.get(1));
        assertEquals(new BigDecimal("2.5"), a.get(2));
        assertEquals(new BigDecimal("1e2"), a.get(3));
        assertEquals(Boolean.TRUE, a.get(4));
        assertEquals(Boolean.FALSE, a.get(5));
        assertSame(Json.NULL, a.get(6));
        assertEquals("x", a.get(7));
        assertEquals(Map.of(), object.get("b"));
        assertEquals(List.of(), object.get("c"));
    }

    @Test
    void anIntegerIsExactAtAnySize() {
        assertEquals(new BigInteger("-1180591620717411303424"), Json.parse("-1180591620717411303424"));
    }

    @Test
    void everyEscapeIsDecoded() {
        assertEquals("\"\\/\b\f\n\r\t\u0000\u00E9\u2028", Json.parse("\"\\\"\\\\\\/\\b\\f\\n\\r\\t\\u0000\\u00e9\\u2028\""));
        assertEquals("\uD83D\uDE00", Json.parse("\"\\ud83d\\uDE00\""));
    }

    @Test
    void aLoneSurrogateEscapeIsKeptForTheCallerToJudge() {
        assertEquals("a\uD800", Json.parse("\"a\\ud800\""));
        assertEquals("\uDC00\uD800", Json.parse("\"\\udc00\\ud800\""));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "", " ", "{", "}", "[", "[1,]", "[,1]", "{\"a\":1,}", "{,}", "{\"a\" 1}", "{\"a\":}", "{a:1}", "{'a':1}",
        "{\"a\":1}}", "[1 2]", "1 2", "[1]x", "01", "-01", "1.", ".5", "+1", "-", "1e", "1e+", "0x10", "1_000",
        "NaN", "Infinity", "-Infinity", "tru", "nul", "True", "NULL", "\"abc", "\"\\x\"", "\"\\u12\"", "\"\\u12G4\"",
        "\"\\U0041\"", "\"\\\"", "'a'", "// c\n1", "/* c */ 1", "[1] // c", "\uFEFF{}", "\u00A0{}", "{}\u000B",
        "\"a\tb\"", "\"a\nb\"", "\"a\u0001b\"", "\"\\u\uFF11\uFF12\uFF13\uFF14\"", "[1,\uFFFF]",
        "{\"a\":1,\"a\":2}", "{\"a\":1,\"b\":{\"c\":2,\"c\":3}}"})
    void whatIsNotJsonIsRefused(String text) {
        assertThrows(IllegalArgumentException.class, () -> Json.parse(text));
    }

    @Test
    void aRefusalNamesTheLineAndColumn() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Json.parse("{\n  \"a\": 01}"));
        assertEquals("a number with a leading zero, at line 2, column 9", e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> Json.parse("{\"a\": 1,\n\"a\": 2}"));
        assertEquals("the member \"a\" appears twice in one object, at line 2, column 1", e.getMessage());
    }

    @Test
    void nestingFarPastAnySuiteFileIsRefusedWithoutOverflowingTheStack() {
        assertEquals(List.of(List.of()), Json.parse("[[]]"));
        Json.parse("[".repeat(512) + "]".repeat(512));
        String deep = "[".repeat(100_000) + "]".repeat(100_000);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Json.parse(deep));
        assertTrue(e.getMessage().startsWith("arrays and objects nested more than 512 deep"), e.getMessage());
        String objects = "{\"a\":".repeat(100_000) + "1" + "}".repeat(100_000);
        assertThrows(IllegalArgumentException.class, () -> Json.parse(objects));
    }

    /**
     * Each file of the suite, read and written back the way the suite's tools write it, is its own text with the
     * whitespace between tokens left out: every string and number came through whole.
     */
    @Test
    void everySuiteFileReadsBackToItsOwnText() throws IOException {
        for (Path path : ConformanceSuiteTest.suiteFiles(ConformanceSuiteTest.casesDirectory())) {
            String text = Files.readString(path, StandardCharsets.UTF_8);
            StringBuilder written = new StringBuilder();
            write(Json.parse(text), written);
            String expected = withoutWhitespace(text);
            String actual = written.toString();
            if (!expected.equals(actual)) {
                int at = 0;
                while (at < Math.min(expected.length(), actual.length()) && expected.charAt(at) == actual.charAt(at)) {
                    at++;
                }
                throw new AssertionError(path.getFileName() + " reads back differently from character " + at + ": "
                        + expected.substring(at, Math.min(expected.length(), at + 60)) + " | "
                        + actual.substring(at, Math.min(actual.length(), at + 60)));
            }
        }
    }

    /** {@code text} with every space and line feed outside a string removed: the suite's files have no other. */
    private static String withoutWhitespace(String text) {
        StringBuilder out = new StringBuilder();
        boolean inString = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inString) {
                out.append(c);
                if (c == '\\') {
                    out.append(text.charAt(++i));
                } else if (c == '"') {
                    inString = false;
                }
            } else if (c != ' ' && c != '\n') {
                out.append(c);
                inString = c == '"';
            }
        }
        return out.toString();
    }

    /** The suite's tools write a character outside printable ASCII as a lower-case {@code \}{@code u} escape. */
    private static void write(Object value, StringBuilder out) {
        if (value instanceof Map<?, ?> object) {
            out.append('{');
            String separator = "";
            for (Map.Entry<?, ?> member : object.entrySet()) {
                out.append(separator);
                write(member.getKey(), out);
                out.append(':');
                write(member.getValue(), out);
                separator = ",";
            }
            out.append('}');
        } else if (value instanceof List<?> list) {
            out.append('[');
            String separator = "";
            for (Object element : list) {
                out.append(separator);
                write(element, out);
                separator = ",";
            }
            out.append(']');
        } else if (value instanceof String s) {
            out.append('"');
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                switch (c) {
                    case '"' -> out.append("\\\"");
                    case '\\' -> out.append("\\\\");
                    case '\n' -> out.append("\\n");
                    case '\r' -> out.append("\\r");
                    case '\t' -> out.append("\\t");
                    case '\b' -> out.append("\\b");
                    case '\f' -> out.append("\\f");
                    default -> out.append(c >= 0x20 && c <= 0x7E ? String.valueOf(c) : String.format("\\u%04x", (int) c));
                }
            }
            out.append('"');
        } else {
            out.append(value);
        }
    }
}
