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
package io.ltr8.iregex;

import io.ltr8.iregex.IRegexLimitException.Limit;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static java.util.Map.entry;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

/**
 * The project's conformance suite, read from {@code .suite/cases/} at the hub commit {@code SUITE_PIN} names, every
 * case judged against the library as the suite's {@code README.md} says.
 *
 * <p>Each file of the suite is one test, which fails naming every case of it that failed and every fault of its shape,
 * and a last test gives the totals. A test a case would make some 15,000 tests of one reader, and a report in which a
 * failure is hard to find.
 */
class ConformanceSuiteTest {

    // Gradle runs the tests in the project's directory, which holds SUITE_PIN and .suite/.
    private static final Path ROOT = Path.of("").toAbsolutePath();

    // The suite's rule skips a case holding a lone surrogate only where the port's strings cannot hold one, and a
    // Java string can: every case is run.
    private static final int SKIPPED = 0;

    // The cases of each family, as they are at the commit SUITE_PIN names and no other, so that a case the suite or this
    // reader loses fails a test. They move with the pin.
    private static final Map<String, Integer> EXPECTED = Map.ofEntries(
            entry("categories-default", 176),
            entry("categories-shared", 363),
            entry("classes", 94),
            entry("code-points", 48),
            entry("corpus", 13_524),
            entry("grammar", 154),
            entry("lengths", 211),
            entry("limits", 465),
            entry("quamina", 997),
            entry("quantifiers", 92),
            entry("refusals", 485));

    // The suite's README, The limits: a case refused with one of these descriptions is refused for that limit, at its
    // bound, and a port maps the list onto its own kind of refusal.
    private static final Map<String, Limit> LIMITS = Map.of(
            "pattern expands to too many states to compile", Limit.EXPANSION,
            "groups are nested too deeply", Limit.NESTING,
            "quantifier is too large", Limit.QUANTITY);
    private static final Map<Limit, Long> BOUNDS = Map.of(
            Limit.EXPANSION, 200_000L,
            Limit.NESTING, 1_000L,
            Limit.QUANTITY, (long) Integer.MAX_VALUE);

    private static final Pattern COMMIT = Pattern.compile("[0-9a-f]{40}");
    private static final Pattern NAME = Pattern.compile("[a-z0-9-]+(\\.[a-z0-9-]+)*");

    private static final Map<String, Integer> CONSTANTS = Map.ofEntries(
            entry("Lu", (int) Character.UPPERCASE_LETTER),
            entry("Ll", (int) Character.LOWERCASE_LETTER),
            entry("Lt", (int) Character.TITLECASE_LETTER),
            entry("Lm", (int) Character.MODIFIER_LETTER),
            entry("Lo", (int) Character.OTHER_LETTER),
            entry("Mn", (int) Character.NON_SPACING_MARK),
            entry("Mc", (int) Character.COMBINING_SPACING_MARK),
            entry("Me", (int) Character.ENCLOSING_MARK),
            entry("Nd", (int) Character.DECIMAL_DIGIT_NUMBER),
            entry("Nl", (int) Character.LETTER_NUMBER),
            entry("No", (int) Character.OTHER_NUMBER),
            entry("Pc", (int) Character.CONNECTOR_PUNCTUATION),
            entry("Pd", (int) Character.DASH_PUNCTUATION),
            entry("Ps", (int) Character.START_PUNCTUATION),
            entry("Pe", (int) Character.END_PUNCTUATION),
            entry("Pi", (int) Character.INITIAL_QUOTE_PUNCTUATION),
            entry("Pf", (int) Character.FINAL_QUOTE_PUNCTUATION),
            entry("Po", (int) Character.OTHER_PUNCTUATION),
            entry("Zs", (int) Character.SPACE_SEPARATOR),
            entry("Zl", (int) Character.LINE_SEPARATOR),
            entry("Zp", (int) Character.PARAGRAPH_SEPARATOR),
            entry("Sm", (int) Character.MATH_SYMBOL),
            entry("Sc", (int) Character.CURRENCY_SYMBOL),
            entry("Sk", (int) Character.MODIFIER_SYMBOL),
            entry("So", (int) Character.OTHER_SYMBOL),
            entry("Cc", (int) Character.CONTROL),
            entry("Cf", (int) Character.FORMAT),
            entry("Cn", (int) Character.UNASSIGNED),
            entry("Co", (int) Character.PRIVATE_USE));

