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
| `Quamina` | Accept or refuse for each sample pattern of [Quamina](https://github.com/timbray/quamina), a Go implementation of I-Regexp, and the strings each valid one is to match and not to match | `run.sh Quamina` | `disagreements 0` |
| `Conc` | One `IRegex` shared by 16 threads | `run.sh Conc` | `wrong answers: 0` |
| `Depth` | The deepest nesting and the widest class, alternation and sequence that parse and match without a stack overflow | `run.sh Depth -Xss256k` | every size `1048576`, or a refusal |
| `Hostile` | Time and heap for patterns built to be expensive; `-Dx=` picks one of `zero`, `zeronest`, `nest`, `nestmatch`, `class`, `classmem`, `matchtime`, `classtime`, `long`, `empty`, `msg` | `run.sh Hostile -Dx=matchtime -Dn=1000` | times in milliseconds, no `THREW` |

`Abnf` counts apart the patterns the library refuses by a rule the grammar does not state (a range or a quantity out
of order, a pattern over the expansion limit).

`Quamina` keeps no copy of the samples: every run fetches the latest `regexp_samples_test.go` from Quamina's main
branch, so that a sample added there is tried here, and says whether the file is still the one the program's comment
gives the counts of (993 patterns, 232 of them valid). `run.sh Quamina -- <file>` reads a file in its place. Quamina
writes the escape as `~`, which the program rewrites as `\`. The samples are wrong about the empty string for 61
patterns, as Quamina's own test allows: the program prints each as `sample wrong` and counts it apart, once
`java.util.regex` has sided with the library on it.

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
