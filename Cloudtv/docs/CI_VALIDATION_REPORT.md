# CI_VALIDATION_REPORT — Cloudtv 5.0.0

Rules honored: the existing workflows were inspected, not replaced; no workflow
was changed or pushed in this phase (push = authorization). All evidence below
comes from runs that actually executed on GitHub Actions.

## G5. Existing workflows (inspected)

| Workflow | Triggers | Jobs |
|---|---|---|
| `.github/workflows/build-cloudtv.yml` | push (paths `Cloudtv/**`), dispatch, branches premium-cloudtv/native-kotlin/main | compile (Kotlin app+test+androidTest) → JVM unit tests → lintDebug → assembleDebug + assembleRelease + bundleRelease → artifact uploads (debug APK, release outputs, reports) |
| `.github/workflows/qa-cloudtv.yml` | push (player/QA paths), dispatch, workflow_run | builds APKs, boots API 34 phone emulator, runs `connectedDebugAndroidTest`, captures 10 screenshots, uploads artifacts, publishes screenshots to the `qa-screenshots` branch |

## G4. Quality-gate evidence (actual runs)

| Commit | Workflow | Run/Job | Result |
|---|---|---|---|
| dde9588 | build-cloudtv | job 160515158289 | PASS (compile+tests+lint+assemble all) |
| 4fa11f5 | build-cloudtv | job 160521297282 | PASS |
| 4fa11f5 | qa-cloudtv | job 160521298037 | PASS (instrumented tests + 10 screenshots + branch publish) |
| f4e46b2 | qa-cloudtv | job 160525795665 | PASS |
| db43d66 | build-cloudtv | job 160526169597 | PASS |
| 09514c8 (final pre-phase commit) | build-cloudtv | job 160529485849 | PASS |

Artifacts produced by the green runs: `Cloudtv-5.0.0-debug-apk`,
`Cloudtv-5.0.0-release` (unsigned), `cloudtv-rebuild-reports` (unit-test XMLs +
lint), `cloudtv-rebuild-screenshots`, `cloudtv-rebuild-emulator-reports`.

## G1/G2. Test coverage at the green baseline

JVM (16 passing): ChannelsCatalogTest (17-channel catalog, URL fidelity, 6 real
sections, cyclic next/previous, search English/Arabic/case, favorites logic),
PlayerErrorMapperTest (six error families + unknown fallback), LayoutTest
(2/3/4-column responsive rule).
Instrumented (4 passing): categories rendering + real counts, category search
filter, live-screen channel search filter (asserts on the card, not the typed
text), global search filter.

## G3. Integration tests

Real-stream integration exists as an explicitly reported, separate validation
(the emulator QA run plays ch17 and captures evidence) rather than a CI gate —
per the rule that CI must not depend on unstable external streams. No further
integration tests added in this phase; deterministic HLS fixtures (MockWebServer)
are a proposed follow-up that needs an authorized CI change.

## Proposed (NOT applied — requires authorization)

1. Fail-fast release signing: build script addition to error when signing is
   requested with partial credentials.
2. Optional job step uploading the full compile log on failure.
3. Optional deterministic-HLS MockWebServer unit tests for the retry path.
4. Optional Android TV emulator job (ATV system image) for
   ANDROID_TV_VALIDATION once approved.
