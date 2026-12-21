package com.shri.assistant.automation

enum class Risk(val label: String) { Low("Low risk"), Medium("Medium risk"), High("High risk") }

enum class TaskStatus(val label: String) {
    Pending("Pending"), Running("Running"), Completed("Completed"), Failed("Failed"), Cancelled("Cancelled"),
}

enum class MediaCommand(val label: String) {
    Play("play"), Pause("pause"), Next("next track"), Previous("previous track"),
}

/**
 * The complete allowlist of things SHRI can do. The AI/parser can only produce one of
 * these; there is no path to run shell commands or arbitrary code.
 */
sealed class Action(val executable: Boolean = true) {
    data class OpenApp(val name: String) : Action()
    data class SetTimer(val seconds: Int) : Action()
    data class SetAlarm(val hour: Int, val minute: Int) : Action()
    data class OpenSettings(val topic: String) : Action()
    data class Media(val command: MediaCommand) : Action()
    /** Do a task on screen through the accessibility service (step by step, with safety gates). */
    data class ControlPhone(val goal: String) : Action()
    /** Read what is on the screen and answer about it. [delaySeconds] lets the owner open another app first. */
    data class ReadScreen(val question: String, val delaySeconds: Int = 0) : Action()
    data class NeedInfo(val what: String) : Action(false)
    /** A spoken answer with no phone action (only produced by the AI planner). */
    data class Chat(val text: String) : Action(false)
    /** The AI says the request is outside what SHRI can do. */
    data class Declined(val reply: String) : Action(false)
    object Blocked : Action(false)
    object Unknown : Action(false)
}

data class TaskPlan(
    val id: String,
    val action: Action,
    val label: String,
    val risk: Risk,
    val requiresConfirmation: Boolean,
    val requiredPermissions: List<String>,
    /** A short friendly lead-in from the AI (never a claim of completion). */
    val lead: String = "",
)

data class ExecutionResult(val status: TaskStatus, val message: String)

data class TaskRecord(
    val id: String,
    val text: String,
    val label: String,
    val risk: Risk,
    val status: TaskStatus,
    val result: String,
    val time: String,
)