    private static final int[] CATS29 = Stream.of(
                    "Lu Ll Lt Lm Lo Mn Mc Me Nd Nl No Pc Pd Ps Pe Pi Pf Po Zs Zl Zp Sm Sc Sk So Cc Cf Cn Co".split(" "))
            .mapToInt(CONSTANTS::get).toArray();

    /** The suite's shared source; {@code cp * 7919} passes 2^31 from U+4234E, so it is taken in a long. */
    static final IntUnaryOperator SHARED = cp ->
            CATS29[(int) Math.floorMod((long) cp * 7919 + Math.floorDiv(cp, 13), 29L)];

    /** The lengths a case states, each null where it states none. */
    private record Options(Integer minLength, Integer maxLength) {
    }

    /** What a case is refused with: the options alone where they make no parser, a constraint, or a position. */
    private record Refusal(boolean ofTheOptions, String constraint, String description, BigInteger position,
                           String message) {
    }

    private record Case(String id, String pattern, boolean shared, Options options, Refusal refused,
                        List<String> matches, List<String> rejects) {
    }

    private record SuiteFile(String name, List<String> faults, List<Case> cases) {
    }

    private static final class Totals {
        int files;
        int run;
        int passed;
        int failed;
        int faults;
    }

    /**
     * The suite's directory, after checking that {@code .suite/} holds the suite at the commit {@code SUITE_PIN} names.
     * It never looks elsewhere: a suite from any other place or commit is no claim about this port.
     */
    static Path casesDirectory() {
        Path pinFile = ROOT.resolve("SUITE_PIN");
        if (!Files.isRegularFile(pinFile)) {
            throw new AssertionError("there is no SUITE_PIN in " + ROOT + ": the tests run in the repository's root");
        }
        String pin = commitIn(pinFile, "SUITE_PIN");
        Path suite = ROOT.resolve(".suite");
        if (!Files.isDirectory(suite)) {
            throw new AssertionError(".suite/ is absent: run scripts/fetch-suite.sh, which fetches the conformance"
                    + " suite at " + pin + ", the commit SUITE_PIN names");
        }
        Path fetched = suite.resolve("PIN");
        if (!Files.isRegularFile(fetched)) {
            throw new AssertionError(".suite/PIN is absent: remove .suite/ and run scripts/fetch-suite.sh");
        }
        String held = readString(fetched);
        if (!held.equals(pin + "\n")) {
            throw new AssertionError(".suite/ holds the conformance suite at " + show(held.strip()) + ", and SUITE_PIN"
                    + " names " + pin + ": run scripts/fetch-suite.sh");
        }
        Path cases = suite.resolve("cases");
        if (!Files.isDirectory(cases)) {
            throw new AssertionError(".suite/cases/ is absent: remove .suite/ and run scripts/fetch-suite.sh");
        }
        return cases;
    }

    static String pin() {
        return commitIn(ROOT.resolve("SUITE_PIN"), "SUITE_PIN");
    }

