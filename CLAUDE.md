# ltr8-iregex — RFC 9485 I-Regexp

A Java library, `io.ltr8.iregex`: `IRegexParser` judges a pattern's length, `PatternReader` reads the pattern into a
tree, and `NfaProgram` compiles the tree and matches whole strings against it without backtracking. Never delegate to
`java.util.regex`: it is a laxer superset and not ReDoS-safe.

Its runtime dependencies are of the ltr8 family alone. It has one, ltr8-unicode-units (`io.ltr8:ltr8-unicode-units`,
module `io.ltr8.unicode.units`): a pattern's length in code points, and a code point's `U+` name, are
that library's, and this one holds no copy of them. Where the JDK answers one of those questions alike and faster,
ltr8-unicode-units takes the JDK's answer itself; this library does not go round it. A match steps through its input
with the JDK's own `Character.codePointAt`, which is the units library's step over a whole text.

`README.md` is the account a consumer reads. Outstanding work is the hub's issues, and this repository keeps no list
of its own.

This repository is the Java port of the ltr8-iregex project, one library in several languages, managed from its hub,
`../ltr8-iregex` (`ltr8-io/ltr8-iregex`), whose `CLAUDE.md` describes the flow across repositories. The hub holds what
every port shares: the issues, the conformance suite (`conformance/`), each public name in each language
(`docs/surface.md`), the differences between ports that are deliberate (`docs/differences.md`), how a port is added
(`docs/adding-a-port.md`) and the rules of a release (`docs/releasing.md`).

- **No port is the reference; RFC 9485 is.** Every port refuses the same patterns at the same position with the same
  description and message, and matches the same strings, but for the deliberate differences `docs/differences.md`
  lists, and a difference is deliberate only where it is listed there. Two ports that differ are settled by reading
  the RFC, never by what another port answers, and the reading is quoted in the issue. The conformance suite finds a
  disagreement and does not say which port is wrong.
- **A change starts from an issue at the hub**, which commits and pull requests reference as
  `Refs ltr8-io/ltr8-iregex#N` and never close: the hub closes an issue, by the rule of its `CLAUDE.md`, Issues.
  Issues are off in this repository, and third parties cannot open pull requests here: a change is made across
  every port at once. A change of prose alone, the README, this file or a comment, goes through a pull request like
  any other, needs no issue at the hub, and does not move the project version.
- **The ports agree on `MAJOR.MINOR`, and the patch is this port's own** (ltr8-io/ltr8-io-standards#70). Every port at
  `X.Y` behaves as the conformance suite at `X.Y` says, which is the hub at the tag `vX.Y.0`, but for the deliberate
  differences `docs/differences.md` lists. A minor or major version changes what a caller sees, and its release here
  is part of a release of every port together, on the owner's word. A patch fixes this port alone: a defect against
  the suite, the cost, the build, or packaging that Java alone needs and that breaks no dependent. It changes no
  verdict the suite asks for, moves no other port's number, and is released here alone, on the owner's word for it. A
  prerelease, `-SNAPSHOT`, is this port's own and claims no alignment.

The library was developed as the module `ltr8-regex` of the TSON Java implementation, and was the project's first
port: the others were first written beside it. A commit imported from TSON carries an `Imported-from:` trailer naming
the original, and the issue and pull-request numbers in its message are that repository's
(`litterat/ltr8-io-tson-java#N`).

## Build

```
scripts/fetch-suite.sh           # the conformance suite at the hub commit SUITE_PIN names, into .suite/
./gradlew build                  # compiles, generates the Javadoc (doclint) and runs the tests
./gradlew test --tests "io.ltr8.iregex.RefusalPositionTest"
./gradlew publishToMavenLocal    # unsigned, and needs no key
scripts/check-line-length.sh     # lines this working tree adds over 125 characters
```

