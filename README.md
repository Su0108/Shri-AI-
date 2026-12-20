# SHRI — Your Personal AI Companion

Voice-first Android assistant (Bengali / English / Banglish). Native Kotlin + Jetpack Compose.

**Status: Phase 1 (UI skeleton). Not yet build-verified.** The code was written without
access to the Android SDK, so it has not been compiled. Run the build below and fix
anything it reports before moving to Phase 2.

## Versions (pinned)

| Tool | Version |
|---|---|
| JDK | 17 |
| Gradle | 8.7 |
| Android Gradle Plugin | 8.5.2 |
| Kotlin | 1.9.24 (Compose compiler 1.5.14) |
| compileSdk / targetSdk / minSdk | 34 / 34 / 26 |

## Phase 1 contents

Design system (tokens, SHRIVoiceOrb, AudioWaveform, AssistantStatus, PermissionCard,
TranscriptBubble), Splash, Onboarding, Voice setup (language, real microphone
permission, consent; no recording yet) and Home dashboard. Features that are not built
yet are disabled and labelled with their phase.

## Build

Recommended: GitHub Actions (`.github/workflows/build.yml`). Push to GitHub, open the
Actions tab, download the `shri-debug-apk` artifact.

Local (Termux, only if the Android SDK works on your phone):

    gradle wrapper --gradle-version 8.7    # once, creates ./gradlew
    ./gradlew assembleDebug
    # APK: app/build/outputs/apk/debug/app-debug.apk

Termux often cannot run the SDK's `aapt2`, so expect to rely on GitHub Actions.

## Install the APK

Copy the APK to the phone, open it, allow "install unknown apps" for your file manager
when asked. Checklist: splash shows, onboarding swipes, microphone prompt appears only in
Voice setup, dashboard preview cycles through states.

## Release signing (later phase)

Create a keystore outside the repo, keep it and its passwords out of Git
(`*.jks`, `keystore.properties` are git-ignored).

## Security rules

Never commit keystores, `.env`, or any Supabase service-role key.