    /** Every entry of the directory whose name ends in {@code .json}, by name; none is a fault of the suite. */
    static List<Path> suiteFiles(Path cases) {
        List<Path> files;
        try (Stream<Path> listing = Files.list(cases)) {
            files = listing.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (files.isEmpty()) {
            throw new AssertionError("fault of the suite: " + cases + " holds no .json file");
        }
        return files;
    }

    @TestFactory
    List<DynamicTest> everyCaseOfTheSuiteHolds() {
        long start = System.nanoTime();
        Path cases = casesDirectory();
        String pin = pin();
        Map<String, String> ids = new HashMap<>();
        Totals totals = new Totals();
        List<DynamicTest> tests = new ArrayList<>();
        List<Path> files = suiteFiles(cases);
        for (Path path : files) {
            SuiteFile file = read(path, ids);
            tests.add(dynamicTest(file.name(), () -> run(file, totals)));
        }
        tests.add(dynamicTest("the suite at " + pin, () -> {
            String report = "conformance suite at " + pin + ": " + totals.files + " files, "
                    + counts(totals.run, totals.passed, totals.failed, totals.faults) + ", in "
                    + String.format("%.2f", (System.nanoTime() - start) / 1e9) + " s";
            System.out.println(report);
            // A run that filtered out a file's test would otherwise total a part of the suite as the whole.
            if (totals.files != files.size() || totals.failed > 0 || totals.faults > 0) {
                fail(report + (totals.files != files.size() ? " of the " + files.size() + " the suite holds" : ""));
            }
            assertEquals(new TreeSet<>(EXPECTED.keySet()), families(files), "the families of the suite");
            assertEquals(totals.run, totals.passed + totals.failed, "the cases run, and those that passed or failed");
            assertEquals(EXPECTED.values().stream().mapToInt(Integer::intValue).sum(), totals.run, "the cases run");
        }));
        return tests;
    }

    private static Set<String> families(List<Path> files) {
        return files.stream().map(p -> family(p.getFileName().toString())).collect(Collectors.toCollection(TreeSet::new));
    }

    private static String family(String file) {
        return file.substring(0, file.length() - ".json".length());
    }

    /** What judging cases came to; a case is counted as run, and as passed or failed, once judged. */
    private record Judged(int run, int passed, List<String> failures) {
    }

    private static Judged judgeAll(List<Case> cases) {
        List<String> failures = new ArrayList<>();
        int run = 0;
        int passed = 0;
        for (Case c : cases) {
            List<String> differences = judge(c);
            run++;
            if (differences.isEmpty()) {
                passed++;
            } else {
                failures.add(c.id() + ": " + String.join("; ", differences));
            }
        }
        return new Judged(run, passed, failures);
    }

    private static void run(SuiteFile file, Totals totals) {
        Judged judged = judgeAll(file.cases());
        List<String> failures = judged.failures();
        totals.files++;
        totals.run += judged.run();
        totals.passed += judged.passed();
        totals.failed += failures.size();
        totals.faults += file.faults().size();
        if (!file.faults().isEmpty() || !failures.isEmpty()) {
            StringBuilder report = new StringBuilder(file.name() + ": "
                    + counts(judged.run(), judged.passed(), failures.size(), file.faults().size()));
            for (String fault : file.faults()) {
                report.append("\n  fault of the suite: ").append(fault);
            }
            for (String failure : failures) {
                report.append("\n  ").append(failure);
            }
            fail(report.toString());
        }
        assertEquals(EXPECTED.get(family(file.name())), judged.run(), "the cases of " + file.name() + " run");
    }

    // A reader that finds no difference passes every case, and no count of them shows it.
    @Test
    void aPlantedWrongAnswerFails() {
        List<Case> suite = suiteFiles(casesDirectory()).stream()
                .flatMap(path -> read(path, new HashMap<>()).cases().stream()).toList();
        Case accepted = first(suite, c -> c.refused() == null && !c.matches().isEmpty() && !c.rejects().isEmpty());
        Case refused = first(suite, c -> c.refused() != null && c.refused().position() != null
                && !LIMITS.containsKey(c.refused().description()));
        Case limited = first(suite, c -> c.refused() != null && LIMITS.containsKey(c.refused().description()));
        Case declined = first(suite, c -> c.refused() != null && c.refused().constraint() != null);
        Case noParser = first(suite, c -> c.refused() != null && c.refused().ofTheOptions());
        for (Case c : List.of(accepted, refused, limited, declined, noParser)) {
            assertEquals(new Judged(1, 1, List.of()), judgeAll(List.of(c)), c.id());
        }
        Refusal r = refused.refused();
        Refusal d = declined.refused();
        Refusal l = limited.refused();
        String other = d.constraint().equals("MIN_LENGTH") ? "MAX_LENGTH" : "MIN_LENGTH";
        Map<String, Case> planted = Map.ofEntries(
                entry("a match said to be a reject", accepting(accepted,
                        accepted.matches(), joined(accepted.rejects(), accepted.matches()))),
                entry("a reject said to be a match", accepting(accepted,
                        joined(accepted.matches(), accepted.rejects()), accepted.rejects())),
                entry("an accepted pattern said to be refused", refusing(accepted, r)),
                entry("an accepted pattern said to be refused for its length", refusing(accepted, d)),
                entry("a refusal said to be accepted", accepting(refused, List.of(), List.of())),
                entry("a description one off", refusing(refused,
                        new Refusal(false, null, r.description() + ".", r.position(), r.message()))),
                entry("a position one off", refusing(refused,
                        new Refusal(false, null, r.description(), r.position().add(BigInteger.ONE), r.message()))),
                entry("a message one off", refusing(refused,
                        new Refusal(false, null, r.description(), r.position(), r.message() + "."))),
                entry("a refusal said to be for its length", refusing(refused, d)),
                entry("a limit said to be accepted", accepting(limited, List.of(), List.of())),
                entry("a limit's position one off", refusing(limited,
                        new Refusal(false, null, l.description(), l.position().add(BigInteger.ONE), l.message()))),
                entry("a limit said to be of the syntax", refusing(limited, r)),
                entry("a refusal of the syntax said to be a limit", refusing(refused, l)),
                entry("a refusal for its length said to be accepted", accepting(declined, List.of(), List.of())),
                entry("a constraint of the other option", refusing(declined,
                        new Refusal(false, other, d.description(), null, d.message()))),
                entry("a length's description one off", refusing(declined,
                        new Refusal(false, d.constraint(), d.description() + ".", null, d.message()))),
                entry("a length's message one off", refusing(declined,
                        new Refusal(false, d.constraint(), d.description(), null, d.message() + "."))),
                entry("a refusal for its length said to be of the syntax", refusing(declined, r)),
                entry("options that make a parser, said to make none", refusing(declined, noParser.refused())),
                entry("options that make no parser, said to make one", accepting(noParser, List.of(), List.of())));
        planted.forEach((what, c) -> {
            Judged judged = judgeAll(List.of(c));
            assertEquals(List.of(1, 0, 1), List.of(judged.run(), judged.passed(), judged.failures().size()), what);
        });
    }

    private static Case first(List<Case> suite, Predicate<Case> pick) {
        return suite.stream().filter(pick).findFirst().orElseThrow();
    }

    private static List<String> joined(List<String> first, List<String> last) {
        return Stream.concat(first.stream(), last.stream()).toList();
    }

    private static Case refusing(Case c, Refusal refused) {
        return new Case(c.id(), c.pattern(), c.shared(), c.options(), refused, null, null);
    }

    private static Case accepting(Case c, List<String> matches, List<String> rejects) {
        return new Case(c.id(), c.pattern(), c.shared(), c.options(), null, matches, rejects);
    }

    private static String counts(int run, int passed, int failed, int faults) {
        return run + " cases run, " + passed + " passed, " + SKIPPED + " skipped, " + failed + " failed, " + faults
                + " faults";
    }

    // Judging

    private static List<String> judge(Case c) {
        Refusal expected = c.refused();
        IRegexParser parser = null;
        if (c.options() != null) {
            try {
                parser = parser(c);
            } catch (IRegexConstraintException e) {
                return List.of("making the parser raised " + e);
            } catch (IllegalArgumentException e) {
                return expected != null && expected.ofTheOptions() ? List.of()
                        : List.of("its options make no parser, and the case has one: " + e);
            } catch (RuntimeException e) {
                return List.of("making the parser raised " + e);
            }
        }
        if (expected != null && expected.ofTheOptions()) {
            return List.of("its options make a parser, and the case has none");
        }
        IRegex regex;
        try {
            if (parser != null) {
                regex = parser.parse(c.pattern());
            } else {
                regex = c.shared() ? IRegex.parse(c.pattern(), SHARED) : IRegex.parse(c.pattern());
            }
        } catch (IRegexConstraintException e) {
            if (expected == null || expected.constraint() == null) {
                return List.of("refused for its length, and the case does not: " + show(e.getMessage()));
            }
            List<String> differences = new ArrayList<>();
            if (!e.constraint().name().equals(expected.constraint())) {
                differences.add("constraint " + e.constraint() + ", expected " + expected.constraint());
            }
            if (!e.description().equals(expected.description())) {
                differences.add("description " + show(e.description()) + ", expected " + show(expected.description()));
            }
            if (!e.getMessage().equals(expected.message())) {
                differences.add("message " + show(e.getMessage()) + ", expected " + show(expected.message()));
            }
            return differences;
        } catch (IRegexSyntaxException e) {
            if (expected == null || expected.position() == null) {
                return List.of("refused as no I-Regexp, and the case does not: " + show(e.getMessage()));
            }
            if (LIMITS.containsKey(expected.description())) {
                return List.of("refused as no I-Regexp, and the case refuses it for the limit "
                        + LIMITS.get(expected.description()) + ": " + show(e.getMessage()));
            }
            return positioned(e.description(), e.position(), e.getMessage(), expected);
        } catch (IRegexLimitException e) {
            if (expected == null || expected.position() == null) {
                return List.of("refused for a limit, and the case does not: " + show(e.getMessage()));
            }
            Limit limit = LIMITS.get(expected.description());
            if (limit == null) {
                return List.of("refused for a limit, and the case refuses it as no I-Regexp: " + show(e.getMessage()));
            }
            List<String> differences = new ArrayList<>();
            if (e.limit() != limit) {
                differences.add("limit " + e.limit() + ", expected " + limit);
            }
            if (e.bound() != BOUNDS.get(limit)) {
                differences.add("bound " + e.bound() + ", expected " + BOUNDS.get(limit));
            }
            differences.addAll(positioned(e.description(), e.position(), e.getMessage(), expected));
            return differences;
        } catch (RuntimeException | StackOverflowError e) {
            return List.of("parsing raised " + e);
        }
        if (expected != null) {
            return List.of("accepted, and the case refuses it with " + show(expected.message()));
        }
        List<String> differences = new ArrayList<>();
        verdicts(regex, c.matches(), true, "matches", differences);
        verdicts(regex, c.rejects(), false, "rejects", differences);
        return differences;
    }

    private static List<String> positioned(String description, int position, String message, Refusal expected) {
        List<String> differences = new ArrayList<>();
        if (!description.equals(expected.description())) {
            differences.add("description " + show(description) + ", expected " + show(expected.description()));
        }
        if (!BigInteger.valueOf(position).equals(expected.position())) {
            differences.add("position " + position + ", expected " + expected.position());
        }
        if (!message.equals(expected.message())) {
            differences.add("message " + show(message) + ", expected " + show(expected.message()));
        }
        return differences;
    }

    private static IRegexParser parser(Case c) {
        IRegexParser.Builder builder = IRegex.parser();
        if (c.options().minLength() != null) {
            builder.minLength(c.options().minLength());
        }
        if (c.options().maxLength() != null) {
            builder.maxLength(c.options().maxLength());
        }
        if (c.shared()) {
            builder.generalCategory(SHARED);
        }
        return builder.build();
    }

    private static void verdicts(IRegex regex, List<String> inputs, boolean expected, String list,
                                 List<String> differences) {
        for (int i = 0; i < inputs.size(); i++) {
            String input = inputs.get(i);
            String which = list + "[" + i + "] " + shortened(input);
            try {
                if (regex.matches(input) != expected) {
                    differences.add(which + (expected ? " does not match" : " matches"));
                }
            } catch (RuntimeException | StackOverflowError e) {
                differences.add(which + ": matching raised " + e);
            }
        }
    }

    @Test
    void theSharedSourceGivesU10FFFFPdAsTheSuiteWorksIt() {
        assertEquals(Character.DASH_PUNCTUATION, SHARED.applyAsInt(0x10FFFF));
    }

    // Reading the shape of a file

    private static SuiteFile read(Path path, Map<String, String> ids) {
        String name = path.getFileName().toString();
        List<String> faults = new ArrayList<>();
        List<Case> cases = new ArrayList<>();
        SuiteFile file = new SuiteFile(name, faults, cases);
        if (!Files.isRegularFile(path)) {
            faults.add(name + " is not a regular file");
            return file;
        }
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(path);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            faults.add("the file is not UTF-8");
            return file;
        }
        asciiAlone(bytes, faults);
        Object top;
        try {
            top = Json.parse(text);
        } catch (IllegalArgumentException e) {
            faults.add("the file is not JSON: " + e.getMessage());
            return file;
        }
        if (!(top instanceof Map<?, ?> object)) {
            faults.add("the file is " + kind(top) + ", not an object");
            return file;
        }
        keys(object, Set.of("family", "about", "cases"), Set.of(), "the file", faults);
        String family = family(name);
        Object familyValue = object.get("family");
        if (familyValue != null && !family.equals(familyValue)) {
            faults.add("its family is " + describe(familyValue) + ", not \"" + family + "\", its name");
        }
        Object about = object.get("about");
        if (about != null && !(about instanceof String)) {
            faults.add("its about is " + kind(about) + ", not a string");
        }
        Object list = object.get("cases");
        if (list != null && !(list instanceof List<?>)) {
            faults.add("its cases is " + kind(list) + ", not an array");
        }
        if (list instanceof List<?> elements) {
            for (int i = 0; i < elements.size(); i++) {
                Case c = readCase(elements.get(i), "cases[" + i + "]", family, name, ids, faults);
                if (c != null) {
                    cases.add(c);
                }
            }
        }
        return file;
    }

