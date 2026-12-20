package com.shri.assistant.designsystem

/** Assistant states from the specification (sections 3 and 4). */
enum class AssistantState(val label: String, val active: Boolean) {
    Idle("Ready", false),
    Listening("Listening", true),
    Verifying("Verifying", true),
    Thinking("Thinking", true),
    Speaking("Speaking", true),
    Executing("Executing", true),
    Completed("Completed", false),
    Failed("Failed", false),
}
