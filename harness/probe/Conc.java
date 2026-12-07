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
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public class Conc {
    public static void main(String[] a) throws Exception {
        IRegex re = IRegex.parse("([a-c]|\\p{Lu}x?)*(\\.[0-9]{1,3}){0,5}");
        String[] inputs = new String[2000];
        boolean[] expected = new boolean[inputs.length];
        Random r = new Random(7);
        String alpha = "abcAx.019z";
        for (int i = 0; i < inputs.length; i++) {
            StringBuilder b = new StringBuilder();
            int len = r.nextInt(30);
            for (int k = 0; k < len; k++) b.append(alpha.charAt(r.nextInt(alpha.length())));
            inputs[i] = b.toString();
            expected[i] = re.matches(inputs[i]);
        }
        AtomicInteger wrong = new AtomicInteger();
        ExecutorService ex = Executors.newFixedThreadPool(16);
        List<Future<?>> fs = new ArrayList<>();
        for (int t = 0; t < 16; t++) fs.add(ex.submit(() -> {
            for (int rep = 0; rep < 200; rep++)
                for (int i = 0; i < inputs.length; i++)
                    if (re.matches(inputs[i]) != expected[i]) wrong.incrementAndGet();
        }));
        for (Future<?> f : fs) f.get();
        ex.shutdown();
        int trues = 0; for (boolean e : expected) if (e) trues++;
        System.out.println("16 threads x 400,000 matches, " + trues + "/" + inputs.length
                + " inputs match, wrong answers: " + wrong.get());
    }
}
