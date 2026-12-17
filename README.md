# ltr8-iregex

ltr8-iregex is a Java implementation of I-Regexp, the interoperable regular expression format of
[RFC 9485](https://www.rfc-editor.org/rfc/rfc9485). It parses a pattern against the RFC's grammar and tests whether
a whole string matches it.

I-Regexp is a deliberately small dialect: literals, `.`, character classes, Unicode general categories (`\p{Lu}`),
grouping, alternation and quantifiers. It has no captures, back-references, lookaround or anchors, so every pattern
is a regular language. That is what lets this library match in time linear in the input, with no backtracking, at a
cost per character that the size of the compiled pattern bounds (see
[Rules a newcomer meets](#rules-a-newcomer-meets)).

It is not `java.util.regex`, and does not wrap it. `java.util.regex` accepts a large superset of I-Regexp and
matches some shared constructs differently; this library refuses everything outside the RFC's grammar. It does not
search within a string, capture groups or replace text.

## Requirements

- Java 21 or later.
- JPMS module `io.ltr8.iregex`, exporting the package `io.ltr8.iregex`.
- One dependency, [ltr8-unicode-units](https://github.com/ltr8-io/ltr8-unicode-units) (`io.ltr8:ltr8-unicode-units`,
  module `io.ltr8.unicode.units`), which counts a pattern's code points, and none outside the ltr8 libraries.
- Maven coordinates `io.ltr8:ltr8-iregex:1.1.0`, on Maven Central:

  ```kotlin
  implementation("io.ltr8:ltr8-iregex:1.1.0")
  ```

  ```xml
  <dependency>
      <groupId>io.ltr8</groupId>
      <artifactId>ltr8-iregex</artifactId>
      <version>1.1.0</version>
  </dependency>
  ```

## A first look

```java
IRegex sku = IRegex.parse("[A-Z]{3}-[0-9]{4}");
sku.matches("ABC-1234");       // true
sku.matches("ABC-1234 ");      // false: the whole string must match
sku.matches("ref ABC-1234");   // false
```

A pattern is refused when it is parsed, with an `IRegexParserException` of one of three kinds, each asking for a
different remedy. A caller catches the base and switches over it with no `default`, so that the compiler holds the
switch to every kind:

```java
try {
    IRegex.parse("\\d{4}");
} catch (IRegexParserException e) {
    String why = switch (e) {
        // No I-Regexp: the text must change.
        case IRegexSyntaxException s -> s.description() + " at " + s.position();     // invalid I-Regexp escape at 0
        // Longer or shorter than a parser's option: move the option.
        case IRegexConstraintException c -> c.constraint() + " of " + c.bound();      // MAX_LENGTH of 1024
        // Past a limit no option moves: another reader is needed.
        case IRegexLimitException l -> l.limit() + " of " + l.bound() + " at " + l.position(); // EXPANSION of 200000 at 1
    };
}
```

Every refusal is an `IllegalArgumentException` too, for a caller that tells none of them apart.

## The public types

| Task                                  | Type and member                                                       |
|---------------------------------------|-----------------------------------------------------------------------|
| Parse a pattern                       | `IRegex.parse(String)`, throwing an `IRegexParserException`           |
| Parse, judging `\p{..}` by your data  | `IRegex.parse(String, IntUnaryOperator)`                              |
| Parse with options                    | `IRegex.parser()`, its options, `build()`, then `IRegexParser.parse(String)` |
| Test a whole string                   | `IRegex.matches(CharSequence)`                                        |
| Get the source back                   | `IRegex.pattern()`, and `toString()`                                  |
| Where and why a pattern was refused   | `IRegexSyntaxException.position()`, `description()`, `getMessage()`   |
| Why a pattern's length was refused    | `IRegexConstraintException.constraint()`, `bound()`, `description()`, `getMessage()` |
| Which limit a pattern passed, and where | `IRegexLimitException.limit()`, `bound()`, `position()`, `description()`, `getMessage()` |
| Any refusal                           | `IRegexParserException`, sealed: the three above                       |

Those types, with `IRegexParser.Builder` and the enums `IRegexConstraintException.Constraint` and
`IRegexLimitException.Limit`, are the only public ones. A minor version may add a constraint or a limit; a caller that
matches every constraint or every limit keeps a default arm. A new kind of refusal, a fourth class the base permits, is
a change a caller sees too: it breaks a switch over the base with no `default`. Refusals are not meant to be
serialized; no serialized form is kept between versions.
Two `IRegex` are equal when their patterns are equal and they judge categories by the same source, whatever options each
was parsed with, so a parsed pattern serves as a cache key; every pattern parsed without a source shares one.

## The length of a pattern

| What is parsed | Greatest length by default | Upper bound |
|----------------|---------------------------:|------------:|
| A pattern      |                      1,024 |       8,192 |

The bound is this library's, and not RFC 9485's, which gives a pattern no greatest length. It protects a program that
takes patterns from elsewhere and sets no bound of its own. A length is the pattern's in code points, whatever the
language of the port, so that every port refuses the same patterns: every character is one, however many UTF-16 units
or bytes of UTF-8 it takes, and a lone surrogate is one. A caller who needs longer patterns makes a parser that admits
them, once, and parses any number with it:

```java
IRegexParser parser = IRegex.parser().maxLength(4_096).build();
IRegex skus = parser.parse(longPattern);      // up to 4,096 code points
```

- `maxLength` is from 1 to 8,192, and `minLength`, 0 by default, from 0 to the `maxLength`. `build()` throws
  `IllegalArgumentException` for any other. `generalCategory` is the [source of categories](#supplying-the-categories).
- **A pattern of a refused length is not malformed**, so its refusal is another exception. `IRegexConstraintException`
  names the option that refused it, `MIN_LENGTH` or `MAX_LENGTH`, gives the bound it was held to, and has no position.
  It and `IRegexSyntaxException` both extend `IRegexParserException`, and neither extends the other:

  ```java
  try {
      IRegex.parse("a".repeat(1_025));
  } catch (IRegexConstraintException e) {
      e.constraint();    // MAX_LENGTH
      e.bound();         // 1024
      e.description();   // pattern is longer than the maximum length of 1024 in code points
  }
  ```
- **The length is judged first**, and then the grammar and [the limits](#the-limits). No option raises those.
- **Judging the length reads little of the pattern.** A pattern of at most n UTF-16 units holds at most n code points,
  and one of more than 2n at least n + 1, so a bound of n code points is answered from the pattern's length alone for
  either. Only a pattern between is counted, by `String.codePointCount`, which reads at most 2n units.
- **A pattern past 8,192 is not read by this library**, and no value lifts the bound. It takes a parser of one's own.
- An input to `matches` has no greatest length.

## The limits

Three bounds no option moves are this library's limits. A pattern past one may be an I-Regexp, and another reader may
read it; this one refuses it at `parse` with an `IRegexLimitException`, whose `limit()` names the limit and whose
`bound()` gives its figure. Its `position()` is where the pattern passes it, and its message is its description and
the position, as a syntax error's is.

| `limit()`   | What it counts                                         | `bound()`     | `description()`                                 | `position()`                               |
|-------------|--------------------------------------------------------|--------------:|-------------------------------------------------|--------------------------------------------|
| `EXPANSION` | the instructions of the automaton the pattern expands to | 200,000     | `pattern expands to too many states to compile` | the construct whose expansion passes it     |
| `NESTING`   | the groups open at once                                | 1,000         | `groups are nested too deeply`                  | the `(` that passes it                     |
| `QUANTITY`  | a quantifier's count, either of its two                | 2,147,483,647 | `quantifier is too large`                       | the `{` of the quantifier                  |

A quantifier whose bounds are out of order, `a{2,1}`, is a syntax error and no limit: no reader admits it.

## Conformance to RFC 9485

- **The grammar is RFC 9485's**, and every pattern is checked against it, which the RFC calls a checking
  implementation. Everything outside the grammar is a syntax error, never reinterpreted: the escapes `\d`, `\w`,
  `\s` and their complements, `\b`, back-references, `(?:` and lookaround, non-greedy quantifiers, character-class
  subtraction (`[a-z-[aeiou]]`), Unicode blocks (`\p{IsGreek}`), the short form `\pL`, and an empty class `[]`.
- **A range or quantifier out of order is refused too.** The grammar alone admits `[z-a]` and `a{2,1}`, but the RFC
  gives a pattern the meaning XML Schema gives its regular expressions, and XML Schema makes a range whose start is
  above its end invalid and defines a quantifier `{n,m}` only where `n` is at most `m`.
- **The categories are the Unicode general categories the RFC's grammar lists**, case-sensitive: `L`, `M`, `N`,
  `P`, `Z`, `S`, `C` and their two-letter subcategories, except `Cs`, which the RFC does not admit. They are listed
  under [Unicode general categories](#unicode-general-categories).
- **Matching is whole-string.** The RFC defines one operation, whether a whole string matches a pattern, so a
  pattern is never searched for within the input, and `^` and `$` are ordinary literal characters.
- **`.` matches any character except line feed and carriage return.**
- **Matching is by code point**, so `.` matches one supplementary character, not half a surrogate pair.
- **An input holding a lone surrogate matches no pattern.** RFC 9485 matches sequences of Unicode scalar values,
  and a Java string may hold an unpaired surrogate, which is none. `matches` returns `false` for such a string,
  whatever the pattern, and throws nothing.
- **The Unicode version is the running JDK's.** RFC 9485 names no Unicode version, and `\p{..}` is answered from
  `Character.getType`, so choosing a Java version chooses the Unicode version a pattern is judged by: 15.0 on
  Java 21, 16.0 on Java 25, 17.0 on Java 26, unless the caller supplies a source of categories. The library
  carries no table of its own and reports no version. See
  [The Unicode version moves with Java](#the-unicode-version-moves-with-java).

## Unicode general categories

`\p{Name}` matches a character in the category, `\P{Name}` one outside it, and either may stand in a class. These
are the 36 names admitted, each with the `java.lang.Character` constant `Character.getType` answers for it, which is
also what a [category source](#supplying-the-categories) returns. A one-letter group covers the subcategories it
lists. Each example's category is the same on every Java from 21 on.

| Name | Unicode name          | Constant in `Character`                   | Example |
|------|-----------------------|-------------------------------------------|---------|
| `L`  | Letter                | any of `Lu` `Ll` `Lt` `Lm` `Lo`           | `A`     |
| `Lu` | Uppercase_Letter      | `UPPERCASE_LETTER`                        | `A`     |
| `Ll` | Lowercase_Letter      | `LOWERCASE_LETTER`                        | `a`     |
| `Lt` | Titlecase_Letter      | `TITLECASE_LETTER`                        | U+01C5  |
| `Lm` | Modifier_Letter       | `MODIFIER_LETTER`                         | U+02B0  |
| `Lo` | Other_Letter          | `OTHER_LETTER`                            | U+05D0  |
| `M`  | Mark                  | any of `Mn` `Mc` `Me`                     | U+0300  |
| `Mn` | Nonspacing_Mark       | `NON_SPACING_MARK`                        | U+0300  |
| `Mc` | Spacing_Mark          | `COMBINING_SPACING_MARK`                  | U+0903  |
| `Me` | Enclosing_Mark        | `ENCLOSING_MARK`                          | U+20DD  |
| `N`  | Number                | any of `Nd` `Nl` `No`                     | `0`     |
| `Nd` | Decimal_Number        | `DECIMAL_DIGIT_NUMBER`                    | `0`     |
| `Nl` | Letter_Number         | `LETTER_NUMBER`                           | U+2160  |
| `No` | Other_Number          | `OTHER_NUMBER`                            | U+00B2  |
| `P`  | Punctuation           | any of `Pc` `Pd` `Ps` `Pe` `Pi` `Pf` `Po` | `!`     |
| `Pc` | Connector_Punctuation | `CONNECTOR_PUNCTUATION`                   | `_`     |
| `Pd` | Dash_Punctuation      | `DASH_PUNCTUATION`                        | `-`     |
| `Ps` | Open_Punctuation      | `START_PUNCTUATION`                       | `(`     |
| `Pe` | Close_Punctuation     | `END_PUNCTUATION`                         | `)`     |
| `Pi` | Initial_Punctuation   | `INITIAL_QUOTE_PUNCTUATION`               | U+00AB  |
| `Pf` | Final_Punctuation     | `FINAL_QUOTE_PUNCTUATION`                 | U+00BB  |
| `Po` | Other_Punctuation     | `OTHER_PUNCTUATION`                       | `!`     |
| `Z`  | Separator             | any of `Zs` `Zl` `Zp`                     | U+0020  |
| `Zs` | Space_Separator       | `SPACE_SEPARATOR`                         | U+0020  |
| `Zl` | Line_Separator        | `LINE_SEPARATOR`                          | U+2028  |
| `Zp` | Paragraph_Separator   | `PARAGRAPH_SEPARATOR`                     | U+2029  |
| `S`  | Symbol                | any of `Sm` `Sc` `Sk` `So`                | `+`     |
| `Sm` | Math_Symbol           | `MATH_SYMBOL`                             | `+`     |
| `Sc` | Currency_Symbol       | `CURRENCY_SYMBOL`                         | `$`     |
| `Sk` | Modifier_Symbol       | `MODIFIER_SYMBOL`                         | `^`     |
| `So` | Other_Symbol          | `OTHER_SYMBOL`                            | U+00A9  |
| `C`  | Other                 | any of `Cc` `Cf` `Cn` `Co`                | U+0007  |
| `Cc` | Control               | `CONTROL`                                 | U+0007  |
| `Cf` | Format                | `FORMAT`                                  | U+00AD  |
| `Cn` | Unassigned            | `UNASSIGNED`                              | U+FFFF  |
| `Co` | Private_Use           | `PRIVATE_USE`                             | U+E000  |

`Cs` (Surrogate) is not admitted: RFC 9485's character ranges leave the surrogates out, and an input holding a lone
one matches nothing (see [Conformance](#conformance-to-rfc-9485)). So `C` covers `Cc`, `Cf`, `Cn` and `Co`, and no
`\p{..}` or `\P{..}` meets a surrogate. Nor is `LC` (Cased_Letter) admitted. Any other name, a script such as
`\p{Greek}` included, is refused, like the forms listed under [Conformance](#conformance-to-rfc-9485).

## The Unicode version moves with Java

Each Java release carries one version of the Unicode Character Database. A later version assigns code points an
earlier one leaves unassigned, and now and then moves an assigned code point to another category: U+0295 is `Ll` on
Java 21 and 25 and `Lo` on Java 26, and U+1171E is `Mn` on Java 21 and `Mc` on Java 25. A later Java carries a later
Unicode version still. `Character.getType` answers from that data, and so does every `\p{..}`:

```java
IRegex upper = IRegex.parse("\\p{Lu}");
IRegex unassigned = IRegex.parse("\\p{Cn}");

String tje = Character.toString(0x1C89);      // CYRILLIC CAPITAL LETTER TJE, assigned in Unicode 16.0
Character.getType(0x1C89);                    // Java 21: UNASSIGNED          Java 25: UPPERCASE_LETTER
upper.matches(tje);                           // Java 21: false               Java 25: true
unassigned.matches(tje);                      // Java 21: true                Java 25: false

String arkab = Character.toString(0x16EA0);   // BERIA ERFE CAPITAL LETTER ARKAB, assigned in Unicode 17.0
upper.matches(arkab);                         // Java 21 and 25: false        Java 26: true
```

So a string one deployment refuses, another on a newer Java accepts, and the reverse for a pattern that names `Cn` or
a negated category. A pattern holding no `\p{..}` or `\P{..}` answers the same on every Java version. Where two
processes must agree on a pattern that does, run them on the same Java release, or give both the same source.

### Supplying the categories

`IRegex.parse(String, IntUnaryOperator)` takes a function from a code point to its general category, answered in
`Character.getType`'s constants, those [listed with each category](#unicode-general-categories). A caller who must
judge by one Unicode version on every Java passes a table of that version. The library still carries none, and since
the vocabulary is the JDK's, the table's owner and this library need not name each other's types:

```java
// Stands in for a table generated from Unicode 15.0's UnicodeData.txt, which answers every code point.
IntUnaryOperator unicode15 = cp -> cp == 0x1C89 ? Character.UNASSIGNED : Character.getType(cp);

IRegex upper15 = IRegex.parse("\\p{Lu}", unicode15);
upper15.matches(tje);                         // Java 21, 25 and 26: false
upper15.equals(IRegex.parse("\\p{Lu}"));      // false: another source
```

The function must be pure, safe to call from any thread, and total over every Unicode scalar value. It is called
only when a `\p{..}` or `\P{..}`, alone or in a class, is tested against a code point of the input, perhaps more than
once for one code point, and never for a surrogate. An answer that is no `Character.getType` constant, or is
`Character.SURROGATE`, which no scalar value has, makes `matches` throw `IllegalArgumentException` naming the code
point and the answer.

## Rules a newcomer meets

- **Parse once, match many.** `IRegex.parse` validates the pattern and compiles it to an automaton that every
  `matches` reuses. An `IRegex` is immutable and may be shared between threads.
- **Errors are unchecked, and come only from `parse`.** Every refusal is an `IRegexParserException`, an
  `IllegalArgumentException`, and `matches` throws none of them. `position()` is the index, counted in code points from
  0, of the first code point of the construct refused: the `\` of an escape, the `[` of a class, the `(` of a group,
  the first character of a class range, the quantifier of a piece. A construct cut short by the end of the pattern is
  reported at its start. `description()` is the reason alone; `getMessage()` adds the position.
- **A refusal holds nothing of the pattern, and is safe to log.** Its message states the kind of fault and the
  position, or, for a pattern refused for its length, the bound; no description names a character of the pattern, and
  no refusal has a cause or an accessor that returns the pattern. A caller that shows the pattern beside the
  refusal quotes it itself, with ltr8-unicode-units' `io.ltr8.unicode.units.Quote`, which escapes what could break,
  forge, hide in or reorder a line of a log:

  ```java
  String pattern = "ok\n\\d";
  try {
      IRegex.parse(pattern);
  } catch (IRegexSyntaxException e) {
      e.getMessage();                              // invalid I-Regexp escape (at position 3)
      e.getMessage() + " in " + Quote.of(pattern); // ... in "ok\u000A\u005Cd", if the caller shows it
  }
  ```
- **A pattern that expands too far is refused at parse.** A bounded quantifier is compiled by repeating its atom,
  and the automaton may hold at most 200,000 instructions, the final accepting one included; RFC 9485 allows an
  implementation to limit bounded quantifiers. A character, `.`, a class or a category escape is one instruction, so
  `a{199999}` is the longest run of one character, and `a{200000}`, `a{0,1000000}` and `(a{1000}){1000}` are
  refused ("pattern expands to too many states to compile") at the quantifier whose repetition crosses the limit.
  The limit is fixed, and a refusal for it an `IRegexLimitException` (see [The limits](#the-limits)). A quantity above
  `Integer.MAX_VALUE` is refused too.
- **A pattern that nests too deeply is refused at parse.** Groups nest at most 1,000 deep; a deeper pattern is
  refused ("groups are nested too deeply") at the `(` that passes the limit. The limit is fixed. Neither `parse` nor
  `matches` takes more of the thread's stack for a longer or more deeply nested pattern.
- **Matching is linear in the input, at a cost per character the expansion limit bounds.** There is no
  backtracking, so no pattern makes matching worse than linear, but each character of the input may take a step
  through every instruction of the automaton, up to 200,000 of them: measured on JDK 25, patterns of that size such
  as `(a?){99999}` took 0.5 to 0.8 seconds per 1,000 characters of input, a figure that depends on the machine and is
  only indicative. A caller that takes both patterns and inputs from untrusted sources bounds the length of the input
  as well.
- **A match of a typical pattern allocates nothing.** A pattern that compiles to at most 63 character tests, which
  covers the usual field pattern, is matched without allocating, and one of up to 255, in an automaton of at most
  1,024 instructions, with one small array. A larger pattern allocates 16 bytes for each instruction of its
  automaton on every call, whatever the input, so at most 3.2 MB, which is garbage as soon as the call returns.
- **A lone surrogate in the input matches nothing**, and one in a pattern is refused: RFC 9485's grammar admits only
  scalar values.
- **`null` is refused** with a `NullPointerException` naming the argument.

## Building

```
scripts/fetch-suite.sh           # fetches the project's conformance suite, which the tests read
./gradlew build                  # compiles, generates the Javadoc and runs the tests
./gradlew publishToMavenLocal    # installs io.ltr8:ltr8-iregex:1.1.1-SNAPSHOT in ~/.m2
```

The build compiles for Java 21 on whichever JDK runs it, 21 or later, and the tests run on that JDK. To test on
another, run the build with `JAVA_HOME` set to it.

The tests include the project's conformance suite, which `scripts/fetch-suite.sh` copies into `.suite/` at the hub
commit the file `SUITE_PIN` names: from a clone of the hub beside this repository, `../ltr8-iregex`, when it holds that
commit, and otherwise from GitHub. Without it the tests fail, saying to run the script.

## Issues and contributions

This library is the Java port of the ltr8-iregex project, whose hub is
[ltr8-io/ltr8-iregex](https://github.com/ltr8-io/ltr8-iregex). Every port refuses and matches alike, as RFC 9485 and the
project's conformance suite say, and no port is the reference for another. The ports agree on a version's `MAJOR.MINOR`,
which means the same behaviour in each, and the patch is each port's own: a fix to that port alone, which changes no
verdict the suite asks for and moves no other port's number. The hub keeps the project's conformance suite, cases of
patterns, inputs and verdicts that every port must answer as stated, and this library passes every case of it at the hub
commit its file `SUITE_PIN` names. The suite at version `MAJOR.MINOR` is the hub at the tag `vMAJOR.MINOR.0`. The
project's documentation is published at https://ltr8.io.

A problem with this library is reported at the hub's [issues](https://github.com/ltr8-io/ltr8-iregex/issues). Pull
requests are not accepted here: the ports must stay in conformance, so a change is made by the project across every
port at once, from an issue at the hub, which a pull request to one port cannot do. The hub's
[CONTRIBUTING.md](https://github.com/ltr8-io/ltr8-iregex/blob/main/CONTRIBUTING.md) gives the policy in full.

## Origin

ltr8-iregex was written for [TSON](https://tson.io) (Typed Schema Object Notation), whose schemas constrain text with
I-Regexp patterns. It was developed as the module `ltr8-regex` of TSON's Java implementation,
[litterat/ltr8-io-tson-java](https://github.com/litterat/ltr8-io-tson-java), and moved here with its history because
it knows nothing of TSON and is useful without it. It was the first of the project's ports, and the others were first
written beside it.

## Licence

Copyright (c) 2026, [Litterat Pty Ltd](https://litterat.io).

Apache License 2.0; see [LICENSE](LICENSE).

The grammar is [RFC 9485](https://www.rfc-editor.org/rfc/rfc9485)'s, and the comments of `PatternReader` quote ABNF
productions from its section 3. Those productions carry the RFC's own terms:

> Copyright (c) 2023 IETF Trust and the persons identified as authors of the code. All rights reserved.
>
> Redistribution and use in source and binary forms, with or without modification, is permitted pursuant to, and
> subject to the license terms contained in, the Revised BSD License set forth in Section 4.c of the IETF Trust's
> Legal Provisions Relating to IETF Documents (https://trustee.ietf.org/license-info).

[NOTICE](NOTICE) holds that notice, and each jar the build makes carries it and the licence as `META-INF/NOTICE` and
`META-INF/LICENSE`.
