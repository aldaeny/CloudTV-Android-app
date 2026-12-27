# RELEASE_SIGNING_GUIDE — Cloudtv 5.0.0

The mechanism already in `Cloudtv/app/build.gradle.kts` is preserved and
documented here. Verified property names:

```
cloudtv.release.storeFile        # absolute or relative path to the keystore
cloudtv.release.storePassword
cloudtv.release.keyAlias
cloudtv.release.keyPassword
```

Environment-variable equivalents: `CLOUDTV_RELEASE_STORE_FILE`,
`CLOUDTV_RELEASE_STORE_PASSWORD`, `CLOUDTV_RELEASE_KEY_ALIAS`,
`CLOUDTV_RELEASE_KEY_PASSWORD`.

## Behavior (verified from the build script)

- No credentials → release compiles **unsigned** (current CI state: artifact
  `Cloudtv-5.0.0-release` contains an unsigned APK/AAB). This is the expected,
  correct outcome — never a debug-signed substitute.
- All four credentials present → a `release` signing config is created and both
  the APK and AAB are signed.
- Partial credentials → unsigned (no half-signed artifact). If you want a hard
  failure instead, that is a one-line addition to the build script; say the word
  and it will be added (the brief prefers fail-clearly; the current script
  predates this phase and was left untouched to avoid an untested build change).

## How to sign (on a machine with a shell)

1. Keep the upload keystore OUT of the repository (it is not committed; the
   Cloudtv/.gitignore blocks *.jks and cloudtv-release.properties).
2. `gradle.properties` (local only, never committed) or CI secrets:

```
cloudtv.release.storeFile=/secure/path/cloudtv-upload.keystore
cloudtv.release.storePassword=********
cloudtv.release.keyAlias=upload
cloudtv.release.keyPassword=********
```

3. Build and verify:

```bash
cd Cloudtv
./gradlew :app:assembleRelease :app:bundleRelease
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --print-certs \
    app/build/outputs/apk/release/app-release.apk
unzip -p app/build/outputs/bundle/release/app-release.aab > /dev/null  # sanity
```

4. Record the SHA-256 of the signing certificate from `apksigner verify
   --print-certs` output (never the key itself) in the release checklist, and
   confirm it matches the certificate already used for the published
   `co.cloudtv.app` builds (upgrade compatibility).

## Release checklist gate

A signed release is required before store submission. An unsigned AAB is NOT
submittable. Until the owner supplies credentials **and** authorizes the act,
release readiness stays blocked on Gate 6 (authorization), not on code.
