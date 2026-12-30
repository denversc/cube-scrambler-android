# Cube Scrambler Android App

A 3×3 Rubik's Cube scrambler, 2-Look OLL/PLL algorithm reference, and solve timer. and as a native
Kotlin / Android app.

## Install

Download the latest release APK from the
[GitHub Releases](https://github.com/denversc/cube-scrambler-android/releases) page, or add it to
[Obtainium](https://obtainium.imranr.dev/) for automatic updates:

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.cubescrambler.app%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fdenversc%2Fcube-scrambler-android%22%2C%22author%22%3A%22denversc%22%2C%22name%22%3A%22Cube%20Scrambler%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22-release%5C%5C%5C%5C.apk%24%5C%22%2C%5C%22allowedSigningCertHashes%5C%22%3A%5C%220C%3A3D%3AF2%3A8F%3A1D%3A0D%3A31%3AC6%3A70%3A57%3AAD%3A50%3A01%3A53%3A30%3AC5%3A17%3A01%3A5E%3A93%3A7E%3ADA%3AD7%3A6D%3AE1%3A46%3ACB%3A27%3A19%3A50%3A5F%3AA2%5C%22%7D%22%7D"><img src="docs/assets/badge_obtainium.png" alt="Get it on Obtainium" height="64"></a>

Web browser (HTML + JavaScript + CSS) version: https://denversc.github.io/cube-scrambler

## APK Verification

Official release APKs (`cube-scrambler-v<version>-release.apk`) from
https://github.com/denversc/cube-scrambler-android/releases are signed with:

- **DN:** `CN=Cube Scrambler, O=denversc`
- **SHA-256:** `0c3df28f1d0d31c67057ad50015330c517015e937edad76de146cb2719505fa2`

### Verifying with apksigner

You can verify a downloaded APK's signature with:

```bash
apksigner verify --print-certs cube-scrambler-v<version>-release.apk
```

which will output something like this:

````text
V3.0 Signer: certificate DN: CN=Cube Scrambler, O=denversc
V3.0 Signer: certificate SHA-256 digest: 0c3df28f1d0d31c67057ad50015330c517015e937edad76de146cb2719505fa2
V3.0 Signer: certificate SHA-1 digest: 87d65b6ed8c55e301fc21aeb67e80f73bf033c3c
V3.0 Signer: certificate MD5 digest: 20ed1798b48e5af8b0244b9808e2b507```

If the "DN" and "SHA-256 digest" are equal to the values above then this verifies
that it was signed by the official release signing key.
````

### Verifying with GitHub build provenance attestation

Official release and debug APKs also include GitHub build provenance attestations, which you can
verify with the GitHub CLI (https://cli.github.com/):

```bash
gh attestation verify cube-scrambler-v<version>-release.apk --repo denversc/cube-scrambler-android
```

which will output something like this on success:

```text
Loaded digest sha256:5a3494213343188eb9e3fa3788bd41da2d90c1d7795f6415b0cf759269410052 for file://cube-scrambler-v2.1.0-release.apk
Loaded 1 attestation from GitHub API

The following policy criteria will be enforced:
- Predicate type must match:................ https://slsa.dev/provenance/v1
- Source Repository Owner URI must match:... https://github.com/denversc
- Source Repository URI must match:......... https://github.com/denversc/cube-scrambler-android
- Subject Alternative Name must match regex: (?i)^https://github\.com/denversc/cube-scrambler-android/
- OIDC Issuer must match:................... https://token.actions.githubusercontent.com

✓ Verification succeeded!

The following 1 attestation matched the policy criteria

- Attestation #1
  - Build repo:..... denversc/cube-scrambler-android
  - Build workflow:. .github/workflows/release.yml@refs/heads/main
  - Signer repo:.... denversc/cube-scrambler-android
  - Signer workflow: .github/workflows/release.yml@refs/heads/main
```
