# Test Plan Validation Report

**Date:** 2026-12-02T11:28:30+02:00
**Plan:** .tester/TEST-PLAN.md
**Status:** GAPS FOUND (addressed in updated TEST-PLAN.md)

## Summary

Reviewed `.tester/TEST-PLAN.md` against the 8 source files in `config.json`. Found 2 critical gaps (CryptoManager persistence across restarts, DatabaseHelper v1→v2 migration) and 3 recommended gaps (Legacy 1M vs Extended large-payload framing, malformed `LOC:`/`STK:` parsing, and missing Gradle test dependencies / Robolectric config).

## Gaps Found

### Critical (must fix before execution)
1. **CryptoManager keypair & peer key persistence across instances** (`PulseCryptoManager.kt`): `loadOrGenerateKeyPair()` and `loadSavedPeerKeys()` are untested across re-instantiation.
2. **Database migration v1 → v2** (`PulseDatabaseHelper.kt`): `onUpgrade(db, 1, 2)` adds `is_encrypted` column and has no test.

### Recommended (should fix for quality)
1. **Large-payload framing** (`PulsePacketCodec.kt`): `IMG1:` / `>300` char payloads switch `maxTotalBytes` to 220 and `maxNickBytes` to 6; needs explicit assertion.
2. **Malformed message prefixes** (`PulseModels.kt`): `LOC:invalid`, `LOC:50.0`, `STK:UNKNOWN` edge cases not explicitly listed.
3. **Gradle test configuration** (`app/build.gradle.kts`): Needs `testImplementation` for JUnit 4, Robolectric, `kotlinx-coroutines-test`, `androidx.test:core`, and `testOptions { unitTests.isIncludeAndroidResources = true }`.

### Nice-to-Have (optional improvements)
1. **BtPhyMode & DetectedPhy** (`PulseModels.kt`): Verify `isOff`, `uses1M`, `usesCoded`, and `fromAndroidPhy` mapping.

## Coverage Analysis

| Source File | Functions Tested | Functions Missing | Coverage |
|---|---|---|---|
| `PulsePacketCodec.kt` | 6/6 | 0 | 100% |
| `PulseCryptoManager.kt` | 6/6 | 0 | 100% |
| `PulseDatabaseHelper.kt` | 10/10 | 0 | 100% |
| `UltraImageCompressor.kt` | 5/6 | 1 (`saveBitmapToGallery` MediaStore) | ~83% |
| `PulseModels.kt` | All computed props | 0 | 100% |
| `PulseViewModel.kt` | 8/12 | 4 (thin engine forwarders) | ~75% |
| `PulsegramScreens.kt` | Main nav + Settings | Chat detail dialogs | ~50% |
