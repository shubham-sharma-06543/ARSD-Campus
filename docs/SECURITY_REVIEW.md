# Security & Privacy Review (ARSD Campus 1.5 -> v2.0)

**Reference Standard:** OWASP Mobile Application Security Verification Standard (MASVS)

---

## 1. Security Vulnerabilities Identified in Baseline (v1.5)

| ID | Severity | Component | Finding | Remediation in v2.0 |
|---|---|---|---|---|
| **SEC-01** | **CRITICAL** | `MainActivity.kt:149` (`askFingerprint`) | `.onFailure { onSuccess() }` unlocks the app if `BiometricPrompt` fails to initialize or throws an error. | Check `BiometricManager.canAuthenticate(...)` before enabling lock; remove `.onFailure { onSuccess() }`; keep `LockScreen` active on error/cancel and show actionable retry/device-PIN option (`BIOMETRIC_STRONG or DEVICE_CREDENTIAL`). |
| **SEC-02** | **HIGH** | `Store.kt:67`, `Repo.kt:94`, `AttendanceWidget.kt` | `signOut()` leaves `snapshot`, `exams`, `roll`, `studentName` in `EncryptedSharedPreferences` and leaves previous student's attendance on `AttendanceWidget`. | Clear all account-bound storage keys on `signOut()`, increment session epoch to invalidate in-flight network responses, clear `Portal` cookie jar, and immediately update `AttendanceWidget`. |
| **SEC-03** | **HIGH** | Root/app directory | `app/arsdcampus-release.jks` and plaintext password in `app/keystore.properties` were bundled with source files. | Gitignored `*.jks`, `*.keystore`, `keystore.properties`, added `keystore.properties.example`, kept existing release key locally intact for upgrade compatibility, and documented external secret management. |
| **SEC-04** | **MEDIUM** | `Portal.kt` | Cookie jar accepts/sends cookies without strict host/HTTPS enforcement; HTTP errors (404/500) are read and parsed without failing. | Enforce `https://` scheme and allowlisted hosts (`arsdcollege.in`, `www.arsdcollege.in`) before attaching credentials/cookies; fail explicitly on non-2xx/3xx status codes; add `network_security_config.xml` (`cleartextTrafficPermitted="false"`). |
| **SEC-05** | **MEDIUM** | `app/build.gradle.kts` | Release build had `isMinifyEnabled = false` and `lint { checkReleaseBuilds = false; abortOnError = false }`. | Enable R8 minification & resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`) with tested `proguard-rules.pro`; enable release lint checks. |
| **SEC-06** | **LOW** | `app/build.gradle.kts` & `NoticeScreen.kt` | Heavy unnecessary `play-services-mlkit-text-recognition` dependency and permissions/processing surface. | Remove ML Kit OCR dependency completely. |

---

## 2. Privacy & Data Protection Guarantees

- **Zero Third-Party Telemetry / Servers:** No analytics, crash trackers, ads, or intermediary backend servers. Credentials (`roll`, `studentName`, `password`) and session cookies are stored solely inside `EncryptedSharedPreferences` (`AES256_SIV` keys + `AES256_GCM` values via Android `MasterKey`) and transmitted exclusively over HTTPS to `arsdcollege.in`.
- **Android Backups Disabled:** `android:allowBackup="false"` retained in `AndroidManifest.xml`.
- **Exported Components:** Only `MainActivity` (LAUNCHER) and `AttendanceWidget` (`APPWIDGET_UPDATE`) are exported; `FileProvider` is `exported="false"` with `grantUriPermissions="true"`.
- **No Sensitive Logging:** Passwords, cookies, and authenticated HTML bodies are never written to `Logcat`.
- **Widget Privacy:** When `biometricLock` is enabled or the user is signed out, `AttendanceWidget` displays `"Locked"` or `"Sign in to view"` with zero student PII/metrics.