    private static void asciiAlone(byte[] bytes, List<String> faults) {
        int line = 1;
        int column = 1;
        for (byte b : bytes) {
            if (b == '\n') {
                line++;
                column = 1;
                continue;
            }
            if (b < 0x20 || b > 0x7E) {
                faults.add(String.format("byte 0x%02X at line %d, column %d is neither printable ASCII nor a line feed",
                        b & 0xFF, line, column));
                return;
            }
            column++;
        }
    }

    /** The case, or null when it has a fault, which is added to {@code faults} and leaves it unjudged. */
    private static Case readCase(Object value, String where, String family, String file, Map<String, String> ids,
                                 List<String> faults) {
        if (!(value instanceof Map<?, ?> object)) {
            faults.add(where + " is " + kind(value) + ", not an object");
            return null;
        }
        int before = faults.size();
        if (object.get("id") instanceof String id) {
            where = where + " (" + id + ")";
            if (!id.startsWith(family + ".") || !NAME.matcher(id.substring(family.length() + 1)).matches()) {
                faults.add(where + ": its id is not of the form " + family + ".NAME");
            }
            String first = ids.putIfAbsent(id, file);
            if (first != null) {
                faults.add(where + ": the id appears twice in the suite, the first time in " + first);
            }
        } else if (object.containsKey("id")) {
            faults.add(where + ": its id is " + kind(object.get("id")) + ", not a string");
        }
        keys(object, Set.of("id", "pattern"), Set.of("categories", "options", "refused", "accepted"), where, faults);
        String pattern = object.containsKey("pattern") ? text(object.get("pattern"), where + ": its pattern", faults)
                : null;
        Object categories = object.get("categories");
        if (object.containsKey("categories") && !"shared".equals(categories)) {
            faults.add(where + ": its categories is " + describe(categories) + ", and only \"shared\" is admitted");
        }
        Options options = object.containsKey("options") ? options(object.get("options"), where + ": its options", faults)
                : null;
        boolean isRefused = object.containsKey("refused");
        boolean isAccepted = object.containsKey("accepted");
        if (isRefused == isAccepted) {
            faults.add(where + (isRefused ? " holds both refused and accepted" : " holds neither refused nor accepted"));
        }
        Refusal refused = isRefused ? refusal(object.get("refused"), where + ": its refused", faults) : null;
        if (refused != null && refused.ofTheOptions() && !object.containsKey("options")) {
            faults.add(where + " is refused for its options, and holds none");
        }
        List<String> matches = null;
        List<String> rejects = null;
        if (isAccepted) {
            if (object.get("accepted") instanceof Map<?, ?> accepted) {
                keys(accepted, Set.of("matches", "rejects"), Set.of(), where + ": its accepted", faults);
                matches = texts(accepted.get("matches"), where + ": its matches", faults);
                rejects = texts(accepted.get("rejects"), where + ": its rejects", faults);
            } else {
                faults.add(where + ": its accepted is " + kind(object.get("accepted")) + ", not an object");
            }
        }
        if (faults.size() > before) {
            return null;
        }
        return new Case((String) object.get("id"), pattern, categories != null, options, refused, matches,
                rejects);
    }

