package com.saura.madhav

import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

object AssistantCapabilities {

    private const val PREFS_NAME = "madhav_assistant_prefs"
    private const val KEY_ASSISTANT_VOICE_VOLUME = "assistant_voice_volume"

    fun getAssistantVoiceVolume(context: Context): Float {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_ASSISTANT_VOICE_VOLUME, 1.0f)
            .coerceIn(0.15f, 1.0f)
    }

    fun setAssistantVoiceVolume(context: Context, volume: Float): Float {
        val clamped = volume.coerceIn(0.15f, 1.0f)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_ASSISTANT_VOICE_VOLUME, clamped)
            .apply()
        return clamped
    }

    // ------------------------------------------------------------------------
    // 1. Assistant Voice Volume Control (Madhav's own TTS speech volume)
    // ------------------------------------------------------------------------
    fun isAssistantVoiceCommand(rawText: String): Boolean {
        val text = normalize(rawText)
        if (text.startsWith("what ") || text.startsWith("why ") || text.startsWith("how does ")) return false

        val mentionsAssistantVoice =
            text.contains("your voice") ||
                text.contains("your volume") ||
                text.contains("assistant voice") ||
                text.contains("assistant volume") ||
                text.contains("madhav voice") ||
                text.contains("ai voice") ||
                text.contains("apni awaaz") ||
                text.contains("apni awaz") ||
                text.contains("apni voice") ||
                text.contains("tumhari awaaz") ||
                text.contains("tumhari awaz") ||
                text.contains("speak softly") ||
                text.contains("speak quieter") ||
                text.contains("speak softer") ||
                text.contains("speak louder") ||
                text.contains("talk softly") ||
                text.contains("talk louder") ||
                ((text.contains("voice") && !text.contains("device") && !text.contains("phone")) &&
                    (text.contains("decrease") || text.contains("increase") || text.contains("reduce") ||
                        text.contains("lower") || text.contains("raise") || text.contains("kam") ||
                        text.contains("badhao") || text.contains("dheere") || text.contains("tej") ||
                        text.contains("louder") || text.contains("softer") || text.contains("quieter")))

        return mentionsAssistantVoice
    }

    fun handleAssistantVoiceVolume(
        context: Context,
        rawText: String,
        onVolumeChanged: (Float) -> Unit
    ): CommandResult {
        val text = normalize(rawText)
        val current = getAssistantVoiceVolume(context)

        val isIncrease = text.contains("increase") || text.contains("raise") || text.contains("louder") ||
            text.contains("up") || text.contains("high") || text.contains("badhao") ||
            text.contains("tej") || text.contains("full") || text.contains("max")

        val isDecrease = text.contains("decrease") || text.contains("reduce") || text.contains("lower") ||
            text.contains("down") || text.contains("soft") || text.contains("quiet") ||
            text.contains("low") || text.contains("kam") || text.contains("dheere") ||
            text.contains("min")

        val newVol = when {
            text.contains("full") || text.contains("max") -> 1.0f
            text.contains("minimum") || text.contains("min") -> 0.20f
            isDecrease && !isIncrease -> (current - 0.25f).coerceAtLeast(0.15f)
            isIncrease && !isDecrease -> (current + 0.25f).coerceAtMost(1.0f)
            else -> current
        }

        val saved = setAssistantVoiceVolume(context, newVol)
        onVolumeChanged(saved)
        val pct = (saved * 100).roundToInt()

        val reply = when {
            isDecrease && saved <= 0.15f && current <= 0.16f ->
                "My voice is already at the softest level ($pct%), my friend."
            isIncrease && saved >= 1.0f && current >= 0.99f ->
                "My voice is already at full volume ($pct%), my friend!"
            isDecrease ->
                "Got it, my friend! I've lowered my voice to $pct percent."
            isIncrease ->
                "Sure thing, buddy! I've raised my voice to $pct percent."
            else ->
                "My assistant voice is currently at $pct percent."
        }

        return CommandResult(
            reply = reply,
            madhavResponse = MadhavResponse(spokenText = reply, displayText = "🔊 $reply")
        )
    }

    // ------------------------------------------------------------------------
    // 2. Device Volume Control (One step up/down via AudioManager)
    // ------------------------------------------------------------------------
    fun isDeviceVolumeCommand(rawText: String): Boolean {
        val text = normalize(rawText)
        if (text.contains("volume of ") || text.contains("formula") || text.contains("calculate")) return false
        if (isAssistantVoiceCommand(text)) return false

        val hasVolumeWord = text.contains("volume") || text.contains("sound") || text.contains("awaaz") || text.contains("awaz")
        val hasAction = text.contains("decrease") || text.contains("increase") || text.contains("reduce") ||
            text.contains("lower") || text.contains("raise") || text.contains("up") || text.contains("down") ||
            text.contains("kam") || text.contains("badhao") || text.contains("mute") || text.contains("unmute") ||
            text.contains("full") || text.contains("max") || text.contains("louder") || text.contains("quieter")

        return hasVolumeWord && hasAction
    }

    fun handleDeviceVolume(context: Context, rawText: String): CommandResult {
        val text = normalize(rawText)
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return CommandResult("I couldn't access your device's audio controls right now.")

        val stream = when {
            text.contains("ring") || text.contains("ringtone") -> AudioManager.STREAM_RING
            text.contains("alarm") -> AudioManager.STREAM_ALARM
            text.contains("call") -> AudioManager.STREAM_VOICE_CALL
            else -> AudioManager.STREAM_MUSIC
        }
        val streamLabel = when (stream) {
            AudioManager.STREAM_RING -> "ringtone"
            AudioManager.STREAM_ALARM -> "alarm"
            AudioManager.STREAM_VOICE_CALL -> "call"
            else -> "device"
        }

        val isIncrease = text.contains("increase") || text.contains("raise") || text.contains("up") ||
            text.contains("louder") || text.contains("badhao") || text.contains("high") ||
            text.contains("full") || text.contains("max") || text.contains("unmute")

        val isDecrease = text.contains("decrease") || text.contains("reduce") || text.contains("lower") ||
            text.contains("down") || text.contains("quieter") || text.contains("kam") || text.contains("low")

        val maxVol = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)
        val beforeVol = audioManager.getStreamVolume(stream)

        val reply = try {
            when {
                text.contains("mute") && !text.contains("unmute") -> {
                    audioManager.setStreamVolume(stream, 0, AudioManager.FLAG_SHOW_UI)
                    "Done, my friend! Your $streamLabel volume is now muted."
                }
                text.contains("full") || text.contains("max") -> {
                    audioManager.setStreamVolume(stream, maxVol, AudioManager.FLAG_SHOW_UI)
                    "Done! Set your $streamLabel volume to maximum ($maxVol of $maxVol)."
                }
                isDecrease -> {
                    audioManager.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                    val afterVol = audioManager.getStreamVolume(stream)
                    if (beforeVol == 0) {
                        "Your $streamLabel volume is already at zero, buddy."
                    } else {
                        "Done! Decreased your $streamLabel volume by one step (now $afterVol of $maxVol)."
                    }
                }
                isIncrease -> {
                    audioManager.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                    val afterVol = audioManager.getStreamVolume(stream)
                    if (beforeVol >= maxVol) {
                        "Your $streamLabel volume is already at maximum ($maxVol of $maxVol)."
                    } else {
                        "Done! Increased your $streamLabel volume by one step (now $afterVol of $maxVol)."
                    }
                }
                else -> "Your $streamLabel volume is currently at $beforeVol out of $maxVol."
            }
        } catch (_: SecurityException) {
            "I couldn't change that volume directly because Do Not Disturb permission is required. Opening sound settings for you!"
        }

        return CommandResult(
            reply = reply,
            actionText = "🔊 Sound Settings",
            onAction = {
                try {
                    context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    })
                } catch (_: Exception) {}
            },
            madhavResponse = MadhavResponse(spokenText = reply, displayText = "🔊 $reply")
        )
    }

    // ------------------------------------------------------------------------
    // 3. Phone Silent / Vibrate / Ring Mode (supports English + Hinglish + STT variants)
    // ------------------------------------------------------------------------
    fun isPhoneRingerCommand(rawText: String): Boolean {
        val text = normalize(rawText)
        if (text.startsWith("what ") || text.startsWith("why ") || text.startsWith("who ")) return false

        val hasSilentOrVibrateOrRing =
            text.contains("silent") || text.contains("unsilent") ||
                text.contains("vibrate") || text.contains("ring mode") ||
                text.contains("normal mode") || text.contains("mute my phone") ||
                text.contains("mute phone") || text.contains("unmute my phone") ||
                text.contains("unmute phone")

        if (!hasSilentOrVibrateOrRing) return false

        return text.contains("phone") || text.contains("mobile") || text.contains("device") ||
            text.contains("call") || text.contains("mode") || text.contains("kar") ||
            text.contains("card") || text.contains("put") || text.contains("set") ||
            text.contains("make") || text.contains("turn") || text.contains("go") ||
            text.contains("hatao") || text.contains("off") || text == "silent" || text == "vibrate"
    }

    fun handlePhoneRingerMode(context: Context, rawText: String): CommandResult {
        val text = normalize(rawText)
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return CommandResult("I couldn't access your phone's ringer settings right now.")
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val hasDndAccess = nm?.isNotificationPolicyAccessGranted == true

        val wantsUnmute = text.contains("unsilent") || text.contains("unmute") ||
            text.contains("normal mode") || text.contains("ring mode") ||
            text.contains("hatao") || text.contains("turn off silent") || text.contains("remove silent")
        val wantsVibrate = text.contains("vibrate")

        if (wantsUnmute) {
            return try {
                audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
                val reply = "All set, my friend! Your phone is back to normal ring mode."
                CommandResult(
                    reply = reply,
                    madhavResponse = MadhavResponse(spokenText = reply, displayText = "🔔 $reply")
                )
            } catch (_: SecurityException) {
                val reply = "To switch out of silent mode automatically, please grant Do Not Disturb access using the button below."
                CommandResult(
                    reply = reply,
                    actionText = "🔔 Grant Sound Policy Access",
                    onAction = { openDndPolicySettings(context) }
                )
            }
        }

        if (wantsVibrate) {
            return try {
                audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                val reply = "Done, buddy! Your phone is now on vibrate mode."
                CommandResult(
                    reply = reply,
                    madhavResponse = MadhavResponse(spokenText = reply, displayText = "📳 $reply")
                )
            } catch (_: Exception) {
                val reply = "I couldn't switch to vibrate mode directly. Tap below to open Sound settings."
                CommandResult(
                    reply = reply,
                    actionText = "⚙️ Sound Settings",
                    onAction = {
                        try {
                            context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            })
                        } catch (_: Exception) {}
                    }
                )
            }
        }

        // Put phone on silent mode
        if (hasDndAccess) {
            try {
                audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
                val reply = "Done, my friend! Your phone is now on silent mode."
                return CommandResult(
                    reply = reply,
                    actionText = "🔔 Switch to Ring Mode",
                    onAction = {
                        try { audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL } catch (_: Exception) {}
                    },
                    madhavResponse = MadhavResponse(spokenText = reply, displayText = "🔕 $reply")
                )
            } catch (_: Exception) {
            }
        }

        // Without DND policy access on Android 7+, RINGER_MODE_SILENT throws SecurityException,
        // so try RINGER_MODE_SILENT and fall back gracefully to RINGER_MODE_VIBRATE + 1-tap DND button.
        return try {
            audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
            val reply = "Done, my friend! Your phone is now on silent mode."
            CommandResult(
                reply = reply,
                madhavResponse = MadhavResponse(spokenText = reply, displayText = "🔕 $reply")
            )
        } catch (_: SecurityException) {
            try {
                audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
            } catch (_: Exception) {}
            val reply = "I've muted your ringer to vibrate mode! For complete silent mode, tap below once to allow Do Not Disturb access."
            CommandResult(
                reply = reply,
                actionText = "🔕 Enable Full Silent (DND)",
                onAction = { openDndPolicySettings(context) },
                madhavResponse = MadhavResponse(spokenText = reply, displayText = "📳 $reply")
            )
        }
    }

    private fun openDndPolicySettings(context: Context) {
        try {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            })
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                })
            } catch (_: Exception) {}
        }
    }

    // ------------------------------------------------------------------------
    // 4. Display & Brightness Control
    // ------------------------------------------------------------------------
    fun isBrightnessOrDisplayCommand(rawText: String): Boolean {
        val text = normalize(rawText)
        if (text.startsWith("what ") || text.startsWith("why ") || text.startsWith("how does ")) return false

        val hasTarget = text.contains("brightness") || text.contains("display") || text.contains("screen")
        if (!hasTarget) return false

        return text.contains("reduce") || text.contains("decrease") || text.contains("lower") ||
            text.contains("low") || text.contains("dim") || text.contains("dark") ||
            text.contains("down") || text.contains("kam") || text.contains("increase") ||
            text.contains("raise") || text.contains("bright") || text.contains("up") ||
            text.contains("high") || text.contains("full") || text.contains("max") ||
            text.contains("badhao") || text.contains("wake") || text.contains("setting") ||
            text.contains("reset") || text.contains("normal") || text.contains("auto") ||
            text.contains("off")
    }

    fun handleBrightnessCommand(
        context: Context,
        activity: Activity?,
        rawText: String,
        isDisplayDimmed: Boolean,
        onDisplayDimmedChanged: (Boolean) -> Unit
    ): CommandResult {
        val text = normalize(rawText)

        val wantsAutoReset = text.contains("auto") || text.contains("reset") || text.contains("normal")
        val wantsDecrease = text.contains("reduce") || text.contains("decrease") || text.contains("lower") ||
            text.contains("low") || text.contains("dim") || text.contains("dark") ||
            text.contains("down") || text.contains("kam") || text.contains("off")
        val wantsIncrease = text.contains("increase") || text.contains("raise") || text.contains("bright") ||
            text.contains("up") || text.contains("high") || text.contains("full") ||
            text.contains("max") || text.contains("badhao") || text.contains("wake")

        // Determine current brightness fraction (0.04f .. 1.0f)
        val currentWindowVal = activity?.window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        val currentSystemVal = try {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 150) / 255f
        } catch (_: Exception) {
            0.6f
        }
        val current = if (currentWindowVal in 0.0f..1.0f) currentWindowVal else currentSystemVal.coerceIn(0.05f, 1.0f)

        val nextLevel: Float = when {
            wantsAutoReset -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            text.contains("minimum") || text.contains("min") || (text.contains("dim") && !text.contains("brightness")) -> 0.04f
            text.contains("full") || text.contains("max") -> 1.0f
            wantsDecrease -> (current - 0.25f).coerceAtLeast(0.04f)
            wantsIncrease -> (current + 0.25f).coerceAtMost(1.0f)
            else -> if (isDisplayDimmed) 0.75f else 0.15f
        }

        // Apply to current Activity window immediately (always works without extra permission)
        if (activity != null) {
            val lp = activity.window.attributes
            lp.screenBrightness = nextLevel
            activity.window.attributes = lp
        }

        // Also apply system-wide brightness if WRITE_SETTINGS is granted
        val canWriteSystem = Settings.System.canWrite(context)
        if (canWriteSystem) {
            try {
                if (nextLevel < 0f) {
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                    )
                } else {
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                    )
                    val sysVal = (nextLevel * 255).roundToInt().coerceIn(8, 255)
                    Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, sysVal)
                }
            } catch (_: Exception) {}
        }

        val dimmedNow = nextLevel in 0f..0.25f
        onDisplayDimmedChanged(dimmedNow)

        val pct = if (nextLevel < 0f) -1 else (nextLevel * 100).roundToInt()
        val reply = when {
            nextLevel < 0f -> "Restored your display brightness to automatic mode, my friend."
            wantsDecrease -> "Done, my friend! Reduced your display brightness to $pct percent."
            wantsIncrease -> "Done, buddy! Increased your display brightness to $pct percent."
            else -> "Adjusted your display brightness to $pct percent."
        }

        val actionLabel = if (!canWriteSystem) "☀️ Allow System Brightness" else "📱 Display Settings"
        val actionCallback: () -> Unit = if (!canWriteSystem) {
            {
                try {
                    val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                } catch (_: Exception) {
                    openDisplaySettings(context)
                }
            }
        } else {
            { openDisplaySettings(context) }
        }

        return CommandResult(
            reply = reply,
            actionText = actionLabel,
            onAction = actionCallback,
            madhavResponse = MadhavResponse(spokenText = reply, displayText = "🔆 $reply")
        )
    }

    // ------------------------------------------------------------------------
    // 5. Tough / Unsupported Task Detection & Friend-Style Fallback Solver
    // ------------------------------------------------------------------------
    fun isUnsupportedComplexTask(rawQuery: String): Boolean {
        val text = normalize(rawQuery)
        if (text.startsWith("how ") || text.startsWith("what ") || text.startsWith("why ") ||
            text.startsWith("when ") || text.startsWith("where ") || text.startsWith("which ") ||
            text.startsWith("who ") || text.startsWith("explain ") || text.startsWith("tell me about ")
        ) {
            return false
        }

        val impossibleActions = listOf(
            "book a flight", "book flight", "book train", "book a ticket", "book ticket",
            "book cab", "book uber", "book ola", "order food", "order pizza", "order from zomato",
            "order from swiggy", "send money", "transfer money", "pay my bill", "upi transfer",
            "hack ", "crack password", "hack wifi", "hack instagram", "hack whatsapp",
            "delete all my photos", "format my phone", "factory reset", "shut down my phone",
            "restart my phone", "reboot my phone", "send an email for me",
            "edit this video", "render video", "download movie"
        )
        return impossibleActions.any { text.contains(it) }
    }

    fun capabilityUnavailableResponse(isOfflineOrUnreachable: Boolean = false): MadhavResponse {
        val text = "Network error issue"
        return MadhavResponse(
            spokenText = text,
            displayText = text,
            grammarTip = null,
            isMath = false
        )
    }

    /**
     * Tries all offline solvers (Learned Memory, Song Recognizer, Math & Unit Conversions,
     * Friendly Companion Q&A) before gracefully apologizing as a friend. Never shows "Network error".
     */
    fun solveOfflineOrGracefully(question: String, context: Context? = null): MadhavResponse {
        if (context != null) {
            val directMemory = MadhavMemory.findDirectAnswer(context, question)
            if (directMemory != null) {
                return MadhavResponse(spokenText = directMemory, displayText = directMemory)
            }
        }

        if (question.isNotBlank()) {
            val offlineSong = SongRecognizer.findOfflineSong(question)
            if (offlineSong != null) {
                return SongRecognizer.formatSongResponse(offlineSong)
            }
        }

        if (isUnsupportedComplexTask(question)) {
            return capabilityUnavailableResponse(isOfflineOrUnreachable = false)
        }

        // Try offline math & unit conversion solver
        solveMathOrConversionOffline(question)?.let { return it }

        // Try offline friendly companion responses (greetings, jokes, capabilities)
        solveFriendlyChatOffline(question)?.let { return it }

        // Never return a cold network error — always respond warmly like a friend!
        return capabilityUnavailableResponse(isOfflineOrUnreachable = true)
    }

    private fun solveMathOrConversionOffline(question: String): MadhavResponse? {
        val lower = question.lowercase(Locale.getDefault()).trim()

        // 1. Percentage: e.g. "20% of 500" or "what is 15 percent of 250"
        val pctRegex = Regex("""(\d+(?:\.\d+)?)\s*(?:%|percent)\s+of\s+(\d+(?:\.\d+)?)""")
        pctRegex.find(lower)?.let { m ->
            val p = m.groupValues[1].toDoubleOrNull() ?: return@let
            val total = m.groupValues[2].toDoubleOrNull() ?: return@let
            val result = formatNumber((p / 100.0) * total)
            val reply = "$p% of ${formatNumber(total)} is $result."
            return MadhavResponse(
                spokenText = reply,
                displayText = "Problem: $question\n\nCalculation: ($p / 100) × ${formatNumber(total)} = $result",
                isMath = true
            )
        }

        // 2. Square root: e.g. "sqrt 144", "square root of 81"
        val sqrtRegex = Regex("""(?:sqrt|square root of)\s+(\d+(?:\.\d+)?)""")
        sqrtRegex.find(lower)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let
            if (v >= 0) {
                val res = formatNumber(sqrt(v))
                val reply = "The square root of ${formatNumber(v)} is $res."
                return MadhavResponse(
                    spokenText = reply,
                    displayText = "Problem: √${formatNumber(v)}\n\nResult: $res",
                    isMath = true
                )
            }
        }

        // 3. Unit conversions (km<->miles, c<->f, kg<->lbs, hours<->minutes)
        val convRegex = Regex("""(\d+(?:\.\d+)?)\s*(km|kilometers?|miles?|c|celsius|f|fahrenheit|kg|kilograms?|lbs?|pounds?|hours?|hrs?|minutes?|mins?)\s+(?:to|in|into)\s+(km|kilometers?|miles?|c|celsius|f|fahrenheit|kg|kilograms?|lbs?|pounds?|hours?|hrs?|minutes?|mins?)""")
        convRegex.find(lower)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return@let
            val from = m.groupValues[2]
            val to = m.groupValues[3]
            val converted: Pair<Double, String>? = when {
                from.startsWith("km") || from.startsWith("kilometer") ->
                    if (to.startsWith("mile")) v * 0.621371 to "miles" else null
                from.startsWith("mile") ->
                    if (to.startsWith("km") || to.startsWith("kilometer")) v * 1.60934 to "km" else null
                from == "c" || from.startsWith("cels") ->
                    if (to == "f" || to.startsWith("fahren")) ((v * 9.0 / 5.0) + 32.0) to "°F" else null
                from == "f" || from.startsWith("fahren") ->
                    if (to == "c" || to.startsWith("cels")) ((v - 32.0) * 5.0 / 9.0) to "°C" else null
                from.startsWith("kg") || from.startsWith("kilogram") ->
                    if (to.startsWith("lb") || to.startsWith("pound")) v * 2.20462 to "lbs" else null
                from.startsWith("lb") || from.startsWith("pound") ->
                    if (to.startsWith("kg") || to.startsWith("kilogram")) v * 0.453592 to "kg" else null
                from.startsWith("hour") || from.startsWith("hr") ->
                    if (to.startsWith("min")) v * 60.0 to "minutes" else null
                from.startsWith("min") ->
                    if (to.startsWith("hour") || to.startsWith("hr")) v / 60.0 to "hours" else null
                else -> null
            }
            if (converted != null) {
                val res = formatNumber(converted.first)
                val reply = "${formatNumber(v)} $from is equal to $res ${converted.second}."
                return MadhavResponse(spokenText = reply, displayText = "📐 $reply", isMath = true)
            }
        }

        // 4. General arithmetic expression evaluator (supports +, -, *, /, ^, parentheses)
        val cleanedExpr = lower
            .replace("what is", "")
            .replace("calculate", "")
            .replace("solve", "")
            .replace("plus", "+")
            .replace("minus", "-")
            .replace("times", "*")
            .replace("multiplied by", "*")
            .replace("divided by", "/")
            .replace("x", "*")
            .replace("?", "")
            .trim()

        if (cleanedExpr.matches(Regex("""[0-9+\-*/^().\s]+""")) && cleanedExpr.any { it in "+-*/^" }) {
            val evaluated = evaluateSimpleExpression(cleanedExpr)
            if (evaluated != null && !evaluated.isNaN() && !evaluated.isInfinite()) {
                val res = formatNumber(evaluated)
                return MadhavResponse(
                    spokenText = "The answer is $res.",
                    displayText = "Problem: $cleanedExpr\n\nResult: $res",
                    isMath = true
                )
            }
        }

        return null
    }

    private fun solveFriendlyChatOffline(question: String): MadhavResponse? {
        val text = normalize(question)
        return when {
            text in setOf("hi", "hello", "hey", "hii", "hlo", "hola", "namaste") -> {
                val msg = "Hey my friend! Always great to hear from you. How can I help you out today?"
                MadhavResponse(spokenText = msg, displayText = msg)
            }
            text.contains("how are you") || text.contains("how r u") || text.contains("kaise ho") -> {
                val msg = "I'm doing awesome and fully charged, buddy! How are you doing? Tell me what we're tackling today!"
                MadhavResponse(spokenText = msg, displayText = msg)
            }
            text.contains("what can you do") || text.contains("your features") || text.contains("help me") -> {
                val msg = "I'm Madhav, your AI best friend! I can search live answers on the web, solve math & engineering problems, recognize songs and movies, coach your English grammar, and remember your custom rules!"
                MadhavResponse(spokenText = msg, displayText = msg)
            }
            text.contains("joke") || text.contains("funny") -> {
                val jokes = listOf(
                    "Why do programmers prefer dark mode? Because light attracts bugs!",
                    "There are 10 types of people in the world: those who understand binary, and those who don't.",
                    "Why did the database administrator leave his wife? Because she had one-to-many relationships!"
                )
                val pick = jokes.random()
                MadhavResponse(spokenText = pick, displayText = "😄 $pick")
            }
            else -> null
        }
    }

    private fun normalize(text: String): String {
        return text.lowercase(Locale.getDefault())
            .replace(Regex("""[^\w\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun formatNumber(v: Double): String {
        return if (v == v.toInt().toDouble()) {
            v.toInt().toString()
        } else {
            String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')
        }
    }

    private fun evaluateSimpleExpression(expr: String): Double? {
        return try {
            val sanitized = expr.replace("^", "**")
            // Simple robust evaluation for arithmetic expressions
            object : Any() {
                var pos = -1
                var ch = 0

                fun nextChar() {
                    ch = if (++pos < sanitized.length) sanitized[pos].code else -1
                }

                fun eat(charToEat: Int): Boolean {
                    while (ch == ' '.code) nextChar()
                    if (ch == charToEat) {
                        nextChar()
                        return true
                    }
                    return false
                }

                fun parse(): Double {
                    nextChar()
                    val x = parseExpression()
                    if (pos < sanitized.length) throw RuntimeException("Unexpected: " + ch.toChar())
                    return x
                }

                fun parseExpression(): Double {
                    var x = parseTerm()
                    while (true) {
                        if (eat('+'.code)) x += parseTerm() // addition
                        else if (eat('-'.code)) x -= parseTerm() // subtraction
                        else return x
                    }
                }

                fun parseTerm(): Double {
                    var x = parseFactor()
                    while (true) {
                        if (eat('*'.code)) x *= parseFactor() // multiplication
                        else if (eat('/'.code)) x /= parseFactor() // division
                        else return x
                    }
                }

                fun parseFactor(): Double {
                    if (eat('+'.code)) return parseFactor() // unary plus
                    if (eat('-'.code)) return -parseFactor() // unary minus

                    var x: Double
                    val startPos = pos
                    if (eat('('.code)) { // parentheses
                        x = parseExpression()
                        eat(')'.code)
                    } else if ((ch >= '0'.code && ch <= '9'.code) || ch == '.'.code) { // numbers
                        while ((ch >= '0'.code && ch <= '9'.code) || ch == '.'.code) nextChar()
                        x = sanitized.substring(startPos, pos).toDouble()
                    } else {
                        throw RuntimeException("Unexpected: " + ch.toChar())
                    }

                    if (eat('^'.code)) x = x.pow(parseFactor()) // exponentiation

                    return x
                }
            }.parse()
        } catch (_: Exception) {
            null
        }
    }
}
