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

/** An independent recognizer of RFC 9485's ABNF (set-of-end-positions, so ambiguity is harmless), compared with IRegex. */
public class Abnf {
    final int[] s;
    Abnf(String p) { s = p.codePoints().toArray(); }

    boolean at(int i, int c) { return i < s.length && s[i] == c; }

    Set<Integer> iregexp(int i) {
        Set<Integer> out = new HashSet<>(branch(i));
        Deque<Integer> work = new ArrayDeque<>(out);
        while (!work.isEmpty()) {
            int j = work.pop();
            if (at(j, '|')) for (int k : branch(j + 1)) if (out.add(k)) work.push(k);
        }
        return out;
    }

    Set<Integer> branch(int i) {
        Set<Integer> out = new HashSet<>();
        out.add(i);
        Deque<Integer> work = new ArrayDeque<>(out);
        while (!work.isEmpty()) {
            int j = work.pop();
            for (int k : piece(j)) if (out.add(k)) work.push(k);
        }
        return out;
    }

    Set<Integer> piece(int i) {
        Set<Integer> out = new HashSet<>();
        for (int j : atom(i)) { out.add(j); out.addAll(quantifier(j)); }
        return out;
    }

    Set<Integer> quantifier(int i) {
        Set<Integer> out = new HashSet<>();
        if (at(i, '*') || at(i, '+') || at(i, '?')) out.add(i + 1);
        if (at(i, '{')) {
            int j = i + 1;
            int d = j; while (d < s.length && s[d] >= '0' && s[d] <= '9') d++;
            if (d > j) {
                if (at(d, '}')) out.add(d + 1);
                if (at(d, ',')) {
                    int e = d + 1;
                    if (at(e, '}')) out.add(e + 1);
                    int f = e; while (f < s.length && s[f] >= '0' && s[f] <= '9') f++;
                    if (f > e && at(f, '}')) out.add(f + 1);
                }
            }
        }
        return out;
    }

    static boolean normalChar(int c) {
        return c <= 0x27 || c == ',' || c == '-' || (c >= 0x2F && c <= 0x3E) || (c >= 0x40 && c <= 0x5A)
                || (c >= 0x5E && c <= 0x7A) || (c >= 0x7E && c <= 0xD7FF) || (c >= 0xE000 && c <= 0x10FFFF);
    }

    static boolean ccRaw(int c) {
        return c <= 0x2C || (c >= 0x2E && c <= 0x5A) || (c >= 0x5E && c <= 0xD7FF) || (c >= 0xE000 && c <= 0x10FFFF);
    }

    Set<Integer> atom(int i) {
        Set<Integer> out = new HashSet<>();
        if (i >= s.length) return out;
        if (normalChar(s[i])) out.add(i + 1);
        out.addAll(charClass(i));
        if (at(i, '(')) for (int j : iregexp(i + 1)) if (at(j, ')')) out.add(j + 1);
        return out;
    }

    Set<Integer> charClass(int i) {
        Set<Integer> out = new HashSet<>();
        if (at(i, '.')) out.add(i + 1);
        out.addAll(singleCharEsc(i));
        out.addAll(charClassEsc(i));
        out.addAll(charClassExpr(i));
        return out;
    }

    Set<Integer> singleCharEsc(int i) {
        Set<Integer> out = new HashSet<>();
        if (at(i, '\\') && i + 1 < s.length) {
            int c = s[i + 1];
            if ((c >= 0x28 && c <= 0x2B) || c == '-' || c == '.' || c == '?' || (c >= 0x5B && c <= 0x5E) || c == 'n'
                    || c == 'r' || c == 't' || (c >= 0x7B && c <= 0x7D)) out.add(i + 2);
        }
        return out;
    }

    static final Set<String> CATS = Set.of("L", "Ll", "Lm", "Lo", "Lt", "Lu", "M", "Mc", "Me", "Mn", "N", "Nd", "Nl", "No",
            "P", "Pc", "Pd", "Pe", "Pf", "Pi", "Po", "Ps", "Z", "Zl", "Zp", "Zs", "S", "Sc", "Sk", "Sm", "So",
            "C", "Cc", "Cf",
            "Cn", "Co");

