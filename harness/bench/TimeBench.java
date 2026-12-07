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
import java.util.Arrays;
import java.util.List;

/**
 * Nanoseconds per matches call per cell, after a round-robin warm-up over every cell (so the profile at the
 * predicate call site is the mixed one a real caller has). Each cell runs 5 batches; the median batch is reported
 * with the min and max. The result of every call feeds a field printed at the end, against dead-code elimination.
 * args: variant
 */
public final class TimeBench {

    static int sink;

    public static void main(String[] args) {
        String variant = args[0];
        String jdk = System.getProperty("java.specification.version");
        long batchNs = Long.getLong("batchMs", 60) * 1_000_000L;
        String warmOnly = System.getProperty("warmOnly", "");
        List<Grid.Cell> cells = Grid.cells().stream().filter(c -> !Grid.slow(c))
                .filter(c -> c.key().startsWith(warmOnly)).toList();
        for (int round = 0; round < 3; round++) {
            for (Grid.Cell c : cells) {
                long end = System.nanoTime() + 50_000_000L;
                do {
                    sink += run(c, 16);
                } while (System.nanoTime() < end);
            }
        }
        String only = System.getProperty("only", "");
        for (Grid.Cell c : cells) {
            if (!c.key().startsWith(only)) {
                continue;
            }
            double[] ns = new double[5];
            for (int b = 0; b < ns.length; b++) {
                long iters = 0;
                long start = System.nanoTime();
                long t;
                int chunk = 1;
                do {
                    sink += run(c, chunk);
                    iters += chunk;
                    t = System.nanoTime();
                    if (chunk < 1024) {
                        chunk *= 2;
                    }
                } while (t - start < batchNs);
                ns[b] = (double) (t - start) / iters;
            }
            double[] sorted = ns.clone();
            Arrays.sort(sorted);
            System.out.printf("%s,%s,time,%s,%.1f,%.1f,%.1f%n", variant, jdk, c.key(), sorted[2], sorted[0], sorted[4]);
        }
        System.err.println("sink " + sink);
    }

    static int run(Grid.Cell c, int n) {
        int hits = 0;
        for (int i = 0; i < n; i++) {
            hits += c.regex().matches(c.input()) ? 1 : 0;
        }
        return hits;
    }

    private TimeBench() {
    }
}
