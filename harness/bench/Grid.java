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

import java.util.ArrayList;
import java.util.List;

/** The patterns and inputs measured. */
final class Grid {

    record Cell(String pattern, String kind, int length, IRegex regex, String input) {
        String key() {
            return pattern + "," + kind + "," + length;
        }
    }

    static final String[][] PATTERNS = {
        {"lit", "abc", "abc"},
        {"ident", "[a-z0-9_]{1,32}", "abc_09xy"},
        {"date", "[0-9]{4}-[0-9]{2}-[0-9]{2}", "2026-12-07"},
        {"enum12", "pending|active|suspended|closed|archived|deleted|draft|review|approved|rejected|expired|unknown",
            "archived"},
        {"cat", "\\p{Lu}\\p{Ll}+", null},
        {"mid", "[a-z0-9_]{1,1500}", "abc_09xy"},
        {"limit", "a[a-z]{0,99999}", "a"},
    };

    static final int[] LENGTHS = {0, 8, 64, 4096};

    static String ok(String name, String cycle, int length) {
        if (cycle == null) {
            return length == 0 ? "" : "A" + "b".repeat(length - 1);
        }
        StringBuilder b = new StringBuilder();
        while (b.length() < length) {
            b.append(cycle);
        }
        return b.substring(0, length);
    }

    static List<Cell> cells() {
        List<Cell> cells = new ArrayList<>();
        for (String[] p : PATTERNS) {
            IRegex regex = IRegex.parse(p[1]);
            for (int length : LENGTHS) {
                String ok = ok(p[0], p[2], length);
                cells.add(new Cell(p[0], "ok", length, regex, ok));
                if (length > 0) {
                    cells.add(new Cell(p[0], "bad", length, regex, "#" + ok.substring(1)));
                }
            }
        }
        return cells;
    }

    /** Cells whose single call takes long enough to be dominated by matching, not allocation. */
    static boolean slow(Cell c) {
        return c.pattern().equals("limit") && c.kind().equals("ok") && c.length() >= 64;
    }

    private Grid() {
    }
}
