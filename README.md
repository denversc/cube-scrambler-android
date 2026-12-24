# Cube Scrambler Android App

A 3×3 Rubik's Cube scrambler, 2-Look OLL/PLL algorithm reference, and solve timer.
and as a native Kotlin / Android app.

Web version (github): [https://github.com/denversc/cube-scrambler](https://github.com/denversc/cube-scrambler)

Web version (app): [https://denversc.github.io/cube-scrambler](https://denversc.github.io/cube-scrambler)

## Shared Assets & Codegen (`common/`)

Shared algorithm data, SVGs, parity test vectors, and codegen scripts live in the
[`cube-scrambler-common`](https://github.com/denversc/cube-scrambler-common) repository, referenced
as a git submodule at `common/`.

Generated files are committed in this repository, so **day-to-day Android development and Gradle
builds do not require initializing the submodule** (`--recurse-submodules` is optional).

To regenerate or check generated files after updating `common/`:

```bash
git submodule update --init common
(cd common && bun install --frozen-lockfile)
(cd common && bun run codegen:algorithms -- --android-dir ..)
(cd common && bun run codegen:parity -- --android-dir ..)
```

Pass `--check` to verify the committed files match `common/` without modifying anything.