The build compiles for Java 21 on whichever JDK runs it. The tests run on that JDK, so a change is tested on Java 21
and on the newest released Java, not an early-access build, by running the build under each (`JAVA_HOME`).

The tests include the project's conformance suite, which `ConformanceSuiteTest` reads from `.suite/cases/`: the hub's
`conformance/cases/` at the commit `SUITE_PIN` names, whose `README.md` is the contract the reader is written to.
`scripts/fetch-suite.sh` fetches it, from the sibling `../ltr8-iregex` when that holds the commit and otherwise from
GitHub, replaces a `.suite/` at another commit and leaves one at the pin alone. CI runs it before the build. Without
`.suite/`, or with `.suite/PIN` other than `SUITE_PIN`, the reader fails and says to run the script; it never skips.
`.suite/` is ignored by git and is in no jar. The reader parses the suite with `Json`, a strict JSON reader in the test
sources (`JsonTest`), since the JDK has none and JUnit stays the tests' one dependency.

JDKs on the development machine are installed with SDKMAN, one directory a version under
`~/.sdkman/candidates/java/` (list it for what is there): `JAVA_HOME=~/.sdkman/candidates/java/<version> ./gradlew build`.

`harness/` holds programs that are no part of the build: the benchmarks behind the README's time and allocation
figures, and probes that check the parser against an independent reading of the grammar, the matcher against
`java.util.regex`, and both against the samples of Quamina, another implementation. `harness/README.md` says how to
run each.

## Shipping a change

Every change reaches `main` through a pull request, prose included, and nothing is committed to `main` directly.
`main` is protected: it requires a pull request and the checks `Java 21` and `Java 27`, CI's jobs by the names its
matrix gives them, and it refuses a force push and its own deletion. The checks required move when the matrix does.

A commit to a branch waits for nothing. A release waits for the owner's word, its tag and its publishing (Releasing),
and so does a change of the repository's settings, the checks `main` requires among them. Nothing else waits, and the
word for one of these is not the word for the next.

1. The hub issue the work starts from (`gh issue view <n> -R ltr8-io/ltr8-iregex`), or a new one there
   (`gh issue create -R ltr8-io/ltr8-iregex`): the defect or the goal, with its reproduction. The issue is the record
   of why. A change of prose alone, the README, this file or a comment, needs none.
2. A branch off an up-to-date `main`.
3. The checks below, all passing, before the pull request is opened.
4. Where there is an issue, each commit's message names it on a line `Refs ltr8-io/ltr8-iregex#N`, before any
   trailer such as a co-author's, and the pull request names it the same way. Never a closing keyword (`Closes`,
   `Fixes`): the hub closes the issue, by its own rule.
5. `git push -u origin <branch>`, then `gh pr create --base main`.
6. A CI result is believed only once it is matched to the head commit's SHA. `gh pr checks --watch` can return at once
   with the previous commit's finished run:

   ```
   SHA=$(git rev-parse HEAD)
   gh run list --branch "$(git branch --show-current)" --json headSha,databaseId,status,conclusion \
     --jq ".[] | select(.headSha == \"$SHA\")"
   gh run watch <id> --exit-status        # never piped: a pipe reports the last command's status
   gh run view <id> --json headSha,status,conclusion
   ```

7. A pull request of code is assessed by an agent that did not write it, given the project and the pull request and
   nothing else: not the writer's session, nor the manager's brief or conclusions. A finding goes back to the writer,
   and the pull request is assessed again. A pull request of documentation alone needs no assessment.
8. The manager merges it, once its assessment is clean and its checks passed, with a merge commit:
   `gh pr merge <n> --merge`. One of documentation alone merges once its checks passed. The hub issue links the
   pull request.
