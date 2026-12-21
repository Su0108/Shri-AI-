# SHRI — Your Personal AI Companion

Voice-first Android assistant (Bengali / English / Banglish). Native Kotlin + Jetpack Compose.

**Status: Phase 2 (listening, transcript, spoken reply).** Code is written without access to
the Android SDK, so each phase is verified by the GitHub Actions build and on a real phone.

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

## Phase 2

Tap to talk -> Android SpeechRecognizer (Bengali `bn-BD`, English `en-US`, Banglish uses
`en-IN`) -> transcript -> SHRI repeats it with Android TextToSpeech. No command
understanding and no owner-voice check yet. The microphone opens only after a tap and is
cancelled when the app leaves the screen. Bengali speech needs the Google speech service
and a Bengali text-to-speech voice installed on the phone.

## Phase 3A: SHRI's voice settings

Voice settings screen (Dashboard -> Voice settings): language, speaking speed, pitch,
choice among the voices installed on the phone, a Test voice button and reset. Android
does not label voices as male/female, so the choice is by listening.
Owner voice enrollment and recognition (3B) are not built yet.

## Phase 4: tasks

Say a command after tapping the button. SHRI parses it (rule-based, Bengali / English /
Banglish), checks risk and the "Let SHRI perform tasks" switch (Permission center), runs
it through the allowlist in `automation/`, and speaks the real result.

| Command (example) | What SHRI does | How |
|---|---|---|
| Open YouTube / ইউটিউব খোলো | Opens an installed app | Launch intent |
| Set a 5 minute timer | Asks the clock app for a timer | `AlarmClock.ACTION_SET_TIMER` |
| Set an alarm for 7:30 am | Asks the clock app for an alarm | `AlarmClock.ACTION_SET_ALARM` |
| Open wifi settings | Opens that settings page | Documented settings intents |
| Pause the music / play / next | Sends a media key | `AudioManager.dispatchMediaKeyEvent` |

Honesty rules: pause/play are checked afterwards (`isMusicActive`); for timers, alarms,
next/previous Android gives no confirmation, so SHRI says it *asked* or *sent* the
command. Messages, calls, payments and deleting are recognized and blocked; they need
confirmation UI that does not exist yet. Owner-voice verification (Phase 3B) is not
built, so any speaker can run these low-risk tasks.

## Phase 5A: AI planner

Flow: rule parser first (on the phone). Only when it returns "not understood" and cloud AI
is on, the text (never audio) goes to the provider. The model returns one JSON intent from
the allowlist; `AiPlanner.parse` validates every field. Failure, no internet or a bad answer
falls back to basic understanding and says so.

- `ai/LlmProvider.kt` provider interface + Anthropic implementation
- `ai/AiPlanner.kt` prompt, JSON validation -> `TaskPlan`
- `data/SecretStore.kt` API key encrypted with the Android Keystore
- `data/TaskStore.kt` last 50 tasks, private storage on the phone, Clear history button
- AI settings screen: on/off (default off), model, style, key, Test connection
- `docs/supabase/schema.sql` tables + RLS for Phase 5B (sync), not applied yet

Not done in 5A: Supabase sign-in and sync, a local on-device model.

### Providers

AI settings lets you choose Gemini (default) or Anthropic. Keys are stored per provider,
encrypted with the Android Keystore. Gemini calls use `generateContent` with the key in the
`x-goog-api-key` header. On Gemini's free tier Google may use prompts to improve its products.

## Human-like voice (Gemini TTS)

Voice settings -> "Use natural voice". SHRI's reply text goes to Gemini TTS
(`gemini-3.8-flash-lite-tts`, Bangla is in its language list), the returned audio (WAV or raw
PCM) is played with `AudioTrack`. Needs the Gemini key from AI settings. If anything fails SHRI
falls back to the phone's TextToSpeech and says so. The request schema is built from Google's
current docs but not tested from here: use Test voice on the phone. A voice clone of the owner
is a later, consent-only feature and is not built.

## Friend mode, internet answers, phone control

- `ai/AiPlanner.kt`: SHRI is prompted as a warm female friend; for anything not a clear command
  the AI answers (Gemini with Google Search grounding when the model accepts the tool).
  Phone actions get a short friendly lead-in, but the real result still comes from the executor.
- `control/PhoneControlService.kt`: optional AccessibilityService, off until the owner enables it
  (Permission center). `control/PhoneAgent.kt`: step-by-step screen agent (max 15 steps).
- Enforced in code: phone unlocked; owner switch on; never banking/payment/permission/installer
  apps or security settings; never password fields; stops on PIN/OTP/card screens; Allow/No prompt
  before risky taps; Stop button always visible; screen text treated as data.
- Not built yet: "Hey SHRI" wake word and always-on background service (next step).
- Open limitation: no speaker verification yet (Phase 3B), so anyone who can speak to the phone
  can start tasks; risky steps still need a tap on Allow.

## Screen reading

"What's on the screen?" (rule or AI intent `read_screen`) -> `PhoneAgent.describeScreen`.
Needs Phone control. Password fields are hidden, money/security screens are refused. The screen text
is sent to the AI provider to answer; without an AI key the raw text is read aloud. SHRI cannot read
pictures or video (no OCR/vision yet) or secure windows. While SHRI's own app is in front it asks you
to use "after N seconds" and open the other app, until the Hey SHRI wake word exists.
