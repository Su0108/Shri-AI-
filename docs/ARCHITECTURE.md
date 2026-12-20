# Architecture (Phase 1)

Single Gradle module `:app` with package-level separation, to keep the project simple
for Termux builds. Split into modules when Phase 2+ needs it.

- `designsystem/` tokens, theme, reusable components
- `features/{splash,onboarding,voice,dashboard}` screens
- `data/` local non-sensitive preferences
- `ShriApp.kt` navigation: splash -> onboarding -> voice setup -> home

Planned packages: `speech`, `tts`, `ai`, `automation`, `security`, `database`.
The AI may only choose from an allowlist of implemented action handlers (see spec §6).

## Phase 4 additions

- `automation/Model.kt` the `Action` sealed class is the whole allowlist (no shell, no free-form code)
- `automation/CommandParser.kt` text -> `TaskPlan` (risk level, required permission, confirmation flag)
- `automation/ActionExecutor.kt` runs an `Action` with official Android APIs and returns an honest `ExecutionResult`
- `speech/VoiceController.kt` listen -> parse -> execute -> speak the result
- Permission center screen with a master "perform tasks" switch