9. After the merge, the manager deletes the merged branch, on GitHub and in the local clone, and only once
   `origin/main` holds it. `git branch -d` alone is no guard: the branch tracks `origin/<branch>` from step 5, and
   `-d` deletes a branch merged to its upstream but not to `main` with only a warning. So each deletion waits for a
   list of the branches `origin/main` has merged to name the branch:

   ```
   git fetch --prune origin && git switch main && git pull --ff-only
   B=<branch>
   test -n "$(git branch -r --merged origin/main --list "origin/$B")" && git push origin --delete "$B"
   test -n "$(git branch --merged origin/main --list "$B")" && git branch -d "$B"
   ```

   An unmerged branch is in neither list, so neither deletion runs, and each of the last two lines exits 1. The merge
   commit keeps a branch's history on `main`. By the time the hub issue is closed, no branch merged for it is left.

The checks before a pull request is opened:

- `scripts/fetch-suite.sh`, then `./gradlew build` and `./gradlew publishToMavenLocal` on Java 21 and on the newest
  released Java installed, not an early-access build, `JAVA_HOME` set to each, as CI runs 21 and the newest released
  Java. The build compiles for 21 whichever JDK runs it, runs Javadoc under doclint, so a dangling `{@link}` fails
  it, and runs the tests, the conformance suite among them, on that JDK. The count of tests that ran comes from
  `build/test-results`, not the last line of the output.
- A fix's test fails without the fix: undo the change to the main code in the working tree, run the new test and see
  it fail, then restore the change. The pull request says this was done. A test that passes either way guards nothing.
- `scripts/check-line-length.sh main` reports no line the branch adds over 125 characters. A long line already in a
  touched file is not the change's to fix.
- The comments of every edited file say why, never what (Conventions): those the edit made untrue or needless are
  deleted, and none describes the change.
- `README.md` says what the library now does. A change a caller can see changes the README in the same pull request:
  the public types, the limits, the refusals, the figures for time and allocation.
- `CHANGELOG.md` has an entry for a change a user of the library sees, under the next version's heading,
  `## <version> (unreleased)`, naming its hub issue. What breaks comes first. A change to the tests, the build or the
  documents alone has none.
- The invariants below hold, each still naming the test that holds it, and change only where an invariant changed.
- A change to how `NfaProgram` matches is measured before and after with `harness/` (`AllocBench`, `TimeBench`,
  `LimitTime`) on both Javas, and a figure the README or this file quotes is restated if it moved.
- The hub's open issues are swept (`gh issue list -R ltr8-io/ltr8-iregex`): of each, not only the one the work started
  from, whether the branch settles it or makes it false. The pull request names each it settles; closing them is the
  hub's.

## Releasing

A release goes to Maven Central as one signed archive, and once published it is permanent: a release waits for the
owner's word for that version, its tag and its publishing alike, and publishing is the owner's own act. A minor or
major version is the project's, set at the hub, and every port releases it together, by the rules of the hub's
`docs/releasing.md`, a port with nothing to change included. A patch is this port's own: it is released here alone, by
the same steps, and moves no other port's number. A prerelease is this port's own too, and claims no alignment. Only
Gradle's own plugins take part; the upload is `curl`.

1. A pull request, by Shipping a change, sets `version` in `build.gradle.kts` to the release and puts the day in
   place of `(unreleased)` in that version's heading of `CHANGELOG.md`, and on the owner's word its merge commit is
   tagged `v<version>`. The day is the one Maven Central publishes the version on, and is corrected where it turns out
   another.
2. `./gradlew centralBundle`, on that tag, makes `build/central/ltr8-iregex-<version>-central-bundle.zip`: the jars,
   the POM and the module metadata, each with its signature and checksums. It refuses a snapshot. The signer is the
   `gpg` on the path, with its default key or the one `signing.gnupg.keyName` names in `~/.gradle/gradle.properties`.
   A machine with no keyring passes the private key, ascii-armoured, in `ORG_GRADLE_PROJECT_signingKey` and its
   passphrase in `ORG_GRADLE_PROJECT_signingPassword`.
