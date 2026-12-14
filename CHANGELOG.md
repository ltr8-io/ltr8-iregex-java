# Changelog

What each version of `io.ltr8:ltr8-iregex` changed. The versions are the project's, the same in every port.

## Unreleased

- **Compile again.** `IRegex.parse` takes a `CharSequence` in place of a `String`, so code compiled against 1.0.0 fails
  with a `NoSuchMethodError` until it is compiled again. Source that passes a `String` compiles unchanged and gets the
  same answers. The one exception is a method reference to `matches` that has only its own type to be inferred from:
  write `Predicate<String> other = Predicate.not(regex::matches)`, since `var other` no longer compiles
  ([#17](https://github.com/ltr8-io/ltr8-iregex/issues/17)).
- Added: `IRegex.matches(input, from, to)` tests a range of a larger text where it stands, without a copy
  ([#17](https://github.com/ltr8-io/ltr8-iregex/issues/17)).
- Changed: a pattern is any `CharSequence`. One that is not a `String` is copied once
  ([#17](https://github.com/ltr8-io/ltr8-iregex/issues/17)).
- Fixed: the POM names the project's issues, where a problem is reported. It named none
  ([#5](https://github.com/ltr8-io/ltr8-iregex/issues/5)).

## 1.0.0 - 2026-12-07

The first release. It parses a pattern of I-Regexp, RFC 9485, and tests whether a whole string matches it, in linear
time.
