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

import java.util.Arrays;

/**
 * The worst case the README quotes: a program at the limit whose every step carries most of its threads. Seconds per
 * 1,000 characters, median of 5 calls on 1,000 characters after 3 warm-up calls. args: variant
 */
public final class LimitTime {

    public static void main(String[] args) {
        String jdk = System.getProperty("java.specification.version");
        int sink = 0;
        for (String pattern : new String[] {"(a?){99999}", "a[a-z]{0,99999}"}) {
            IRegex regex = IRegex.parse(pattern);
            String input = "a".repeat(1000);
            double[] s = new double[8];
            for (int i = 0; i < s.length; i++) {
                long t0 = System.nanoTime();
                sink += regex.matches(input) ? 1 : 0;
                s[i] = (System.nanoTime() - t0) / 1e9;
            }
            double[] tail = Arrays.copyOfRange(s, 3, 8);
            Arrays.sort(tail);
            System.out.printf("%s,%s,limitTime,%s,%.3f s per 1000 chars (min %.3f max %.3f)%n", args[0], jdk, pattern,
                    tail[2], tail[0], tail[4]);
        }
        System.err.println(sink);
    }

    private LimitTime() {
    }
}
