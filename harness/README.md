# Harness

Programs that measure the library and check it against independent readings of RFC 9485. They are no part of the
build, use only the public API, and hold no assertion a test should hold: a behaviour worth pinning is a test under
`src/test`.

```
harness/run.sh <Class> [java options...] [-- program arguments...]
```

The script compiles the library and every program here, then runs the named class on the JDK `JAVA_HOME` names. A
result on Java 21 and one on the latest Java are two runs.

## Probes (`probe/`)

Each prints a count of disagreements that is 0 on a correct library.

| Program | What it checks | Run | Reads clean as |
|---|---|---|---|
| `Abnf` | The parser against a recognizer written from the RFC's grammar alone: every pattern up to five symbols of a 20-symbol alphabet, then 2,000,000 random ones | `run.sh Abnf` | `disagreements 0` |
| `Grammar` | Expected accept or refuse for each production: escapes, characters in and out of a class, `-` at each place in a class, quantifiers, all category names | `run.sh Grammar` | `FAILS 0` |
| `Diffmatch` | Matching against `java.util.regex` over 200,000 random patterns, each translated and tried on 20 inputs | `run.sh Diffmatch` | `mismatches 0` |
| `Conc` | One `IRegex` shared by 16 threads | `run.sh Conc` | `wrong answers: 0` |
| `Depth` | The deepest nesting and the widest class, alternation and sequence that parse and match without a stack overflow | `run.sh Depth -Xss256k` | every size `1048576`, or a refusal |
| `Hostile` | Time and heap for patterns built to be expensive; `-Dx=` picks one of `zero`, `zeronest`, `nest`, `nestmatch`, `class`, `classmem`, `matchtime`, `classtime`, `long`, `empty`, `msg` | `run.sh Hostile -Dx=matchtime -Dn=1000` | times in milliseconds, no `THREW` |

`Abnf` counts apart the patterns the library refuses by a rule the grammar does not state (a range or a quantity out
of order, a pattern over the expansion limit).

## Benchmarks (`bench/`)

Each takes a label as its first argument and prints it at the start of every line, with the Java version, so that runs
of two builds can be put side by side. `Grid` holds the patterns and inputs they share.

| Program | What it measures | Run |
|---|---|---|
| `AllocBench` | Bytes allocated per `matches` call for each pattern and input: `first` (the first call in a fresh JVM, and the parse), `cold` (run it under `-Xint`), `warm` | `run.sh AllocBench -- now warm` |
| `TimeBench` | Nanoseconds per `matches` call, median of five batches after a warm-up over every pattern | `run.sh TimeBench -Xms2g -Xmx2g -- now` |
| `LimitTime` | Seconds per 1,000 characters for a program at the expansion limit: the worst case the README quotes | `run.sh LimitTime -- now` |
| `ParseCost` | Time to parse patterns of few character tests and many instructions, which the closures taken at build could make expensive | `run.sh ParseCost -- now` |
| `Contention` | Calls a second with 1, 4 and 16 platform threads on one `IRegex`, then 10,000 virtual threads; the second argument is a pattern of `Grid` | `run.sh Contention -- now ident` |
| `Retained` | Heap that stays reachable between calls, per thread and per `IRegex` | `run.sh Retained -- now` |
| `ScratchCheck` | Whether a match leaves anything on its thread after the category source throws, and whether the library's class loader is collected while a pool thread that matched lives on; the second argument is the library's classes | `run.sh ScratchCheck -- now build/classes/java/main` |

A timing is a statement about one machine on one day. Compare two builds in the same session, several JVMs each, and
report the spread with the figure.

## Matchers that lost (`variants/`)

Three ways of matching that were measured and not adopted, as patches to `NfaProgram` and its tests. Each applies to
the commit imported from `litterat/ltr8-io-tson-java@e398461a`, where the package was still `io.ltr8.regex`:

```
git worktree add ../iregex-variant "$(git log --format=%H --grep='@e398461a' main)"
cd ../iregex-variant && git apply ../ltr8-iregex-java/harness/variants/variant-A.patch
```

| Patch | The idea | Why it lost |
|---|---|---|
| `variant-A` | Thread lists and closure stack that grow with what a match reaches | A program at the limit took about three times as long: 0.48 to 1.5 seconds per 1,000 characters |
| `variant-B` | Scratch arrays kept by each platform thread, with a busy mark for a match within a match | Five invariants to hold (re-entrancy, a source that throws, virtual threads, class unloading, retained heap) for what matching by sets of bits gives small patterns with none |
| `variant-Bnaive` | The same without the busy mark | A category source that matches on the same thread fails with `ArrayIndexOutOfBoundsException`; `ReentrantMatchTest` is the test it fails |