3. `scripts/upload-central-bundle.sh <the zip>` uploads it, with a Central Portal user token in
   `CENTRAL_TOKEN_USERNAME` and `CENTRAL_TOKEN_PASSWORD`. Maven Central validates the bundle and holds it.
4. The owner publishes the held deployment in the Central Portal. Nothing else publishes it.
5. A pull request sets `version` to the next snapshot, and the README's coordinates name the version released.

## Conventions

- Java 21, and no runtime dependency outside the ltr8 libraries: ltr8-unicode-units alone. JUnit (Jupiter) for tests
  only.
- **A comment says why, never what.** The code says what it does and a test's name says what must hold. A comment
  earns its place with the invariant a reader would break or the reason the obvious alternative is wrong. Present
  tense, current contract: no dates, no "used to", no "no longer". An edit deletes the comments it makes untrue.
- Public API (`IRegex`, `IRegexParser` and the refusals) is the one place a comment says what: what a caller may
  pass and what comes back. Javadoc and the README describe RFC 9485 in words that read without the RFC, with no
  section numbers.
- A behaviour is pinned by a test that asserts results exactly, and a fix's test is shown to fail without the fix.
- Lines are at most 125 characters, comments and code; a Markdown table row or a line holding a URL may run longer,
  as `scripts/check-line-length.sh` allows. Java and Kotlin indent by four spaces, Markdown, shell and YAML by two.
  Files are UTF-8 with LF line ends and a final newline, and carry no trailing whitespace but in Markdown, where it
  can end a line. The Gradle wrapper's files, `gradlew` and `gradlew.bat` among them, are Gradle's own and exempt:
  `gradlew.bat` has CRLF line ends, and both have longer lines and their own indents. `.editorconfig` states the same
  for an editor.
- No literal control, BOM, NEL, LS or PS character and no lone surrogate in source or tests: `\uXXXX` escapes.

## Invariants

Each is easy to break silently; the test that holds it is named.

- The port passes the project's conformance suite at the hub commit `SUITE_PIN` names, every case, skipping none: a
  Java string holds a lone surrogate (`ConformanceSuiteTest`). A failing case is a defect of the port or of the case,
  and either is a hub issue; neither the reader nor the case is bent to pass. Moving the pin is a change like any
  other, from a hub issue, and moves the number of cases of each family, which the reader asserts in `EXPECTED`.
- `\p{..}` is answered by the running JDK (`Character.getType`) unless the caller passes a source of categories in
  its constants: choosing a Java version chooses the Unicode version. The module carries no category table and
  neither detects nor reports a version; a test of a category uses a code point whose category is the same on every
  supported Java (`GeneralCategoryTest`). A source's answer that is no constant, or is `SURROGATE`, is an
  `IllegalArgumentException` from `matches` (`CategorySourceTest`).
- The module requires `java.base` and `io.ltr8.unicode.units` alone, neither transitively, since no type of the
  units library is in the surface (`IRegexTest.theModuleExportsTheOnePackageAndRequiresTheBaseAndUnicodeUnitsAlone`).
- The syntax tree (`RegexNode`, `RegexCategory`) is not exported; `IRegex`, `IRegexParser` with its `Builder`,
  `IRegexParserException`, `IRegexSyntaxException`, `IRegexConstraintException` with its `Constraint` and
  `IRegexLimitException` with its `Limit` are the only public types, with exactly the public members
  `IRegexTest.onlyIRegexItsParserAndItsExceptionsArePublic` lists.
- Every public parse judges the pattern's length first, in `IRegexParser.parse`, in code points, a lone surrogate
  one: 1,024 by default and 8,192 at most, as every bound of the ltr8 libraries' own counts (`PatternLengthTest`, and
  the conformance suite's `lengths` family). ltr8-unicode-units' `CodePoints.isShorterThan` and `isLongerThan` are the
  two checks, each a yes or a no, answered from the length in UTF-16 units where it settles them, and otherwise from at
  most 2n units for a bound of n. `IRegex.compile` judges no length: `IRegexParser` calls it, and so does a test that
  needs a pattern longer than any parser admits.
