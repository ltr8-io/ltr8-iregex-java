# Changelog

What each version of `io.ltr8:ltr8-iregex` changed. The versions are the project's, the same in every port.

## Unreleased

What breaks:

- **A pattern longer than 1,024 code points is refused**, and 1.0.0 reads it. A parser made with a higher limit
  reads it, up to 8,192: `IRegex.parser().maxLength(8_192).build().parse(pattern)`. The refusal is the new
  `IRegexConstraintException`, an `IllegalArgumentException` that a `catch` of `IRegexSyntaxException` does not catch. A
  pattern longer than 8,192 is not read ([#18](https://github.com/ltr8-io/ltr8-iregex/issues/18)).
- **A refusal's message quotes the pattern as every ltr8 library quotes text it refused**, by ltr8-unicode-units: at
  most 40 code points, where 1.0.0 showed 64, and `"`, the invisible characters and those beyond the Basic
  Multilingual Plane escaped as well, as `\uXXXX` or `\u{XXXXX}`. A backslash is written as itself but before a
  `u`, where it is `\u005C`; a description quotes the pattern's pieces alike
  ([#31](https://github.com/ltr8-io/ltr8-iregex/issues/31)).

What else changes:

- Added: `IRegex.parser()` makes an `IRegexParser` with a least and a greatest length of a pattern, `minLength` and
  `maxLength`, and a source of categories ([#18](https://github.com/ltr8-io/ltr8-iregex/issues/18)). A length counts
  code points, a lone surrogate one, as every limit of the ltr8 libraries' own does
  ([#31](https://github.com/ltr8-io/ltr8-iregex/issues/31)).
- Added: a dependency on ltr8-unicode-units, which counts a pattern's code points, names a code point by its `U+`
  name and quotes a refused pattern ([#31](https://github.com/ltr8-io/ltr8-iregex/issues/31)).
- Fixed: the POM names the project's issues, where a problem is reported. It named none
  ([#5](https://github.com/ltr8-io/ltr8-iregex/issues/5)).

## 1.0.0 - 2026-12-07

The first release. It parses a pattern of I-Regexp, RFC 9485, and tests whether a whole string matches it, in linear
time.
