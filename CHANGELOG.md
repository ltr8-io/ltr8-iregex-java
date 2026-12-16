# Changelog

What each version of `io.ltr8:ltr8-iregex` changed. Its `MAJOR.MINOR` is the project's, the same in every
port; its patch is this port's own.

## Unreleased

What breaks:

- **Three refusals are limits, not syntax errors**: a pattern that expands past 200,000 instructions, nests groups
  more than 1,000 deep, or has a quantifier's count past 2^31 - 1 is refused with the new `IRegexLimitException`,
  which a `catch` of `IRegexSyntaxException` does not catch. No option moves a limit, and the pattern may be an
  I-Regexp that another reader reads. Its `description()` and `position()` are those 1.0.0 gave the syntax error:
  `pattern expands to too many states to compile`, `groups are nested too deeply` and `quantifier is too large`. Its
  message, as a syntax error's in this version, is the description and the position and quotes nothing of the pattern:
  `pattern expands to too many states to compile (at position 1)`, where 1.0.0 gave `... (at position 1 in
  "a{200000}")`. Bounds out of order, `a{2,1}`, are syntax still
  ([#38](https://github.com/ltr8-io/ltr8-iregex/issues/38)).
- **`IRegexSyntaxException` is an `IllegalArgumentException`**, where 1.0.0 made it a `RuntimeException` alone: it and
  the other kinds extend the new sealed `IRegexParserException`. A `catch` of `IllegalArgumentException` now catches a
  syntax error too. Two forms that compile against 1.0.0 no longer compile, and javac refuses each: a
  `catch (IllegalArgumentException e)` placed before a `catch (IRegexSyntaxException e)` ("exception
  IRegexSyntaxException has already been caught"), and the multi-catch `IRegexSyntaxException | IllegalArgumentException`
  ("Alternatives in a multi-catch statement cannot be related by subclassing"). Drop the `IRegexSyntaxException`
  alternative, or catch it first ([#38](https://github.com/ltr8-io/ltr8-iregex/issues/38)).
- **A refusal serialized by 1.0.0 no longer deserializes.** Refusals are not meant to be serialized, and no serialized
  form is kept between versions ([#38](https://github.com/ltr8-io/ltr8-iregex/issues/38)).
- **A pattern longer than 1,024 code points is refused**, and 1.0.0 reads it. A parser made with a higher bound
  reads it, up to 8,192: `IRegex.parser().maxLength(8_192).build().parse(pattern)`. The refusal is the new
  `IRegexConstraintException`, an `IllegalArgumentException` that a `catch` of `IRegexSyntaxException` does not catch. A
  pattern longer than 8,192 is not read ([#18](https://github.com/ltr8-io/ltr8-iregex/issues/18)).
- **A refusal holds nothing of the pattern**, so that it is safe to log whatever the pattern holds
  ([#31](https://github.com/ltr8-io/ltr8-iregex/issues/31), ltr8-io/ltr8-io-standards#64). A message is the
  description and the position, as in `invalid I-Regexp escape (at position 0)`, where 1.0.0 quoted the pattern and
  its pieces; a refusal for a length is its description alone. A description names the kind of fault and no
  character, so these are reworded: `unexpected closing parenthesis`, `expected a closing parenthesis`,
  `expected an opening brace`, `expected a closing brace`, `trailing backslash`, `trailing backslash in character
  class`, `unexpected character where an atom was expected`, `invalid character inside a character class`,
  `invalid I-Regexp escape`, `invalid I-Regexp Unicode category`, `character range is out of order` and `quantifier
  bounds are out of order`; the others are as they were. A caller that compares a message compares the new wording, and
  one that shows the pattern quotes it itself, with ltr8-unicode-units' `io.ltr8.unicode.units.Quote`.
- **Removed: `IRegexSyntaxException.pattern()`**, which returned the pattern refused. A caller that needs the pattern
  keeps the one it passed to `parse`; compile again, and use that.

What else changes:

- Added: `IRegexParserException`, the sealed base of every refusal, which permits `IRegexSyntaxException`,
  `IRegexConstraintException` and `IRegexLimitException` alone, so that a switch over it needs no `default`. A new kind
  of refusal is a change a caller sees: it breaks such a switch
  ([#38](https://github.com/ltr8-io/ltr8-iregex/issues/38)).
- Added: `IRegexLimitException`, with `limit()`, of the enum `Limit`: `EXPANSION`, `NESTING` and `QUANTITY`;
  `long bound()`, the limit's figure, 200,000, 1,000 or 2,147,483,647; `position()` and `description()`
  ([#38](https://github.com/ltr8-io/ltr8-iregex/issues/38)).
- Added: `IRegexConstraintException`'s `long bound()`, the length in code points the pattern was held to: the
  parser's `minLength` or `maxLength` ([#38](https://github.com/ltr8-io/ltr8-iregex/issues/38)).
- Added: `IRegex.parser()` makes an `IRegexParser` with a least and a greatest length of a pattern, `minLength` and
  `maxLength`, and a source of categories ([#18](https://github.com/ltr8-io/ltr8-iregex/issues/18)). A length counts
  code points, a lone surrogate one, as every bound of the ltr8 libraries' own does
  ([#31](https://github.com/ltr8-io/ltr8-iregex/issues/31)).
- Added: a dependency on ltr8-unicode-units, which counts a pattern's code points and names a code point by its
  `U+` name ([#31](https://github.com/ltr8-io/ltr8-iregex/issues/31)).
- Fixed: the POM names the project's issues, where a problem is reported. It named none
  ([#5](https://github.com/ltr8-io/ltr8-iregex/issues/5)).

## 1.0.0 - 2026-12-07

The first release. It parses a pattern of I-Regexp, RFC 9485, and tests whether a whole string matches it, in linear
time.