- `IRegexConstraintException` has no position. The three kinds of refusal extend the sealed `IRegexParserException`,
  which permits them alone, and none extends another (`IRegexTest`, `PatternLengthTest`). A switch over the base with no
  `default` compiles (`LimitRefusalTest`), so a fourth kind is a change a caller sees.
- The expansion, the nesting and a quantifier's count are limits, refused as `IRegexLimitException` with the bound
  each `Limit` holds, and never as syntax; a quantifier's bounds out of order are syntax. The conformance suite states
  them as syntax refusals by description, and `ConformanceSuiteTest.LIMITS` maps its README's `## The limits` onto the
  kind (`LimitRefusalTest`).
- `parse` judges the expansion limit and compiles; `matches` throws none of the parse's refusals. `NfaProgram.size`
  and its builder count alike, which `compile` checks on every pattern (`ExpansionLimitTest`).
- The builder walks each node once and makes a later copy of an atom by moving the first copy's instructions, never
  by walking it again, and skips the copies of an atom that emits nothing: compiling costs the tree and the
  instructions, never a quantity (`ExpansionLimitTest.anAtomThatCompilesToNothingCostsNothingToRepeat`). The split
  instruction before each optional copy of a range is emitted and counted whatever the atom, so `(){0,2147483647}` is
  refused as any atom's range would be, a verdict the conformance suite's `quantifiers` family states.
- Nothing recurses over the pattern: the parser keeps its open groups on a heap stack, and `Sizes`, `crossing` and
  the builder iterate. A recursive walk would fail the 256 KB-stack tests (`NestingLimitTest`, `SmallStack`).
- A class or category escape compiles once to a `CodePointSet` that every copy shares; a test is a binary search and
  at most one question to the category source, never a pass over the members (`CodePointSetTest`).
- A refusal holds nothing of the pattern, so that it is safe to log (ltr8-io/ltr8-io-standards#64): no message,
  description, accessor or cause holds a character of it or a value made from it, such as a quantifier's bounds or a
  category's name. A description names the kind of fault; the message adds the position, or a constraint's the bound
  passed (`RefusalHoldsNothingOfThePatternTest`). A caller who shows the pattern quotes it with
  `io.ltr8.unicode.units.Quote` itself.
- `IRegexSyntaxException.position()` and `IRegexLimitException.position()` are the code-point index of the first code
  point of the construct refused, a construct cut short by the end included (`RefusalPositionTest`,
  `LimitRefusalTest`).
- An input holding a lone surrogate matches no pattern, and the category source is never asked about one
  (`LoneSurrogateTest`).
- `NfaProgram`'s thread lists and closure stack are fixed at the program's size, which bounds them only while an
  epsilon instruction has at most two targets and is expanded at most once per closure (`ClosureStackTest`).
- A program of at most 256 stopping instructions and 1,024 in all is matched by sets of bits, its closures taken when
  built, and a larger one by thread lists; both must answer alike (`ClosureStackTest` runs each random pattern on
  both, `MatchPathTest` the boundary). Lifting the 1,024 makes building cost stopping instructions times program.
- `matches` keeps nothing between calls: a category source may match from within a match on the same thread
  (`ReentrantMatchTest`), which per-thread scratch would break.
- A match of a program of at most 64 stopping instructions allocates nothing (`MatchAllocationTest`). A program
  matched by thread lists allocates 16 bytes an instruction on each call, and that stands: growing the arrays with
  what a match reaches was measured at three times the worst case's time (0.48 to 1.5 seconds per 1,000 characters
  at the limit), and a match of such a program already costs a step an instruction for each character.
- Java 21: no language feature or API newer than 21. The build compiles with `--release 21`, which enforces it.
