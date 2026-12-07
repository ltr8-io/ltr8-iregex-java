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
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Two checks for per-thread scratch. (1) Bytes per call on a thread before and after the category source throws, and
 * after it answers badly: a scratch left marked busy shows as allocation that never returns to zero. (2) Whether a
 * class loader that loaded the library is collected while a pool thread that matched with it lives on.
 * args: variant classes-dir
 */
public final class ScratchCheck {

    static final com.sun.management.ThreadMXBean MX =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    static int sink;

    public static void main(String[] args) throws Exception {
        String variant = args[0];
        String jdk = System.getProperty("java.specification.version");
        IRegex throwing = IRegex.parse("(\\p{Lu}|[a-z])+[0-9]?", cp -> {
            if (cp == '!') {
                throw new UnsupportedOperationException();
            }
            return cp == '?' ? -1 : Character.getType(cp);
        });
        for (int i = 0; i < 200_000; i++) {
            sink += throwing.matches("Ab1") ? 1 : 0;
        }
        double before = perCall(throwing);
        try {
            throwing.matches("a!");
        } catch (UnsupportedOperationException expected) {
            sink++;
        }
        double afterThrow = perCall(throwing);
        try {
            throwing.matches("a?");
        } catch (IllegalArgumentException expected) {
            sink++;
        }
        double afterBadAnswer = perCall(throwing);
        System.out.printf("%s,%s,exceptions,before=%.1f,afterThrow=%.1f,afterBadAnswer=%.1f%n", variant, jdk, before,
                afterThrow, afterBadAnswer);

        ExecutorService pool = Executors.newFixedThreadPool(1);
        WeakReference<ClassLoader> loader = matchInOwnLoader(Path.of(args[1]), pool);
        boolean collected = false;
        for (int i = 0; i < 20 && !collected; i++) {
            System.gc();
            Thread.sleep(20);
            collected = loader.get() == null;
        }
        System.out.printf("%s,%s,loader,collectedWhilePoolThreadLives=%s%n", variant, jdk, collected);
        pool.shutdown();
        System.err.println(sink);
    }

    static double perCall(IRegex regex) {
        long a = MX.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < 10_000; i++) {
            sink += regex.matches("Ab1") ? 1 : 0;
        }
        return (MX.getCurrentThreadAllocatedBytes() - a) / 10_000.0;
    }

    static WeakReference<ClassLoader> matchInOwnLoader(Path classes, ExecutorService pool) throws Exception {
        URLClassLoader loader = new URLClassLoader(new URL[] {classes.toUri().toURL()},
                ClassLoader.getPlatformClassLoader());
        Class<?> type = loader.loadClass("io.ltr8.iregex.IRegex");
        Object regex = type.getMethod("parse", String.class).invoke(null, "[a-z]+(x|y)?");
        Method matches = type.getMethod("matches", CharSequence.class);
        Object result = pool.submit(() -> matches.invoke(regex, "abc")).get();
        sink += Boolean.TRUE.equals(result) ? 1 : 0;
        loader.close();
        return new WeakReference<>(loader);
    }

    private ScratchCheck() {
    }
}
