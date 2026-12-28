# Code Style

Formatting rules and conventions for the Colorimetry codebase. Each rule says what it is, why it exists and where it does not apply.

## Table of contents

- [Braces and bodies](#braces-and-bodies)
- [Blank lines and indentation](#blank-lines-and-indentation)
- [Spacing and alignment](#spacing-and-alignment)
- [Channel layouts](#channel-layouts)
- [Files and classes](#files-and-classes)
- [Section headers](#section-headers)
- [Comments](#comments)
- [Dashes](#dashes)

## Braces and bodies

The opening brace goes on the line of the declaration or condition (K&R style), and a braced body never shares that line. Every body uses braces and starts on its own line, even a single statement. A body on its own line can be read, changed and set as a breakpoint without touching the signature, and a diff of the body does not show the signature as changed.

An empty body is the only exception: it stays on one line, as in a private constructor that only prevents instantiation (`private ColorConverter() {}`).

```java
// correct: K&R braces, body on its own line
public double[] toParent(double[] raw) {
    if (raw[0] == 0.0) {
        return new double[] {0.0, 0.0, 0.0};
    }

    double x = compute(raw[0]);
    double y = compute(raw[1]);

    return new double[] {x, y, 0.0};
}

// wrong: body on the line of the signature
public double[] toParent(double[] raw) { return compute(raw[0], raw[1], raw[2]); }
```

## Blank lines and indentation

A blank line separates methods. A blank line also comes before `return`, `break` and `continue`, and before a block statement (`if`, `for`, `try`, `switch` and the like), when code at the same indentation level comes above it. The blank line marks where a step of the method ends. A statement that is the only one in its block needs no blank line before it.

Indentation is 4 spaces, never tabs, so the code looks the same in every editor.

```java
// correct: blank line before the try block
File outputFile = new File(outputDir, "result.png");

try {
    ImageIO.write(image, "PNG", outputFile);
} catch (IOException e) {
    System.err.println("Failed: " + e.getMessage());
}

// wrong: no blank line before the return
double x = compute(raw[0]);
double y = compute(raw[1]);
return new double[] {x, y, 0.0};

// wrong: no blank line before the try block
File outputFile = new File(outputDir, "result.png");
try {
    ImageIO.write(image, "PNG", outputFile);
} catch (IOException e) {
    System.err.println("Failed: " + e.getMessage());
}
```

## Spacing and alignment

One space follows every comma, and nothing is aligned in columns with extra spaces. This includes matrix literals: a row is written `{0.4002, 0.7076, -0.0808}`, with no space after `{` or before `}` and no padding before a value. Aligned columns break as soon as one value changes length, and the realignment then shows every line of the block as changed in a diff.

The rule covers code and comments: no line holds two or more spaces between two other characters, so a trailing comment follows its code after one space, and a list in a comment writes each entry as `name(): description`, not as padded columns. It has two exceptions: the leading indentation, which in a comment line includes the spaces after its leading `*` or `//` (an indented list item or a continuation line), and the content of string and character literals. No line-length limit is set. `CodeStyleTests` enforces the rule and names the file and line of each break.

## Channel layouts

In a `ChannelLayout.of(...)` call whose arguments are `Channel.of(...)` chains, each channel goes on its own line. The chain with its `with` methods is the full definition of a channel: name, range, role, bound, nominal range and the zero on the achromatic axis. One channel per line lets the reader compare channels from top to bottom, and a diff shows which channel changed. The rule applies in the spaces and in test fixtures that define a space.

In a `super(...)` call that carries such a layout:

- the short leading arguments, such as the name and the parent, stay on the `super(` line, followed by `ChannelLayout.of(`;
- each channel goes on its own line;
- the layout closes on the line of the last channel;
- the arguments after the layout go together on one line of their own.

The arguments after the layout are short variables, such as the two matrices, so they stay together. They do not trail the last channel line, where they would be read as part of that channel.

```java
super("Oklab", XyzD65.INSTANCE, ChannelLayout.of(
    Channel.of("Lightness", 0.0, 1.0).withRole(ChannelRole.LIGHTNESS).withBound(),
    Channel.of("Green-Red", -A_MAX, A_MAX).withNominalRange().withZeroOnAchromaticAxis(),
    Channel.of("Blue-Yellow", -B_MAX, B_MAX).withNominalRange().withZeroOnAchromaticAxis()),
    LMS_TO_LAB, LAB_TO_LMS);
```

A short call whose arguments are helper methods, variables or literals stays on one line, such as `ChannelLayout.of(hue(), chroma(), chroma())`. This also holds inside `assertThrows` and similar assertions, where one line is one test case. In a conditional expression that chooses between two such calls, each branch keeps its own line, starting with `?` or `:`, so each branch is read whole:

```java
return bounded
    ? ChannelLayout.of(hue.withBound(), second.withBound(), third.withBound())
    : ChannelLayout.of(hue, second, third);
```

## Files and classes

A file holds one top-level class, and a class declares no inner, nested or anonymous classes. Lambdas are allowed. A reader finds a class by its file name, and every class can be read and tested on its own. A helper that one class needs is a package-private class in its own file, or a private method.

A file holds at most 400 lines of code. Comment lines and blank lines do not count, and a line of code with a trailing comment does. A longer file is split by what its parts do, as `RybCube` and `RybPolynomial` hold the math of `Ryb`, so each file can be read on its own. CodeStyleTests fails on a file over the limit and names its count.

File and class names say what they hold and which space or package they belong to, for example `CieLightnessConstants` in `spaces.cie` or `RgbPrimaryMatrix` in `spaces.rgb`. A name such as `Utils` or `Helper` says neither, so it does not tell a reader where the code belongs or what it may contain.

One-off or temporary code stays out of the repository: probes, measurement scripts, generated dumps and benchmark results. The repository holds the library, its tests and the test programs that stay useful. Code that answered one question is kept in the pull request description or outside the repository, so it does not have to be maintained.

## Section headers

A class with several groups of members can separate them with section headers:

```java
// ===== MATH =====
// ===== PARENT HIERARCHY =====
```

A header names the members under it. The headers in use are `PARENT HIERARCHY` (the conversions to and from the parent), `MATH` (the model's formulas), `METADATA` (metadata methods, in `ColorSpace`, `AbstractColorSpace` and the test spaces that implement `ColorSpace` directly), `COLORSPACE OVERRIDES` (overrides of interface methods, such as `chromaExtent()` and `magnitudeExtent()`), and headers that name one group of a single class, such as `GAMUT`, `ADAPTATION MATRICES` or `PQ`. A header comes after a blank line.

A header with nothing under it, or one that names members that are not under it, is removed. A space that extends `AbstractColorSpace` writes no metadata methods, so it has no `METADATA` header. A class with one group of members needs no header.

## Comments

Every class has a Javadoc header that says what it is for. A color space names its reference paper or specification in a `Source:` line. Core classes (`ColorSpace`, `ColorValue` and the engine classes) document every public method with `@param`, `@return` and `@throws`. A color space documents its math methods and factories. In a space that implements `ColorSpace` directly, trivial metadata overrides (`componentMin`, `componentMax` and the like) need no Javadoc.

An inline comment explains what complex logic does and why. It goes on the line above the code.

```java
/**
 * Computes the chromaticity projection of XYZ onto the u'v' plane.
 *
 * @param X X tristimulus value
 * @param Y Y tristimulus value
 * @param Z Z tristimulus value
 * @return u'v' chromaticity pair
 */
private static double[] chromaticity(double X, double Y, double Z) {
    // Denominator for u'v' projection
    double denom = X + 15.0 * Y + 3.0 * Z;
    ...
}
```

## Dashes

Code comments, Javadoc and the documentation use no em dashes, no en dashes and no hyphen between spaces as a connector. A dash between clauses hides how they relate; a period, comma, colon or parentheses states it.

A hyphen keeps its other uses: the minus sign in a formula (`C = max - min`), a hyphenated name (CAM16-UCS, Green-Red), a command-line option and a Markdown list marker. A source title quoted in a comment keeps the source's punctuation.

`CodeStyleTests` checks the comments in the Java sources. A hyphen between spaces reads the same as a minus sign, so it flags the forms a connector takes: `--` between spaces, and a single term at the start of a comment line followed by ` - ` and a lowercase word (`NONE - no validation`). Text in double quotes is left out.
