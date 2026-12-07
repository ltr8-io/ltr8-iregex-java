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

/**
 * What stays reachable between calls: (1) 16 live platform threads that each matched the program at the limit once
 * and then small patterns; (2) 10,000 live virtual threads that each matched a small pattern once; (3) the heap an
 * IRegex itself holds, per pattern, over 2,000 instances. Heap used after full GCs, minus a control.
 * args: variant
 */
public final class Retained {

    static long sink;

    static long used() {
        for (int i = 0; i < 4; i++) {
            System.gc();
        }
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    public static void main(String[] args) throws Exception {
        String variant = args[0];
        String jdk = System.getProperty("java.specification.version");
        IRegex limit = IRegex.parse("a[a-z]{0,99999}");
        IRegex mid = IRegex.parse("[a-z0-9_]{1,1500}");
        IRegex[] small = {IRegex.parse("[a-z0-9_]{1,32}"), IRegex.parse("[0-9]{4}-[0-9]{2}-[0-9]{2}"),
            IRegex.parse("pending|active|suspended|closed|archived|deleted|draft|review|approved|rejected|expired")};
        for (String scenario : new String[] {"limit-then-small", "mid-then-small", "small-only"}) {
            long before = used();
            CountDownLatch ready = new CountDownLatch(16);
            CountDownLatch release = new CountDownLatch(1);
            List<Thread> ts = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                Thread t = new Thread(() -> {
                    long hits = 0;
                    if (scenario.startsWith("limit")) {
                        hits += limit.matches("") ? 1 : 0;
                    } else if (scenario.startsWith("mid")) {
                        hits += mid.matches("abc") ? 1 : 0;
                    }
                    for (int k = 0; k < 1000; k++) {
                        hits += small[k % 3].matches("abc_09") ? 1 : 0;
                    }
                    synchronized (Retained.class) {
                        sink += hits;
                    }
                    ready.countDown();
                    try {
                        release.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
                t.start();
                ts.add(t);
            }
            ready.await();
            long during = used();
            release.countDown();
            for (Thread t : ts) {
                t.join();
            }
            System.out.printf("%s,%s,retained,platform16,%s,perThread=%.0f%n", variant, jdk, scenario,
                    (during - before) / 16.0);
        }
        {
            long before = used();
            CountDownLatch ready = new CountDownLatch(10_000);
            CountDownLatch release = new CountDownLatch(1);
            List<Thread> ts = new ArrayList<>();
            for (int i = 0; i < 10_000; i++) {
                ts.add(Thread.ofVirtual().start(() -> {
                    boolean hit = small[0].matches("abc_09");
                    ready.countDown();
                    try {
                        release.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    if (hit) {
                        synchronized (Retained.class) {
                            sink++;
                        }
                    }
                }));
            }
            ready.await();
            long during = used();
            // The same threads with no match, for the control.
            release.countDown();
            for (Thread t : ts) {
                t.join();
            }
            long base0 = used();
            CountDownLatch ready2 = new CountDownLatch(10_000);
            CountDownLatch release2 = new CountDownLatch(1);
            List<Thread> ts2 = new ArrayList<>();
            for (int i = 0; i < 10_000; i++) {
                ts2.add(Thread.ofVirtual().start(() -> {
                    ready2.countDown();
                    try {
                        release2.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }));
            }
            ready2.await();
            long control = used();
            release2.countDown();
            for (Thread t : ts2) {
                t.join();
            }
            System.out.printf("%s,%s,retained,virtual10000,perThread=%.0f,controlPerThread=%.0f,netPerThread=%.0f%n",
                    variant, jdk, (during - before) / 10_000.0, (control - base0) / 10_000.0,
                    ((during - before) - (control - base0)) / 10_000.0);
        }
        String[][] perRegex = {{"ident", "[a-z0-9_]{1,32}"}, {"date", "[0-9]{4}-[0-9]{2}-[0-9]{2}"},
            {"enum12", "pending|active|suspended|closed|archived|deleted|draft|review|approved|rejected|expired|unknown"},
            {"cat", "\\p{Lu}\\p{Ll}+"}};
        for (String[] p : perRegex) {
            long before = used();
            IRegex[] keep = new IRegex[2000];
            for (int i = 0; i < keep.length; i++) {
                keep[i] = IRegex.parse(new String(p[1].toCharArray()));
            }
            long after = used();
            sink += keep.length;
            System.out.printf("%s,%s,retained,perIRegex,%s,bytes=%.0f%n", variant, jdk, p[0],
                    (after - before) / (double) keep.length);
            keep = null;
        }
        System.err.println("sink " + sink);
    }

    private Retained() {
    }
}
