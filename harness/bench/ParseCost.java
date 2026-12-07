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
import io.ltr8.iregex.IRegex;

/**
 * Time to parse patterns whose cost the small-program precomputation could raise: few stopping instructions and many
 * epsilon ones, each closure as long as the program. Median of 7 after 5 warm-up parses. args: variant
 */
public final class ParseCost {

    static int sink;

    public static void main(String[] args) {
        String variant = args[0];
        String jdk = System.getProperty("java.specification.version");
        StringBuilder letters = new StringBuilder();
        for (int i = 0; i < 63; i++) {
            letters.append(i == 0 ? "" : "|").append(Character.toString(0x4E00 + i));
        }
        StringBuilder many = new StringBuilder();
        for (int i = 0; i < 255; i++) {
            many.append(i == 0 ? "" : "|").append(Character.toString(0x4E00 + i));
        }
        String[][] patterns = {
            {"wide255in1024", "(" + many + "|(()?){250})*"},
            {"deep1", "(()?){199999}"},
            {"wide63", "(" + letters + "|(()?){199000})*"},
            {"ident", "[a-z0-9_]{1,32}"},
            {"enum12", "pending|active|suspended|closed|archived|deleted|draft|review|approved|rejected|expired|unknown"},
            {"limit", "a[a-z]{0,99999}"},
        };
        for (String[] p : patterns) {
            long[] ns = new long[12];
            for (int i = 0; i < ns.length; i++) {
                long t0 = System.nanoTime();
                IRegex r = IRegex.parse(p[1]);
                ns[i] = System.nanoTime() - t0;
                sink += r.matches("") ? 1 : 0;
            }
            long[] tail = java.util.Arrays.copyOfRange(ns, 5, 12);
            java.util.Arrays.sort(tail);
            System.out.printf("%s,%s,parse,%s,%.3f ms%n", variant, jdk, p[0], tail[3] / 1e6);
        }
        System.err.println(sink);
    }

    private ParseCost() {
    }
}
