# Cube Scrambler Android App

A 3×3 Rubik's Cube scrambler, 2-Look OLL/PLL algorithm reference, and solve timer.
and as a native Kotlin / Android app.

Web version (github): [https://github.com/denversc/cube-scrambler](https://github.com/denversc/cube-scrambler)

Web version (app): [https://denversc.github.io/cube-scrambler](https://denversc.github.io/cube-scrambler)

## Install

Download the latest release APK from the [GitHub Releases](https://github.com/denversc/cube-scrambler-android/releases) page, or add it to [Obtainium](https://obtainium.imranr.dev/) for automatic updates:

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.cubescrambler.app%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fdenversc%2Fcube-scrambler-android%22%2C%22author%22%3A%22denversc%22%2C%22name%22%3A%22Cube%20Scrambler%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22-release%5C%5C%5C%5C.apk%24%5C%22%2C%5C%22allowedSigningCertHashes%5C%22%3A%5C%220C%3A3D%3AF2%3A8F%3A1D%3A0D%3A31%3AC6%3A70%3A57%3AAD%3A50%3A01%3A53%3A30%3AC5%3A17%3A01%3A5E%3A93%3A7E%3ADA%3AD7%3A6D%3AE1%3A46%3ACB%3A27%3A19%3A50%3A5F%3AA2%5C%22%7D%22%7D"><img src="docs/assets/badge_obtainium.png" alt="Get it on Obtainium" height="64"></a>

### Release Signing Certificate

Official release APKs (`cube-scrambler-v<version>-release.apk`) are signed with:

- **DN:** `CN=Cube Scrambler, O=denversc`
- **SHA-256:** `0c3df28f1d0d31c67057ad50015330c517015e937edad76de146cb2719505fa2`

You can verify a downloaded APK's signature with:

```bash
apksigner verify --print-certs cube-scrambler-v<version>-release.apk
```

Official release and debug APKs also include GitHub build provenance attestations, which you can verify with the [GitHub CLI](https://cli.github.com/):

```bash
gh attestation verify cube-scrambler-v<version>-release.apk --repo denversc/cube-scrambler-android
```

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
