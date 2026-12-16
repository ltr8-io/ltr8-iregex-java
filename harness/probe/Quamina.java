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

/*
 * This program holds no copy of the samples it reads: regexp_samples_test.go of Quamina
 * (https://github.com/timbray/quamina), which is licensed under the Apache License, Version 2.0. That file says it
 * was produced from the regex-syntax tests of the XSLT 4.0 test suite (https://github.com/qt4cg/xslt40-test), a fork
 * of the W3C's XSLT 3.0 test suite; those tests are by Michael Kay, who generated their data from the tests Microsoft
 * submitted to the W3C XML Schema Test Suite. The four patterns of named() are from Quamina's
 * regexp_validity_test.go.
 */

import io.ltr8.iregex.*;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Checks the library against the samples of Quamina, a Go implementation of I-Regexp by one of RFC 9485's authors:
 * for each pattern, whether it is an I-Regexp and, where it is, strings it matches and strings it does not. The
 * samples are fetched from Quamina's main branch on every run, so that a sample added there is tried here; a file
 * named as the argument is read in their place.
 *
 * <p><b>What the samples are.</b> They derive from samples of XML Schema's regular expressions, of which I-Regexp is
 * a subset, but {@code valid} says whether a pattern is an I-Regexp: {@code [~w]} and {@code ~p{IsCyrillic}+},
 * which XML Schema allows, are marked invalid. Quamina writes the escape as {@code ~}, which {@link #translate}
 * rewrites. Its own test, regexp_validity_test.go, runs the samples and names four more patterns, which
 * {@link #named} adds.
 *
 * <p><b>What the library makes of them</b>, at the revision {@link #REVIEWED} names:
 * <ul>
 * <li>The file holds 993 patterns, 232 of them marked valid. The library accepts each of the 232 and refuses each
 *     of the other 761.
 * <li>The 232 carry 676 strings, and the library answers as the sample does on 615.
 * <li>The other 61 are all the empty string, and on each the sample is wrong. Where the suite listed no string, the
 *     file lists the empty one: 41 samples say it matches a pattern that needs a character, such as {@code [a]} or
 *     {@code CH}, and 20 say it does not match a pattern that needs none, such as {@code [0-9]*}. Quamina's test
 *     excuses these, the 20 by a list of patterns and the 41 by passing any empty string that fails to match. This
 *     program excuses a sample only once {@link #wrongOnEmpty} has an independent answer against it.
 * <li>The library accepts or refuses the four named patterns as Quamina does, and matches their three strings.
 * </ul>
 * So the last line printed is {@code samples 997, accepted 235, strings 679, samples wrong on the empty string 61,
 * disagreements 0}, and it is the same on Java 21 and on Java 28, whose Unicode versions differ.
 */
public class Quamina {
    static final String LATEST = "https://raw.githubusercontent.com/timbray/quamina/main/regexp_samples_test.go";
    static final String SAMPLES = "regexp_samples_test.go";

    // The counts above are of one revision of a file that is read at its latest. The checksum tells a run whether
    // they are still the counts to expect.
    static final String REVIEWED = "e824611948818a85e78a9098bacef2b21198dd43";
    static final String REVIEWED_SHA256 = "c66443a130b77e35f5bc0cb621148d7bdfc5a1409c4cd4b62e38c4cd5e5c7f38";

    record Sample(String where, String regex, List<String> matches, List<String> nomatches, boolean valid) {}

    static byte[] latest() throws Exception {
        try (InputStream in = URI.create(LATEST).toURL().openStream()) {
            return in.readAllBytes();
        }
    }

    static List<Sample> read(String go) {
        List<Sample> samples = new ArrayList<>();
        String[] lines = go.split("\n", -1);
        boolean within = false;
        String where = null, regex = null;
        List<String> matches = List.of(), nomatches = List.of();
        boolean valid = false;
        for (int n = 1; n <= lines.length; n++) {
            String l = lines[n - 1].strip();
            try {
                if (!within) {
                    within = l.equals("var regexpSamples = []regexpSample{");
                } else if (l.startsWith("regex:")) {
                    where = SAMPLES + ":" + n;
                    regex = literals(l).get(0);
                } else if (l.startsWith("matches:")) {
                    matches = literals(l);
                } else if (l.startsWith("nomatches:")) {
                    nomatches = literals(l);
                } else if (l.startsWith("valid:")) {
                    valid = Map.of("true,", true, "false,", false).get(l.substring(6).strip());
                } else if (l.equals("},")) {
                    samples.add(new Sample(where, Objects.requireNonNull(regex), matches, nomatches, valid));
                    regex = null;
                    valid = false;
                    matches = nomatches = List.of();
                } else if (!l.isEmpty() && !l.equals("{") && !l.equals("}") && !l.startsWith("//")) {
                    throw new IllegalStateException();
                }
            } catch (RuntimeException e) {
                throw new IllegalStateException(SAMPLES + ":" + n + " is not read: " + l, e);
            }
        }
        return samples;
    }

    /** The Go string literals of {@code key: "a",} or of {@code key: []string{"a", "b"},}. */
    static List<String> literals(String line) {
        String rest = line.substring(line.indexOf(':') + 1).strip();
        boolean list = rest.startsWith("[]string{");
        String end = list ? "}," : ",";
        List<String> out = new ArrayList<>();
        int i = list ? 9 : 0;
        while (!rest.substring(i).equals(end)) {
            if (!out.isEmpty()) {
                if (!rest.startsWith(", ", i)) throw new IllegalStateException();
                i += 2;
            }
            if (rest.charAt(i++) != '"') throw new IllegalStateException();
            StringBuilder b = new StringBuilder();
            for (char c; (c = rest.charAt(i++)) != '"'; ) {
                if (c != '\\') {
                    b.append(c);
                    continue;
                }
                b.append(switch (rest.charAt(i++)) {
                    case '\\' -> '\\';
                    case '"' -> '"';
                    case 'n' -> '\n';
                    case 'r' -> '\r';
                    case 't' -> '\t';
                    default -> throw new IllegalStateException();
                });
            }
            out.add(b.toString());
        }
        return out;
    }

    /**
     * Quamina writes the escape as {@code ~}, to spare a pattern the doubling a backslash needs inside JSON and Go
     * strings, and takes a bare backslash for the character. {@code ~~} is its tilde, which an I-Regexp writes bare.
     * An escape is rewritten as a pair, so that no character changes and a class range keeps its order.
     */
    static String translate(String quamina) {
        StringBuilder b = new StringBuilder();
        int[] cp = quamina.codePoints().toArray();
        for (int i = 0; i < cp.length; i++) {
            if (cp[i] == '\\') {
                b.append("\\\\");
            } else if (cp[i] != '~') {
                b.appendCodePoint(cp[i]);
            } else if (++i == cp.length) {
                b.append('\\');
            } else if (cp[i] == '~') {
                b.append('~');
            } else {
                b.append('\\').appendCodePoint(cp[i]);
            }
        }
        return b.toString();
    }

    /** What regexp_validity_test.go asserts of patterns it names itself, under the test that names each. */
    static List<Sample> named() {
        String validity = "regexp_validity_test.go ";
        return List.of(
                new Sample(validity + "TestDebugRegexp", "[~]", List.of(), List.of(), false),
                new Sample(validity + "TestSentinelCollisions", "a{100}", List.of("a".repeat(100)), List.of(), true),
                new Sample(validity + "TestEmptyRegexp", "", List.of(""), List.of(), true),
                new Sample(validity + "TestToxicStack", "(([~.~~~?~*~+~{~}~[~]~(~)~|]?)*)+",
                        List.of(".~?*+{}[]()|".repeat(3)), List.of(), true));
    }

    /**
     * Whether the empty string matches is a property of the pattern alone, and java.util.regex judges it too: where
     * it sides with the library the sample is wrong, and where it sides with the sample the library is. No other
     * string is excused, since the samples are known to be wrong of this one alone.
     */
    static boolean wrongOnEmpty(String pattern, boolean library) {
        try {
            return Pattern.compile(Diffmatch.toJava(pattern)).matcher("").matches() == library;
        } catch (PatternSyntaxException e) {
            return false;
        }
    }

    public static void main(String[] a) throws Exception {
        byte[] go = a.length > 0 ? Files.readAllBytes(Path.of(a[0])) : latest();
        String sum = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(go));
        System.out.println(sum.equals(REVIEWED_SHA256)
                ? "the samples are those of Quamina " + REVIEWED
                : "the samples have changed since Quamina " + REVIEWED + ": the counts may differ from that revision's");
        List<Sample> samples = new ArrayList<>(read(new String(go, StandardCharsets.UTF_8)));
        samples.addAll(named());
        int accepted = 0, strings = 0, wrong = 0, bad = 0;
        for (Sample s : samples) {
            String p = translate(s.regex());
            String at = s.where() + " " + Grammar.esc(s.regex()) + " as " + Grammar.esc(p);
            IRegex r;
            try {
                r = IRegex.parse(p);
            } catch (IRegexSyntaxException | IRegexLimitException e) {
                if (s.valid()) {
                    bad++;
                    System.out.println("REFUSED " + at + ": " + e.getMessage());
                }
                continue;
            }
            if (!s.valid()) {
                bad++;
                System.out.println("ACCEPTED " + at);
                continue;
            }
            accepted++;
            for (int k = 0; k < s.matches().size() + s.nomatches().size(); k++) {
                boolean expected = k < s.matches().size();
                String in = expected ? s.matches().get(k) : s.nomatches().get(k - s.matches().size());
                boolean got = r.matches(in);
                strings++;
                if (got == expected) continue;
                String line = at + (got ? " matches " : " does not match ") + Grammar.esc(in);
                if (in.isEmpty() && wrongOnEmpty(p, got)) {
                    wrong++;
                    System.out.println("sample wrong: " + line);
                } else {
                    bad++;
                    System.out.println("**MISMATCH** " + line);
                }
            }
        }
        System.out.println("samples " + samples.size() + ", accepted " + accepted + ", strings " + strings
                + ", samples wrong on the empty string " + wrong + ", disagreements " + bad);
    }
}
