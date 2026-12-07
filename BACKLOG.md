# Backlog — ltr8-iregex

Outstanding work on the library and nothing else: every entry is something someone could pick up. An item that ships
comes out entirely, and a won't-do is not an entry.

Both sections are what stands between the library and its first release: the rulings its owner has to make, then the
work, in the order it is best done.

## Rulings needed before the first release

Each is a choice the first release fixes. A ruling takes its entry out, and what it asks for joins the work below.

- [ ] **The first release's version and home.** The version is a placeholder, `0.1.0-SNAPSHOT`, and the artifact is
  `io.ltr8:ltr8-iregex`, named as the module and the package are. To settle: the version of the first release; the
  GitHub organisation and repository, which the POM's `url` and `scm` wait on; and where it publishes (Maven Central
  asks for signed artifacts and a POM naming scm and developers).

## Work before the first release, in order

- [ ] **Nothing builds a push or a pull request.** A workflow that runs `./gradlew build` on Java 21, the baseline,
  and on the latest Java, whose Unicode data the category tests must also hold on.
- [ ] **The jar carries no licence.** `LICENSE` and the IETF Trust's notice for the ABNF `IRegexParser` quotes are in
  the sources and the README, and the binary jar holds neither. Put both under `META-INF`.
- [ ] **Publishing.** The build publishes to the local Maven repository only. Add what the chosen repository asks for
  once the ruling above is made: signing, and a POM naming the url, the scm and the developers.
- [ ] **The TSON implementation holds a second copy.** `litterat/ltr8-io-tson-java` still builds this library as its
  module `ltr8-regex`, used by its `tson-atom` and `tson-schema`, so a change made in one place is missing from the
  other. When a version is published, that repository takes the dependency and drops the module.

## Defects

- [ ] **A refused `\P{..}` is reported as `\p{..}`.** `IRegex.parse("\\P{Foo}")` describes the refusal as
  `'\p{Foo}' is not a valid I-Regexp Unicode category`, quoting an escape the pattern does not hold. The description
  quotes what was written.
- [ ] **A message shows bidirectional controls raw.** `IRegexSyntaxException.getMessage()` escapes the control
  characters and the line separators of the pattern it quotes, and leaves U+202A to U+202E, U+2066 to U+2069, U+200E,
  U+200F and U+061C as they are, so a pattern can reorder how its own refusal reads in a log or a terminal. Escape
  them as the controls are, in `IRegexSyntaxException.show`.
