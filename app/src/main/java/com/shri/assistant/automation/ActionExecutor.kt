package com.shri.assistant.automation

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.AlarmClock
import android.provider.Settings
import android.view.KeyEvent
import com.shri.assistant.control.PhoneAgent
import kotlinx.coroutines.delay

/**
 * Runs allowlisted [Action]s through official Android intents and APIs only.
 * Results say what actually happened; where Android gives no way to confirm
 * an outcome, the message says so instead of claiming success.
 */
class ActionExecutor(private val context: Context) {

    suspend fun execute(plan: TaskPlan, bn: Boolean): ExecutionResult = when (val a = plan.action) {
        is Action.OpenApp -> openApp(a.name, bn)
        is Action.SetTimer -> setTimer(a.seconds, bn)
        is Action.SetAlarm -> setAlarm(a.hour, a.minute, bn)
        is Action.OpenSettings -> openSettings(a.topic, bn)
        is Action.Media -> media(a.command, bn)
        is Action.NeedInfo -> needInfo(a.what, bn)
        is Action.ControlPhone -> PhoneAgent(context).run(a.goal, bn)
        is Action.ReadScreen -> PhoneAgent(context).describeScreen(a.question, a.delaySeconds, bn)
        is Action.Chat -> ExecutionResult(TaskStatus.Completed, a.text)
        is Action.Declined -> ExecutionResult(
            TaskStatus.Cancelled,
            a.reply.ifBlank {
                tr(bn, "I can't do that yet.", "এটা আমি এখনও করতে পারি না।")
            },
        )
        Action.Blocked -> ExecutionResult(
            TaskStatus.Cancelled,
            tr(
                bn,
                "That needs your confirmation and I can't do it yet. For now SHRI doesn't send messages, make calls, pay or delete anything.",
                "এটা আপনার নিশ্চিতকরণ ছাড়া করা যায় না, আর আমি এখনও এটা করতে পারি না। এখন আমি মেসেজ পাঠানো, কল, পেমেন্ট বা মুছে ফেলা করি না।",
            ),
        )
        Action.Unknown -> ExecutionResult(
            TaskStatus.Failed,
            tr(
                bn,
                "I heard you, but I don't know how to do that yet. I can open apps, set timers and alarms, open settings pages and control music.",
                "শুনেছি, কিন্তু এটা এখনও করতে পারি না। আমি অ্যাপ খুলতে, টাইমার ও অ্যালার্ম দিতে, সেটিংস পেজ খুলতে ও গান চালাতে-থামাতে পারি।",
            ),
        )
    }

    private fun tr(bn: Boolean, en: String, bnText: String) = if (bn) bnText else en
    private fun ok(msg: String) = ExecutionResult(TaskStatus.Completed, msg)
    private fun fail(msg: String) = ExecutionResult(TaskStatus.Failed, msg)

    private fun launch(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) {
        false
    }

    private fun needInfo(what: String, bn: Boolean) = ExecutionResult(
        TaskStatus.Failed,
        when (what) {
            "timer" -> tr(bn, "How long should the timer be? For example: set a 5 minute timer.", "টাইমার কতক্ষণের? যেমন বলুন: ৫ মিনিটের টাইমার দাও।")
            "alarm" -> tr(bn, "What time should the alarm be? For example: set an alarm for 7:30 am.", "অ্যালার্ম কটায়? যেমন বলুন: সকাল ৭:৩০ এ অ্যালার্ম দাও।")
            else -> tr(bn, "Which app should I open?", "কোন অ্যাপ খুলব?")
        },
    )

    fun openApp(name: String, bn: Boolean): ExecutionResult {
        val pm = context.packageManager
        val query = AppAliases.resolve(name).lowercase()
        val apps = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0,
        ).map { it to it.loadLabel(pm).toString() }

        val hit = apps.firstOrNull { it.second.lowercase() == query }
            ?: apps.filter { it.second.lowercase().contains(query) }.minByOrNull { it.second.length }
            ?: apps.filter { query.contains(it.second.lowercase()) && it.second.length >= 3 }
                .maxByOrNull { it.second.length }
            ?: return fail(
                tr(bn, "I couldn't find an app called \"$name\" on this phone.", "\"$name\" নামে কোনো অ্যাপ ফোনে পাইনি।"),
            )