    Set<Integer> charClassEsc(int i) {
        Set<Integer> out = new HashSet<>();
        if (at(i, '\\') && (at(i + 1, 'p') || at(i + 1, 'P')) && at(i + 2, '{')) {
            for (int len = 1; len <= 2; len++) {
                if (i + 3 + len < s.length + 0 && at(i + 3 + len, '}')) {
                    String name = new String(s, i + 3, len);
                    if (CATS.contains(name)) out.add(i + 4 + len);
                }
            }
        }
        return out;
    }

    Set<Integer> ccChar(int i) {
        Set<Integer> out = new HashSet<>(singleCharEsc(i));
        if (i < s.length && ccRaw(s[i])) out.add(i + 1);
        return out;
    }

    Set<Integer> cce1(int i) {
        Set<Integer> out = new HashSet<>();
        for (int j : ccChar(i)) {
            out.add(j);
            if (at(j, '-')) out.addAll(ccChar(j + 1));
        }
        out.addAll(charClassEsc(i));
        return out;
    }

    Set<Integer> charClassExpr(int i) {
        Set<Integer> out = new HashSet<>();
        if (!at(i, '[')) return out;
        for (int neg = 0; neg <= 1; neg++) {
            int j = i + 1;
            if (neg == 1) { if (!at(j, '^')) continue; j++; }
            Set<Integer> first = new HashSet<>(cce1(j));
            if (at(j, '-')) first.add(j + 1);
            Set<Integer> all = new HashSet<>(first);
            Deque<Integer> work = new ArrayDeque<>(first);
            while (!work.isEmpty()) { int k = work.pop(); for (int m : cce1(k)) if (all.add(m)) work.push(m); }
            Set<Integer> ends = new HashSet<>(all);
            for (int k : all) if (at(k, '-')) ends.add(k + 1);
            for (int k : ends) if (at(k, ']')) {
                if (neg == 0 && k == i + 2 && s[i + 1] == '^') continue; // the RFC's [^] restriction
                out.add(k + 1);
            }
        }
        return out;
    }

    static boolean abnf(String p) { return new Abnf(p).iregexp(0).contains(p.codePoints().toArray().length); }

    static String lib(String p) {
        try { IRegex.parse(p); return "accept"; }
        catch (IRegexSyntaxException e) {
            String d = e.description();
            if (d.contains("out of order") || d.contains("too many states") || d.contains("too large")) return "semantic";
            return "refuse";
        } catch (Throwable t) { return "THREW " + t; }
    }

    static int compared = 0, disagree = 0, semantic = 0;
    static void check(String p) {
        compared++;
        boolean g = abnf(p);
        String l = lib(p);
        // Out of order or too large: refused by a rule the ABNF does not state, whatever the ABNF says of the rest.
        if (l.equals("semantic")) {
            semantic++;
            return;
        }
        if (l.startsWith("THREW") || g != l.equals("accept")) {
            disagree++;
            if (disagree <= 40) System.out.println("DISAGREE " + Grammar.esc(p) + " abnf=" + g + " lib=" + l);
        }
    }

    public static void main(String[] a) {
        String[] alpha = {"a", "-", "^", "[", "]", "(", ")", "{", "}", "|", "*", "+", "?", ".", "\\", "1", ",", "p",
                "{L}", "n"};
        // exhaustive to length 5
        int n = alpha.length;
        for (int len = 0; len <= 5; len++) {
            int[] idx = new int[len];
            while (true) {
                StringBuilder b = new StringBuilder();
                for (int k : idx) b.append(alpha[k]);
                check(b.toString());
                int k = len - 1;
                while (k >= 0 && ++idx[k] == n) { idx[k] = 0; k--; }
                if (k < 0) break;
            }
        }
        Random r = new Random(1);
        String[] alpha2 = {"a", "-", "^", "[", "]", "(", ")", "{", "}", "|", "*", "+", "?", ".", "\\",
                "0", "2", ",", "p", "P",
                "{", "L", "u", "C", "s", "n", "t", "\\-", "\\p{L}", "[a-z]", "😀", "é", "$"};
        for (int i = 0; i < 2_000_000; i++) {
            int len = 1 + r.nextInt(12);
            StringBuilder b = new StringBuilder();
            for (int k = 0; k < len; k++) b.append(alpha2[r.nextInt(alpha2.length)]);
            check(b.toString());
        }
        System.out.println("compared " + compared + ", semantic refusals " + semantic + ", disagreements " + disagree);
    }
}
