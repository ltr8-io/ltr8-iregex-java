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

public class Grammar {
    static int fails = 0;

    static void acc(String p, boolean expected) {
        String got;
        boolean ok;
        try {
            IRegex.parse(p);
            ok = true;
            got = "accepted";
        } catch (IRegexSyntaxException e) {
            ok = false;
            got = "refused: " + e.getMessage();
        } catch (Throwable t) {
            ok = false;
            got = "THREW " + t;
        }
        String flag = ok == expected ? "  ok " : "**MISMATCH** ";
        if (ok != expected) fails++;
        System.out.println(flag + esc(p) + " -> " + got
                + (ok == expected ? "" : " (expected " + (expected ? "accept" : "refuse") + ")"));
    }

    static void m(String p, String in, boolean expected) {
        boolean got = IRegex.parse(p).matches(in);
        if (got != expected) fails++;
        System.out.println((got == expected ? "  ok " : "**MISMATCH** ") + esc(p) + " ~ " + esc(in) + " = " + got);
    }

    static String esc(String s) {
        StringBuilder b = new StringBuilder("\"");
        s.codePoints().forEach(c -> {
            if (c < 0x20 || c > 0x7e) b.append(String.format("\\u{%X}", c)); else b.appendCodePoint(c);
        });
        return b.append('"').toString();
    }

