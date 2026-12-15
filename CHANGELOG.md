# Changelog

What each version of `io.ltr8:ltr8-iregex` changed. The versions are the project's, the same in every port.

## Unreleased

What breaks:

- **A pattern longer than 1,024 code points is refused**, and 1.0.0 reads it. A parser made with a higher limit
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

- Added: `IRegex.parser()` makes an `IRegexParser` with a least and a greatest length of a pattern, `minLength` and
  `maxLength`, and a source of categories ([#18](https://github.com/ltr8-io/ltr8-iregex/issues/18)). A length counts
  code points, a lone surrogate one, as every limit of the ltr8 libraries' own does
  ([#31](https://github.com/ltr8-io/ltr8-iregex/issues/31)).
- Added: a dependency on ltr8-unicode-units, which counts a pattern's code points and names a code point by its
  `U+` name ([#31](https://github.com/ltr8-io/ltr8-iregex/issues/31)).
- Fixed: the POM names the project's issues, where a problem is reported. It named none
  ([#5](https://github.com/ltr8-io/ltr8-iregex/issues/5)).

## 1.0.0 - 2026-12-07

The first release. It parses a pattern of I-Regexp, RFC 9485, and tests whether a whole string matches it, in linear
time.
