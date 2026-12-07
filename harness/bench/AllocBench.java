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

import java.lang.management.ManagementFactory;
import java.util.List;

/**
 * Bytes allocated per matches call, per cell. args: variant mode, where mode is "first" (bytes of the very first call
 * in a fresh JVM, and the parse), "cold" (meant to run under -Xint: mean of 20 calls per cell) or "warm" (round-robin
 * warm-up, then a time-boxed mean per cell).
 */
public final class AllocBench {

    static final com.sun.management.ThreadMXBean MX =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    static int sink;

    static long now() {
        return MX.getCurrentThreadAllocatedBytes();
    }

    public static void main(String[] args) {
        String variant = args[0];
        String mode = args[1];
        String jdk = System.getProperty("java.specification.version");
        // Calibrate the cost of reading the counter itself.
        long cal = Long.MAX_VALUE;
        for (int i = 0; i < 1000; i++) {
            long a = now();
            long b = now();
            cal = Math.min(cal, b - a);
        }
        if (mode.equals("first")) {
            long a = now();
            IRegex r = IRegex.parse("[a-z0-9_]{1,32}");
            long b = now();
            sink += r.matches("abc_09xy") ? 1 : 0;
            long c = now();
            sink += r.matches("abc_09xy") ? 1 : 0;
            long d = now();
            System.out.printf("%s,%s,first,parse=%d,firstCall=%d,secondCall=%d,cal=%d%n", variant, jdk, b - a - cal,
                    c - b - cal, d - c - cal, cal);
            return;
        }
        List<Grid.Cell> cells = Grid.cells();
        if (mode.equals("cold")) {
            for (Grid.Cell c : cells) {
                int n = Grid.slow(c) ? 1 : 20;
                long a = now();
                for (int i = 0; i < n; i++) {
                    sink += c.regex().matches(c.input()) ? 1 : 0;
                }
                long b = now();
                System.out.printf("%s,%s,cold,%s,%.1f%n", variant, jdk, c.key(), (double) (b - a - cal) / n);
            }
            System.err.println("sink " + sink);
            return;
        }
        long warmMs = Long.getLong("warmMs", 150);
        for (int round = 0; round < 3; round++) {
            for (Grid.Cell c : cells) {
                if (Grid.slow(c)) {
                    continue;
                }
                long end = System.nanoTime() + warmMs * 1_000_000L / 3;
                do {
                    for (int i = 0; i < 16; i++) {
                        sink += c.regex().matches(c.input()) ? 1 : 0;
                    }
                } while (System.nanoTime() < end);
            }
        }
        for (Grid.Cell c : cells) {
            long iters = 0;
            long end = System.nanoTime() + 60_000_000L;
            long a = now();
            do {
                sink += c.regex().matches(c.input()) ? 1 : 0;
                iters++;
            } while (System.nanoTime() < end && !(Grid.slow(c) && iters >= 1));
            long b = now();
            System.out.printf("%s,%s,warm,%s,%.2f,%d%n", variant, jdk, c.key(), (double) (b - a - cal) / iters, iters);
        }
        System.err.println("sink " + sink);
    }

    private AllocBench() {
    }
}