    public static void main(String[] a) {
        System.out.println("== SingleCharEsc: every printable ASCII after a backslash, outside and inside a class");
        String allowed = "()*+-.?[\\]^nrt{|}";
        for (int c = 0x20; c < 0x7f; c++) {
            boolean exp = allowed.indexOf(c) >= 0 || c == 'p' && false;
            if (c == 'p' || c == 'P') continue;
            String p = "\\" + (char) c;
            boolean out, in;
            try { IRegex.parse(p); out = true; } catch (IRegexSyntaxException e) { out = false; }
            try { IRegex.parse("[" + p + "]"); in = true; } catch (IRegexSyntaxException e) { in = false; }
            if (out != exp || in != exp) { fails++; System.out.println("**MISMATCH** " + p + " out=" + out + " in=" + in); }
        }
        System.out.println("  (escape sweep done)");

        System.out.println("== unescaped characters outside a class (NormalChar)");
        for (int c = 0x20; c < 0x7f; c++) {
            boolean exp = "()*+.?[\\]{|}".indexOf(c) < 0;
            boolean got;
            String p = "x" + (char) c;
            if (c == '.' || c == '|') exp = true; // no NormalChar, and valid after x by productions of their own
            try { IRegex.parse(p); got = true; } catch (IRegexSyntaxException e) { got = false; }
            // quantifier chars after x are a quantifier: judge them alone instead
            if ("*+?{".indexOf(c) >= 0) {
                try { IRegex.parse(String.valueOf((char) c)); got = true; } catch (IRegexSyntaxException e) { got = false; }
            }
            if (")".indexOf(c) >= 0) {
                try { IRegex.parse(")"); got = true; } catch (IRegexSyntaxException e) { got = false; }
            }
            if (got != exp) { fails++; System.out.println("**MISMATCH** NormalChar " + (char) c + " got=" + got); }
        }
        System.out.println("  (NormalChar sweep done)");
        System.out.println("== unescaped characters inside a class (CCchar)");
        for (int c = 0x20; c < 0x7f; c++) {
            boolean exp = "-[\\]".indexOf(c) < 0;
            boolean got;
            String p = "[a" + (char) c + "b]";
            try { IRegex.parse(p); got = true; } catch (IRegexSyntaxException e) { got = false; }
            if (c == '-') exp = true; // a-b range
            if (got != exp) { fails++; System.out.println("**MISMATCH** CCchar " + (char) c + " got=" + got); }
        }
        System.out.println("  (CCchar sweep done)");

        System.out.println("== '-' at each position of a class");
        acc("[-]", true);
        acc("[--]", true);       // "-" then trailing "-"
        acc("[---]", false);
        acc("[-a]", true);
        acc("[a-]", true);
        acc("[-a-]", true);
        acc("[^-]", true);
        acc("[^--]", true);
        acc("[^-a]", true);
        acc("[a-b-]", true);
        acc("[a-b-c]", false);
        acc("[a--]", false);
        acc("[--a]", false);
        acc("[!--]", false);
        acc("[a-\\-]", false); // a range out of order: '-' is before 'a'
        acc("[\\--a]", true);
        acc("[a\\-z]", true);
        acc("[\\p{L}-]", true);
        acc("[\\p{L}-a]", false);
        acc("[a-\\p{L}]", false);
        acc("[-\\p{L}]", true);
        acc("[a-b-\\p{L}]", false);
        acc("[a-b\\p{L}-]", true);
        acc("[^]", false);
        acc("[^^]", true);
        acc("[^^-^]", true);
        acc("[]a]", false);
        acc("[^]a]", false);
        acc("[a-z-]", true);
        acc("[a^]", true);
        acc("[^a-z]", true);
        acc("[z-a]", false); // admitted by the ABNF; refused as XML Schema requires a range in order
        acc("[.]", true);
        acc("[*+?(){}|]", true);
        acc("[\\n-\\r]", true);
        acc("[\uD7FF-\uE000]", true);
        acc("[😀-🙏]", true);

        System.out.println("== empty alternatives and groups");
        acc("", true); acc("|", true); acc("a|", true); acc("|a", true); acc("()", true); acc("(|)", true);
        acc("()*", true); acc("()+", true); acc("(){3}", true); acc("((()))", true); acc("a||b", true);
        System.out.println("== quantifiers");
        acc("a{0}", true); acc("a{0,}", true); acc("a{0,0}", true); acc("a{007}", true); acc("a{1,2}", true);
        acc("a{2,1}", false); // admitted by the ABNF; refused as XML Schema requires a quantity in order
        acc("a{,1}", false); acc("a{1,2,3}", false); acc("a{ 1}", false); acc("a{1 }", false); acc("a{}", false);
        acc("a**", false); acc("a+?", false); acc("a??", false); acc("a{1}{2}", false); acc("a*{2}", false);
        acc("(a*)*", true); acc("(a*)+", true); acc("((a*)*)*", true);
        acc("{1}", false); acc("a|*", false); acc("(*)", false); acc("a{1", false);
        acc("a{١}", false); // Arabic-Indic digit
        System.out.println("== other");
        acc("}", false); acc("]", false); acc("a}", false); acc("a]", false); acc("{", false); acc("a{", false);
        acc("$", true); acc("^", true); acc("/", true); acc("\\/", false); acc("\\$", false); acc("#", true);
        acc("\\u0041", false); acc("\\x41", false); acc("\\0", false); acc("\\a", false); acc("\\e", false);
        acc("\\f", false); acc("\\v", false);
        acc("\\p{L}", true); acc("\\p{Lu}", true); acc("\\p{Cs}", false); acc("\\p{LC}", false); acc("\\p{L&}", false);
        acc("\\p{IsL}", false); acc("\\p{Greek}", false); acc("\\p{l}", false); acc("\\p{ L}", false); acc("\\p{}", false);
        acc("\\p{Lu", false); acc("\\p", false); acc("\\P", false); acc("\\pL", false); acc("\\p{L}}", false);
        acc("[\\p{L}]", true); acc("[\\P{L}]", true); acc("[^\\P{L}]", true);
        acc("😀{2}", true);
        acc("\uFFFF", true); acc("\u0000", true); acc("[\u0000]", true);
        acc("\\p{Lx}", false);
        String[] cats = {"L","Ll","Lm","Lo","Lt","Lu","M","Mc","Me","Mn","N","Nd","Nl","No",
                "P","Pc","Pd","Pe","Pf","Pi","Po","Ps",
                "Z","Zl","Zp","Zs","S","Sc","Sk","Sm","So","C","Cc","Cf","Cn","Co"};
        for (String c : cats) acc("\\p{" + c + "}\\P{" + c + "}[\\p{" + c + "}\\P{" + c + "}]", true);
        // every two-letter name not in the RFC is refused
        int okNames = 0;
        for (char x : "LMNPZSC".toCharArray()) for (char y = 'a'; y <= 'z'; y++) {
            String name = "" + x + y;
            boolean exp = java.util.Arrays.asList(cats).contains(name);
            boolean got;
            try { IRegex.parse("\\p{" + name + "}"); got = true; } catch (IRegexSyntaxException e) { got = false; }
            if (got != exp) { fails++; System.out.println("**MISMATCH** category " + name); } else okNames++;
        }
        System.out.println("  category names sweep, " + okNames + " agree");

        System.out.println("== matching");
        m(".", "😀", true); m("..", "😀", false);
        m("[^a]", "😀", true); m("\\P{L}", "😀", true); m("\\P{C}", "😀", true);
        m("\\p{C}", "\uDB80\uDC00", true); // U+F0000 private use plane 15
        m("\\p{Co}", "\uDB80\uDC00", true);
        m("\\p{Cn}", "\uD83F\uDFFF", true); // U+1FFFF noncharacter, unassigned
        m(".", "\u2028", true); m(".", "\u0085", true); m(".", "\n", false); m(".", "\r", false);
        m("[^a]", "\n", true);
        m("(a*)*", "", true); m("(a*)*", "aaa", true); m("(a*)*b", "aaab", true); m("(a*)*", "b", false);
        m("(a{0})*", "", true); m("(a{0})*", "a", false); m("(a{0})+", "", true);
        m("(a|)*", "aa", true); m("(|a)+", "aa", true); m("()", "", true); m("()", "a", false);
        m("(a?){3}", "", true); m("(a?){3}", "aaa", true); m("(a?){3}", "aaaa", false);
        m("(a{2}){2,3}", "aaaaaa", true); m("(a{2}){2,3}", "aaaaa", false);
        m("a{2,}", "a", false); m("a{0}", "", true); m("a{0}", "a", false);
        m("[a-c-]", "-", true); m("[--]", "-", true); m("[-]", "-", true); m("[^-]", "-", false);
        m("[^-]", "a", true);
        m("[\\^]", "^", true); m("[^^]", "^", false); m("[a^]", "^", true);
        m("a|b|", "", true); m("|", "", true); m("|", "a", false);
        m("(ab|a)(bc|c)", "abc", true);
        m("\\p{L}", "ǅ", true); m("\\p{Lt}", "ǅ", true); m("\\p{Lu}", "ǅ", false);
        m("[\\p{Lu}-]", "-", true);
        m("[^\\p{L}\\p{N}]", "a", false); m("[^\\p{L}\\p{N}]", "!", true);
        m("[^\\P{L}]", "a", true); m("[^\\P{L}]", "1", false);
        m("\\.", ".", true); m("\\.", "a", false);
        m("a{1,100000}", "a".repeat(100000), true);
        m("[😀-🙏]", "😃", true);
        m("[😀-🙏]", "\uD83D", false);
        m("x*", "x".repeat(1_000_000), true);
        System.out.println("FAILS " + fails);
    }
}
