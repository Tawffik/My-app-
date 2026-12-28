# CyberOS SDK 36 / Compose upgrade assessment (2026-12-28)

Current (main ff00671): compile/target SDK 34, AGP 8.4.0, Kotlin 1.9.23,
Compose compiler ext 1.5.11, Compose BOM 2024.04.01, core-ktx 1.13.0,
activity-compose 1.9.0. enableEdgeToEdge() already called in MainActivity.

Requirement: Google Play target API 36 for new apps/updates since
2026-08-31 (support.google.com, read 2026-12-28); edge-to-edge mandatory.

Dependabot branches already propose: AGP 9.5.3, Kotlin 2.5.0,
Compose BOM 2026.12.00, core-ktx 1.20.0, coroutines 1.11.0, okhttp 5.5.1.
Jumping all at once is the loser: untestable failure attribution.

Staged order (one branch each, build+unit+emulator smoke gate each):
1. Kotlin 2.x + Compose compiler plugin (org.jetbrains.kotlin.plugin.compose),
   remove composeOptions.kotlinCompilerExtensionVersion. BOM bump same slice
   only if compiler requires it.
2. AGP upgrade to version supporting compileSdk 36; Gradle wrapper check.
3. compileSdk/targetSdk 36; edge-to-edge insets audit (status/nav bars,
   IME), predictive back, photo picker / notification permission recheck.
4. Dependency minors (core-ktx, activity, work, okhttp) one group at a time.

Update 2026-12-28 (slices-build lane): manual kotlinc compile + JUnit
305/305 green on muse/cyberos-slices-build-20261228; Gradle daemon
unreachable in VM sandbox, so CI assembleDebug remains the APK gate.
No version change is landed unbuilt. Next literal: lane with build
access runs slice 1, CI assembleDebug+testDebugUnitTest green, then merge.
Kill: if AGP 9 breaks plugins, pin last AGP 8.x supporting SDK 36 instead.