    private static Options options(Object value, String where, List<String> faults) {
        if (!(value instanceof Map<?, ?> object)) {
            faults.add(where + " is " + kind(value) + ", not an object");
            return null;
        }
        keys(object, Set.of(), Set.of("min_length", "max_length"), where, faults);
        if (object.isEmpty()) {
            faults.add(where + " holds no key");
        }
        return new Options(length(object, "min_length", where, faults), length(object, "max_length", where, faults));
    }

    private static Integer length(Map<?, ?> options, String key, String where, List<String> faults) {
        if (!options.containsKey(key)) {
            return null;
        }
        if (options.get(key) instanceof BigInteger n && n.bitLength() < Integer.SIZE) {
            return n.intValue();
        }
        faults.add(where + ": its " + key + " is " + describe(options.get(key)) + ", not an integer of 32 bits");
        return null;
    }

    /** One of the three forms, told apart by the keys {@code options} and {@code constraint}. */
    private static Refusal refusal(Object value, String where, List<String> faults) {
        if (!(value instanceof Map<?, ?> object)) {
            faults.add(where + " is " + kind(value) + ", not an object");
            return null;
        }
        if (object.containsKey("options")) {
            keys(object, Set.of("options"), Set.of(), where, faults);
            if (!Boolean.TRUE.equals(object.get("options"))) {
                faults.add(where + ": its options is " + describe(object.get("options")) + ", not true");
            }
            return new Refusal(true, null, null, null, null);
        }
        boolean constrained = object.containsKey("constraint");
        keys(object, Set.of("description", constrained ? "constraint" : "position", "message"), Set.of(), where, faults);
        Object constraint = object.get("constraint");
        if (constrained && !"MIN_LENGTH".equals(constraint) && !"MAX_LENGTH".equals(constraint)) {
            faults.add(where + ": its constraint is " + describe(constraint) + ", neither MIN_LENGTH nor MAX_LENGTH");
            return null;
        }
        Object description = object.get("description");
        Object position = object.get("position");
        Object message = object.get("message");
        boolean good = true;
        if (description != null && !(description instanceof String)) {
            faults.add(where + ": its description is " + kind(description) + ", not a string");
            good = false;
        }
        if (position != null && !(position instanceof BigInteger)) {
            faults.add(where + ": its position is " + kind(position) + ", not an integer");
            good = false;
        }
        if (message != null && !(message instanceof String)) {
            faults.add(where + ": its message is " + kind(message) + ", not a string");
            good = false;
        }
        return good ? new Refusal(false, (String) constraint, (String) description, (BigInteger) position, (String) message)
                : null;
    }

