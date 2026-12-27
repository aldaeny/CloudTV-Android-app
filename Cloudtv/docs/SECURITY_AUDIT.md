# SECURITY_AUDIT — Cloudtv 5.0.0

Static audit of the committed sources at HEAD `09514c8` plus the uncommitted
hardening edits in this working tree. No dependency vulnerability scanner ran
(no tooling here) — noted as a gap.

## Findings

| ID | Severity | Area | Finding | Disposition |
|---|---|---|---|---|
| SEC-01 | P2 | Cleartext traffic | `android:usesCleartextTraffic="true"` is global, while every configured channel URL is HTTPS. Recommended: move to `network_security_config.xml` that keeps cleartext **disabled** by default and, only if a provider URL is ever confirmed to redirect to http, add that single domain. Not changed in this phase: changing it without evidence of http redirects could break a working stream (rule: never weaken or change streaming behavior without evidence). | Pending owner decision; documented here and in DEFECT_REGISTER (D-05) |
| SEC-02 | OK | TLS | No `TrustManager`/`HostnameVerifier` overrides, no `HttpURLConnection`/OkHttp trust hacks anywhere in Cloudtv/. Media3 defaults (platform TLS validation) are in effect. Certificate verification was never weakened. | — |
| SEC-03 | OK | Secrets | No keys, tokens or passwords in source or build files. `debug.keystore` is the standard Android debug key (public material by definition, used only for debug builds). | — |
| SEC-04 | OK | Backup | `android:allowBackup="false"` | — |
| SEC-05 | OK | Exported components | Only `MainActivity` is exported (launcher intent — required); `FullscreenPlayerActivity` is `exported="false"` with explicit `intent()` factory. | — |
| SEC-06 | OK | PendingIntent | None used. | — |
| SEC-07 | OK | Debug logging | No `Log.*` calls ship app data; debug QA extras are `BuildConfig.DEBUG`-gated and inert in release. | — |
| SEC-08 | OK | WebView | None used. | — |
| SEC-09 | P3 | Signing config | Release signing reads gradle properties / env only; store file path resolved at build time. Nothing is printed. `isMinifyEnabled=true` + shrink for release. | Documented in RELEASE_SIGNING_GUIDE |
| SEC-10 | Gap | Dependencies | No vulnerability scan executed (no tooling in this environment). AGP 8.7.3 / Kotlin 2.0.21 / Media3 1.5.1 are current-generation; recommend running Gradle's dependency-update/OWASP tooling on a machine with a shell before release. | OPEN |

## Conclusion

No hardcoded secrets; TLS validation untouched; exported surface minimal.
The single actionable hardening item is the global cleartext allowance (SEC-01),
which is intentionally left as-is this phase pending evidence about potential
http redirects from the operator's host.
