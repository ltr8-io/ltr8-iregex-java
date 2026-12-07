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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * Throughput with 1, 4 and 16 platform threads sharing one IRegex, then 10,000 virtual threads each making 10 calls.
 * args: variant pattern-name. Allocation is the JVM-wide total over all platform threads (carriers included).
 */
public final class Contention {

    static final com.sun.management.ThreadMXBean MX =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    static final AtomicLong SINK = new AtomicLong();

    public static void main(String[] args) throws Exception {
        String variant = args[0];
        String which = args[1];
        String jdk = System.getProperty("java.specification.version");
        String pattern = null;
        String input = null;
        for (String[] p : Grid.PATTERNS) {
            if (p[0].equals(which)) {
                pattern = p[1];
                input = Grid.ok(p[0], p[2], 8);
            }
        }
        if (which.equals("limit")) {
            input = "#";
        }
        IRegex regex = IRegex.parse(pattern);
        long runMs = Long.getLong("runMs", 2000);
        for (int threads : new int[] {1, 4, 16, 1, 4, 16}) {
            double perSec = platform(regex, input, threads, runMs);
            System.out.printf("%s,%s,%s,platform,%d,%.0f%n", variant, jdk, which, threads, perSec);
        }
        for (int round = 0; round < 5; round++) {
            long bytes0 = MX.getTotalThreadAllocatedBytes();
            long t0 = System.nanoTime();
            List<Thread> vts = new ArrayList<>(10_000);
            IRegex r = regex;
            String in = input;
            for (int i = 0; i < 10_000; i++) {
                vts.add(Thread.ofVirtual().start(() -> {
                    long hits = 0;
                    for (int k = 0; k < 10; k++) {
                        hits += r.matches(in) ? 1 : 0;
                    }
                    SINK.addAndGet(hits);
                }));
            }
            for (Thread t : vts) {
                t.join();
            }
            long t1 = System.nanoTime();
            long bytes1 = MX.getTotalThreadAllocatedBytes();
            System.out.printf("%s,%s,%s,virtual,round%d,ms=%.1f,bytesPerCall=%.0f%n", variant, jdk, which, round,
                    (t1 - t0) / 1e6, (bytes1 - bytes0) / 100_000.0);
        }
        System.err.println("sink " + SINK.get());
    }

    static double platform(IRegex regex, String input, int threads, long runMs) throws Exception {
        LongAdder calls = new LongAdder();
        CountDownLatch start = new CountDownLatch(1);
        long[] stopAt = new long[1];
        List<Thread> ts = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Thread t = new Thread(() -> {
                try {
                    start.await();
                } catch (InterruptedException e) {
                    return;
                }
                long n = 0;
                long hits = 0;
                long end = stopAt[0];
                while (System.nanoTime() < end) {
                    for (int k = 0; k < 64; k++) {
                        hits += regex.matches(input) ? 1 : 0;
                    }
                    n += 64;
                }
                calls.add(n);
                SINK.addAndGet(hits);
            });
            t.start();
            ts.add(t);
        }
        long t0 = System.nanoTime();
        stopAt[0] = t0 + runMs * 1_000_000L;
        start.countDown();
        for (Thread t : ts) {
            t.join();
        }
        return calls.sum() / (runMs / 1000.0);
    }

    private Contention() {
    }
}
