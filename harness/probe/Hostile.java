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

public class Hostile {
    static final IRegexParser LONGEST = IRegex.parser().maxLength(8192).build();

    static String rep(String s, int n) { return s.repeat(n); }

    static long usedMb() {
        Runtime r = Runtime.getRuntime();
        return (r.totalMemory() - r.freeMemory()) >> 20;
    }

    static IRegex timeParse(String label, String p) {
        System.gc();
        long t = System.nanoTime();
        try {
            IRegex r = LONGEST.parse(p);
            System.out.printf("%s: parse ok in %d ms, pattern length %d, heap used after %d MB%n", label,
                    (System.nanoTime() - t) / 1_000_000, p.length(), usedMb());
            return r;
        } catch (IRegexSyntaxException e) {
            System.out.printf("%s: refused in %d ms: %s%n", label, (System.nanoTime() - t) / 1_000_000,
                    e.description() + " @" + e.position());
        } catch (IRegexConstraintException e) {
            System.out.printf("%s: refused in %d ms: %s%n", label, (System.nanoTime() - t) / 1_000_000, e.description());
        } catch (IRegexLimitException e) {
            System.out.printf("%s: refused in %d ms: %s%n", label, (System.nanoTime() - t) / 1_000_000,
                    e.description() + " @" + e.position());
        } catch (Throwable e) {
            System.out.printf("%s: THREW %s after %d ms%n", label, e.getClass().getName(),
                    (System.nanoTime() - t) / 1_000_000);
        }
        return null;
    }

    static void timeMatch(String label, IRegex r, String in) {
        long t = System.nanoTime();
        try {
            boolean b = r.matches(in);
            System.out.printf("%s: matches=%s in %d ms, input length %d%n",
                    label, b, (System.nanoTime() - t) / 1_000_000, in.length());
        } catch (Throwable e) {
            System.out.printf("%s: matches THREW %s after %d ms%n", label, e.getClass().getName(),
                    (System.nanoTime() - t) / 1_000_000);
        }
    }

    public static void main(String[] a) {
        String which = System.getProperty("x");
        switch (which) {
            case "zero" -> {
                timeParse("(){100000000}", "(){100000000}");
                timeParse("(a{0}){100000000}", "(a{0}){100000000}");
                timeParse("(){2147483647}", "(){2147483647}");
                timeParse("((){1000}){1000000}", "((){1000}){1000000}");
            }
            case "zeronest" -> timeParse("((){2147483647}){2147483647}", "((){2147483647}){2147483647}");
            case "nest" -> {
                for (int d : new int[]{1000, 2000, 4000, 8000, 16000, 32000, 64000}) {
                    timeParse("groups depth " + d, rep("(", d) + "a" + rep(")", d));
                }
                for (int d : new int[]{1000, 2000, 4000, 8000, 16000, 32000}) {
                    timeParse("groups+star depth " + d, rep("(", d) + "a" + rep(")*", d));
                }
            }
            case "nestmatch" -> {
                int d = Integer.getInteger("d", 3000);
                IRegex r = timeParse("groups depth " + d, rep("(", d) + "a" + rep(")", d));
                if (r != null) timeMatch("match", r, "a");
            }
            case "class" -> {
                for (int n : new int[]{1000, 5000, 10000, 20000, 50000, 100000}) {
                    IRegex r = timeParse("class of " + n + " members", "[" + rep("a", n) + "]");
                    if (r != null) timeMatch("  match b", r, "b");
                }
            }
            case "classmem" -> {
                int members = Integer.getInteger("m", 100);
                int copies = Integer.getInteger("c", 99999);
                StringBuilder cls = new StringBuilder("[");
                for (int i = 0; i < members; i++) cls.appendCodePoint(0x20000 + i);
                cls.append("]");
                timeParse("(" + members + "-member class ?){" + copies + "}", "(" + cls + "?){" + copies + "}");
            }
            case "matchtime" -> {
                int n = Integer.getInteger("n", 1000);
                IRegex r = timeParse("(a?){99999}", "(a?){99999}");
                timeMatch("  input a*" + n, r, rep("a", n));
                IRegex r2 = timeParse("(.?){99999}", "(.?){99999}");
                timeMatch("  input b*" + n, r2, rep("b", n));
                IRegex r3 = timeParse("(\\p{L}?){99999}", "(\\p{L}?){99999}");
                timeMatch("  input b*" + n, r3, rep("b", n));
                IRegex r4 = timeParse("(((a|a|...){4000 branches}?){16})*", "(((" + "a|".repeat(3999) + "a)?){16})*");
                timeMatch("  input a*" + n, r4, rep("a", n));
            }
            case "classtime" -> {
                int n = Integer.getInteger("n", 100);
                int members = Integer.getInteger("m", 1000);
                int copies = Integer.getInteger("c", 9999);
                StringBuilder cls = new StringBuilder("[");
                for (int i = 0; i < members; i++) cls.appendCodePoint(0x20000 + i);
                cls.append("]");
                IRegex r = timeParse("(" + members + "-member class ?){" + copies + "}", "(" + cls + "?){" + copies + "}");
                if (r != null) timeMatch("  input U+20000 x" + n, r, rep("\uD840\uDC00", n));
            }
            case "long" -> {
                timeParse("a x 199999", rep("a", 199999));
                timeParse("a x 10M", rep("a", 10_000_000));
                timeParse("() x 5M", rep("()", 5_000_000));
                timeParse("| x 5M", rep("|", 5_000_000));
            }
            case "empty" -> {
                IRegex r = IRegex.parse("a{1,100000}");
                long t = System.nanoTime();
                for (int i = 0; i < 1000; i++) r.matches("");
                System.out.printf("1000 x matches(\"\") on a 200,000-instruction program: %d ms%n",
                        (System.nanoTime() - t) / 1_000_000);
                com.sun.management.ThreadMXBean mx =
                        (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
                long before = mx.getCurrentThreadAllocatedBytes();
                r.matches("b");
                System.out.printf("allocated by one matches(\"b\"): %d bytes%n",
                        mx.getCurrentThreadAllocatedBytes() - before);
                IRegex small = IRegex.parse("[a-z]+");
                before = mx.getCurrentThreadAllocatedBytes();
                small.matches("hello");
                System.out.printf("allocated by one small matches: %d bytes%n",
                        mx.getCurrentThreadAllocatedBytes() - before);
            }
            case "msg" -> {
                try { IRegex.parse("ok\n[INFO] forged log line\n\\d"); } catch (IRegexSyntaxException e) {
                    System.out.println("getMessage: <<" + e.getMessage() + ">>");
                }
                try { LONGEST.parse(rep("a", 8190) + "\\d"); } catch (IRegexSyntaxException e) {
                    System.out.println("message length for an 8,192-character pattern: " + e.getMessage().length());
                }
                try { IRegex.parse(rep("a", 1_000_000)); } catch (IRegexConstraintException e) {
                    System.out.println("message length for a 1M pattern: " + e.getMessage().length());
                }
            }
            default -> throw new IllegalArgumentException(which);
        }
    }
}