        val label = hit.second
        val intent = pm.getLaunchIntentForPackage(hit.first.activityInfo.packageName)
            ?: return fail(tr(bn, "$label has no screen I can open.", "$label খোলার মতো কোনো স্ক্রিন নেই।"))
        return if (launch(intent)) ok(tr(bn, "Opened $label.", "$label খুলেছি।"))
        else fail(tr(bn, "Android wouldn't open $label.", "অ্যান্ড্রয়েড $label খুলতে দেয়নি।"))
    }

    private fun duration(seconds: Int, bn: Boolean): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        val parts = mutableListOf<String>()
        if (h > 0) parts += tr(bn, if (h == 1) "1 hour" else "$h hours", "$h ঘণ্টা")
        if (m > 0) parts += tr(bn, if (m == 1) "1 minute" else "$m minutes", "$m মিনিট")
        if (s > 0) parts += tr(bn, if (s == 1) "1 second" else "$s seconds", "$s সেকেন্ড")
        return parts.joinToString(" ")
    }

    private fun setTimer(seconds: Int, bn: Boolean): ExecutionResult {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "SHRI")
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        val d = duration(seconds, bn)
        return if (launch(intent)) {
            ok(tr(bn, "Asked the clock app to start a $d timer.", "ঘড়ি অ্যাপকে $d এর টাইমার চালু করতে বলেছি।"))
        } else {
            fail(tr(bn, "No clock app accepted the timer request.", "কোনো ঘড়ি অ্যাপ টাইমারের অনুরোধ নেয়নি।"))
        }
    }

    private fun setAlarm(hour: Int, minute: Int, bn: Boolean): ExecutionResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "SHRI")
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        val time = "%02d:%02d".format(hour, minute)
        return if (launch(intent)) {
            ok(tr(bn, "Asked the clock app to set an alarm for $time.", "ঘড়ি অ্যাপকে $time এর অ্যালার্ম সেট করতে বলেছি।"))
        } else {
            fail(tr(bn, "No clock app accepted the alarm request.", "কোনো ঘড়ি অ্যাপ অ্যালার্মের অনুরোধ নেয়নি।"))
        }
    }

    private fun openSettings(topic: String, bn: Boolean): ExecutionResult {
        val action = when (topic) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return if (launch(Intent(action))) ok(tr(bn, "Opened $topic settings.", "$topic সেটিংস খুলেছি।"))
        else fail(tr(bn, "Android wouldn't open $topic settings.", "অ্যান্ড্রয়েড $topic সেটিংস খুলতে দেয়নি।"))
    }

    private suspend fun media(command: MediaCommand, bn: Boolean): ExecutionResult {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val key = when (command) {
            MediaCommand.Play -> KeyEvent.KEYCODE_MEDIA_PLAY
            MediaCommand.Pause -> KeyEvent.KEYCODE_MEDIA_PAUSE
            MediaCommand.Next -> KeyEvent.KEYCODE_MEDIA_NEXT
            MediaCommand.Previous -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
        }
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))
        delay(700)
        return when (command) {
            MediaCommand.Pause ->
                if (!am.isMusicActive) ok(tr(bn, "Paused.", "থামিয়েছি।"))
                else fail(tr(bn, "I sent pause, but audio is still playing.", "থামানোর কমান্ড পাঠিয়েছি, কিন্তু এখনও গান বাজছে।"))
            MediaCommand.Play ->
                if (am.isMusicActive) ok(tr(bn, "Playing.", "চালু হয়েছে।"))
                else fail(tr(bn, "I sent play, but nothing started. Open a music app first.", "চালানোর কমান্ড পাঠিয়েছি, কিন্তু কিছু শুরু হয়নি। আগে একটা মিউজিক অ্যাপ খুলুন।"))
            else -> ok(
                tr(bn, "Sent the ${command.label} command. I can't confirm the track changed.", "${command.label} কমান্ড পাঠিয়েছি। গান বদলেছে কি না আমি নিশ্চিত হতে পারছি না।"),
            )
        }
    }
}
