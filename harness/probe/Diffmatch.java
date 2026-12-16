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
import io.ltr8.iregex.*;
import java.util.*;
import java.util.regex.*;

/** Differential matching against java.util.regex, translating per RFC 9485 §5.3/5.4. */
public class Diffmatch {
    static Random r = new Random(42);
    static String[] lits = {"a", "b", "-", "^", "$", ",", "\\.", "\\-", "\\^", "\\[", "\\]", "\\\\", "\\n",
            "\\{", "\\|", "é", "😀"};
    static String[] cats = {"\\p{L}", "\\P{L}", "\\p{Lu}", "\\p{Nd}", "\\P{Nd}", "\\p{C}", "\\P{C}",
            "\\p{So}", "\\p{Zs}", "\\p{P}"};

    static String cls() {
        StringBuilder b = new StringBuilder("[");
        if (r.nextInt(3) == 0) b.append('^');
        if (r.nextInt(5) == 0) b.append('-');
        int n = 1 + r.nextInt(3);
        for (int i = 0; i < n; i++) {
            switch (r.nextInt(4)) {
                case 0 -> b.append("a-c");
                case 1 -> b.append(cats[r.nextInt(cats.length)]);
                case 2 -> b.append(new String[]{"b", "^", "$", ".", "\\-", "\\]", "\\n", "é", "😀", "|", "*"}[r.nextInt(11)]);
                default -> b.append("\\^-a");
            }
        }
        if (r.nextInt(5) == 0) b.append('-');
        return b.append(']').toString();
    }

    static String atom(int d) {
        return switch (r.nextInt(d > 0 ? 6 : 4)) {
            case 0 -> lits[r.nextInt(lits.length)];
            case 1 -> ".";
            case 2 -> cls();
            case 3 -> cats[r.nextInt(cats.length)];
            default -> "(" + re(d - 1) + ")";
        };
    }

    static String quant() {
        return switch (r.nextInt(9)) {
            case 0 -> "*"; case 1 -> "+"; case 2 -> "?";
            case 3 -> "{" + r.nextInt(3) + "}";
            case 4 -> "{" + r.nextInt(3) + ",}";
            case 5 -> { int m = r.nextInt(3); yield "{" + m + "," + (m + r.nextInt(3)) + "}"; }
            default -> "";
        };
    }

    static String re(int d) {
        StringBuilder b = new StringBuilder();
        int br = 1 + (r.nextInt(4) == 0 ? 1 + r.nextInt(2) : 0);
        for (int i = 0; i < br; i++) {
            if (i > 0) b.append('|');
            int p = r.nextInt(4);
            for (int k = 0; k < p; k++) b.append(atom(d)).append(quant());
        }
        return b.toString();
    }

    /** RFC 9485 §5.3: unescaped dots outside classes become [^\n\r]; wrap in \A(?: )\z (§5.4). */
    static String toJava(String p) {
        StringBuilder b = new StringBuilder("\\A(?:");
        boolean inClass = false;
        int[] cp = p.codePoints().toArray();
        for (int i = 0; i < cp.length; i++) {
            int c = cp[i];
            if (c == '\\') { b.appendCodePoint(c).appendCodePoint(cp[++i]); continue; }
            if (!inClass && c == '[') {
                inClass = true; b.append('[');
                if (i + 1 < cp.length && cp[i+1] == '^') { b.append('^'); i++; }
                continue;
            }
            if (inClass && c == ']') { inClass = false; b.append(']'); continue; }
            if (!inClass && c == '.') { b.append("[^\\n\\r]"); continue; }
            if (inClass && c == '^') { b.append("\\^"); continue; }
            if (inClass && (c == '$' || c == '|' || c == '*' || c == '.')) { b.append('\\').appendCodePoint(c); continue; }
            if (!inClass && (c == '$' || c == '^')) { b.append('\\').appendCodePoint(c); continue; }
            b.appendCodePoint(c);
        }
        return b.append(")\\z").toString();
    }

    public static void main(String[] a) {
        String[] inAlpha = {"a", "b", "c", "-", "^", "$", ",", ".", "[", "]", "\\", "\n", "\r", "{", "|", "*", "é", "😀",
                "A", "1", " ", "\u0007"};
        int patterns = 0, comparisons = 0, mism = 0, skipped = 0;
        for (int t = 0; t < 200_000; t++) {
            String p = re(2);
            IRegex ir;
            try { ir = IRegex.parse(p); } catch (IRegexSyntaxException | IRegexLimitException e) { skipped++; continue; }
            Pattern jp;
            try { jp = Pattern.compile(toJava(p)); } catch (PatternSyntaxException e) { skipped++; continue; }
            patterns++;
            for (int k = 0; k < 20; k++) {
                StringBuilder in = new StringBuilder();
                int len = r.nextInt(6);
                for (int j = 0; j < len; j++) in.append(inAlpha[r.nextInt(inAlpha.length)]);
                String s = in.toString();
                boolean x = ir.matches(s), y = jp.matcher(s).matches();
                comparisons++;
                if (x != y) {
                    mism++;
                    if (mism <= 15) System.out.println("MISMATCH " + Grammar.esc(p) + " java " + toJava(p)
                            + " on " + Grammar.esc(s) + ": irex=" + x + " java=" + y);
                }
            }
        }
        System.out.println("patterns " + patterns + ", skipped " + skipped
                + ", comparisons " + comparisons + ", mismatches " + mism);
    }
}