    private static List<String> texts(Object value, String where, List<String> faults) {
        if (value == null) {
            return null;
        }
        if (!(value instanceof List<?> list)) {
            faults.add(where + " is " + kind(value) + ", not an array");
            return null;
        }
        List<String> texts = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            texts.add(text(list.get(i), where + "[" + i + "]", faults));
        }
        return texts;
    }

    /**
     * A text value: a string holding no lone surrogate, or, exactly when the text holds one, the array of its code
     * points. Either way round is a fault: a reader that took both forms anywhere would pass a suite it misreads.
     */
    private static String text(Object value, String where, List<String> faults) {
        if (value instanceof String s) {
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (Character.isHighSurrogate(c) && i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1))) {
                    i++;
                } else if (Character.isSurrogate(c)) {
                    faults.add(String.format("%s is a string holding the lone surrogate U+%04X, which only an array"
                            + " of code points may hold", where, (int) c));
                    return null;
                }
            }
            return s;
        }
        if (!(value instanceof List<?> list)) {
            faults.add(where + " is " + kind(value) + ", neither a string nor an array of code points");
            return null;
        }
        int[] codePoints = new int[list.size()];
        boolean lone = false;
        for (int i = 0; i < list.size(); i++) {
            Object element = list.get(i);
            if (!(element instanceof BigInteger n) || n.signum() < 0 || n.compareTo(BigInteger.valueOf(0x10FFFF)) > 0) {
                faults.add(where + "[" + i + "] is " + describe(element) + ", not a code point from 0 to 0x10FFFF");
                return null;
            }
            codePoints[i] = n.intValue();
            if (i > 0 && codePoints[i - 1] >= 0xD800 && codePoints[i - 1] <= 0xDBFF
                    && codePoints[i] >= 0xDC00 && codePoints[i] <= 0xDFFF) {
                faults.add(where + " holds a high surrogate followed by a low one, which a UTF-16 string would read as"
                        + " one code point");
                return null;
            }
            lone |= codePoints[i] >= 0xD800 && codePoints[i] <= 0xDFFF;
        }
        if (!lone) {
            faults.add(where + " is an array holding no lone surrogate, which is written as a string");
            return null;
        }
        return new String(codePoints, 0, codePoints.length);
    }

    private static void keys(Map<?, ?> object, Set<String> required, Set<String> optional, String where,
                             List<String> faults) {
        for (Object key : new TreeSet<>(object.keySet().stream().map(String.class::cast).toList())) {
            if (!required.contains(key) && !optional.contains(key)) {
                faults.add(where + " has the unknown key \"" + key + "\"");
            }
        }
        for (String key : new TreeSet<>(required)) {
            if (!object.containsKey(key)) {
                faults.add(where + " has no key \"" + key + "\"");
            }
        }
    }

    // Showing values in the report

    private static String kind(Object value) {
        if (value instanceof Map<?, ?>) {
            return "an object";
        } else if (value instanceof List<?>) {
            return "an array";
        } else if (value instanceof String) {
            return "a string";
        } else if (value instanceof BigInteger) {
            return "an integer";
        } else if (value instanceof Number) {
            return "a number with a fraction or an exponent";
        } else if (value instanceof Boolean) {
            return "a boolean";
        }
        return "null";
    }

    private static String describe(Object value) {
        return value instanceof String s ? show(s) : value instanceof BigInteger n ? n.toString() : kind(value);
    }

    private static String shortened(String s) {
        int length = s.codePointCount(0, s.length());
        return length <= 80 ? show(s) : show(s.substring(0, s.offsetByCodePoints(0, 80))) + "... (" + length
                + " code points)";
    }

    /** {@code s} in double quotes, every character but printable ASCII as {@code \}{@code uXXXX}: a report is ASCII. */
    private static String show(String s) {
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (c >= 0x20 && c <= 0x7E) {
                out.append(c);
            } else {
                out.append(String.format("\\u%04X", (int) c));
            }
        }
        return out.append('"').toString();
    }

    private static String commitIn(Path file, String name) {
        String content = readString(file);
        String commit = content.endsWith("\n") ? content.substring(0, content.length() - 1) : content;
        if (!COMMIT.matcher(commit).matches()) {
            throw new AssertionError(name + " does not hold one line naming a full commit id: " + show(content));
        }
        return commit;
    }

    private static String readString(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
