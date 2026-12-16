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

public class Depth {
    static final IRegexParser LONGEST = IRegex.parser().maxLength(8192).build();

    static String where(String p) {
        try {
            LONGEST.parse(p).matches("a");
            return "ok";
        } catch (StackOverflowError e) {
            StackTraceElement[] st = e.getStackTrace();
            java.util.Map<String, Integer> counts = new java.util.TreeMap<>();
            for (StackTraceElement s : st)
                counts.merge(s.getClassName().replace("io.ltr8.iregex.", "") + "." + s.getMethodName(), 1, Integer::sum);
            return "SOE, frames (top 1024 kept): " + counts;
        } catch (IRegexSyntaxException e) {
            return "refused " + e.description();
        } catch (IRegexConstraintException e) {
            return "refused " + e.description();
        } catch (IRegexLimitException e) {
            return "refused " + e.description();
        }
    }

    static int threshold(java.util.function.IntFunction<String> gen) {
        int lo = 1, hi = 1 << 20;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            String r;
            try { LONGEST.parse(gen.apply(mid)).matches("a"); r = "ok"; }
            catch (StackOverflowError e) { r = "soe"; }
            catch (IRegexSyntaxException | IRegexConstraintException | IRegexLimitException e) { r = "ok"; }
            if (r.equals("ok")) lo = mid; else hi = mid - 1;
        }
        return lo;
    }

    public static void main(String[] a) {
        System.out.println("nested groups (((a))): deepest that works = "
                + threshold(d -> "(".repeat(d) + "a" + ")".repeat(d)));
        System.out.println("nested stars ((a)*)*: deepest that works = "
                + threshold(d -> "(".repeat(d) + "a" + ")*".repeat(d)));
        System.out.println("nested ?: deepest that works = " + threshold(d -> "(".repeat(d) + "a" + ")?".repeat(d)));
        System.out.println("nested groups, 4000: " + where("(".repeat(4000) + "a" + ")".repeat(4000)));
        System.out.println("nested stars, 2000: " + where("(".repeat(2000) + "a" + ")*".repeat(2000)));
        System.out.println("class members: largest that matches = " + threshold(n -> "[" + "a".repeat(n) + "]"));
        System.out.println("class 20000: " + where("[" + "b".repeat(20000) + "]"));
        // categories in a class
        System.out.println("class of \\p{L} members: largest = " + threshold(n -> "[" + "\\p{L}".repeat(n) + "]"));
        // alternation is iterative?
        System.out.println("alternation a|a|...: largest = " + threshold(n -> "a|".repeat(n) + "a"));
        System.out.println("sequence of groups (a)(a)...: largest = " + threshold(n -> "(a)".repeat(n)));
    }
}
