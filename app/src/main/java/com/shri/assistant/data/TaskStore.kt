package com.shri.assistant.data

import android.content.Context
import com.shri.assistant.automation.Risk
import com.shri.assistant.automation.TaskRecord
import com.shri.assistant.automation.TaskStatus
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Last 50 tasks, kept only in this app's private storage on the phone. */
object TaskStore {
    private const val FILE = "task_history.json"
    private const val MAX = 50

    fun load(ctx: Context): List<TaskRecord> {
        val f = File(ctx.filesDir, FILE)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).mapNotNull { i ->
                try {
                    val o = arr.getJSONObject(i)
                    val status = TaskStatus.valueOf(o.getString("status"))
                    val unfinished = status == TaskStatus.Running || status == TaskStatus.Pending
                    TaskRecord(
                        id = o.getString("id"),
                        text = o.getString("text"),
                        label = o.getString("label"),
                        risk = Risk.valueOf(o.getString("risk")),
                        status = if (unfinished) TaskStatus.Cancelled else status,
                        result = if (unfinished) "Interrupted before it finished." else o.getString("result"),
                        time = o.getString("time"),
                    )
                } catch (e: Exception) {
                    null
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(ctx: Context, list: List<TaskRecord>) {
        try {
            val arr = JSONArray()
            list.take(MAX).forEach {
                arr.put(
                    JSONObject().put("id", it.id).put("text", it.text).put("label", it.label)
                        .put("risk", it.risk.name).put("status", it.status.name)
                        .put("result", it.result).put("time", it.time),
                )
            }
            File(ctx.filesDir, FILE).writeText(arr.toString())
        } catch (e: Exception) {
            // History is a convenience; never crash the assistant over it.
        }
    }

    fun clear(ctx: Context) {
        File(ctx.filesDir, FILE).delete()
    }
}
