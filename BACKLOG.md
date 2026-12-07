# Backlog — ltr8-iregex

Outstanding work on the library and nothing else: every entry is something someone could pick up. An item that ships
comes out entirely, and a won't-do is not an entry.

## The first release

- [ ] **Nothing is on Maven Central.** The build makes the signed bundle of a release and a script uploads it
  (`CLAUDE.md`, Releasing), and neither has met Maven Central. The first release, 1.0.0 of `io.ltr8:ltr8-iregex`,
  waits on three things of its owner's: the namespace `io.ltr8` verified on the Central Portal, a signing key whose
  public half is on a keyserver, and a Portal user token.

## Defects

- [ ] **A refused `\P{..}` is reported as `\p{..}`.** `IRegex.parse("\\P{Foo}")` describes the refusal as
  `'\p{Foo}' is not a valid I-Regexp Unicode category`, quoting an escape the pattern does not hold. The description
  quotes what was written.
- [ ] **A message shows bidirectional controls raw.** `IRegexSyntaxException.getMessage()` escapes the control
  characters and the line separators of the pattern it quotes, and leaves U+202A to U+202E, U+2066 to U+2069, U+200E,
  U+200F and U+061C as they are, so a pattern can reorder how its own refusal reads in a log or a terminal. Escape
  them as the controls are, in `IRegexSyntaxException.show`.
