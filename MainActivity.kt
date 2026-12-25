package com.example.myaiassistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.setPadding
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {
    private lateinit var chat: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var sendButton: TextView
    private lateinit var modeDemo: TextView
    private lateinit var modeOnline: TextView
    private lateinit var status: TextView
    private lateinit var tts: TextToSpeech

    private var onlineMode = false
    private var busy = false
    private var recognizer: SpeechRecognizer? = null
    private val history = mutableListOf<JSONObject>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(75, TimeUnit.SECONDS)
        .build()

    private val securePrefs by lazy {
        val masterKey = MasterKey.Builder(this)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            this,
            "chat_ai_secure_settings",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private val askMicPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startVoiceInput() else toast("Voice input के लिए microphone permission जरूरी है।")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildScreen()
        addMessage(
            false,
            "नमस्ते! मैं Chat AI हूँ। आप हिंदी या English में सवाल पूछ सकते हैं।\n\nOnline AI चलाने के लिए Settings में API details भरें। Offline Demo केवल sample reply देता है; इसमें असली offline AI model शामिल नहीं है।"
        )
        updateModeUi()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(12))
            setBackgroundColor(0xFFF5F7FC.toInt())
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(label("Chat AI", 24f, 0xFF17213B.toInt(), true))
        brand.addView(label("Your helpful AI assistant", 12f, 0xFF778099.toInt()))
        header.addView(brand, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val settings = actionPill("⚙ Settings", 0xFFE9ECFF.toInt(), 0xFF4355C8.toInt()) {
            showSettings()
        }
        header.addView(settings)
        root.addView(header)

        val modeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(16), 0, dp(10))
        }
        modeDemo = actionPill("Offline Demo", 0xFFFFFFFF.toInt(), 0xFF65708A.toInt()) { setMode(false) }
        modeOnline = actionPill("Online AI", 0xFFFFFFFF.toInt(), 0xFF65708A.toInt()) { setMode(true) }
        modeRow.addView(modeDemo, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(6) })
        modeRow.addView(modeOnline, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginStart = dp(6) })
        root.addView(modeRow)

        status = label("Offline Demo selected", 12f, 0xFF7B8499.toInt())
        status.setPadding(dp(2), 0, 0, dp(8))
        root.addView(status)

        val chatCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xFFFFFFFF.toInt(), dp(22).toFloat())
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(0, 0, 0, dp(4))
        }
        chat = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(chat, ScrollView.LayoutParams(-1, -2))
        chatCard.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(chatCard, LinearLayout.LayoutParams(-1, 0, 1f))

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(0xFFFFFFFF.toInt(), dp(24).toFloat())
            setPadding(dp(9), dp(7), dp(7), dp(7))
        }
        input = EditText(this).apply {
            hint = "अपना सवाल लिखें…"
            textSize = 15f
            setTextColor(0xFF1F2940.toInt())
            setHintTextColor(0xFF9AA2B4.toInt())
            background = null
            minHeight = dp(46)
            maxLines = 4
            setPadding(dp(8), dp(5), dp(5), dp(5))
            imeOptions = EditorInfo.IME_ACTION_SEND
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) { sendMessage(); true } else false
            }
        }
        composer.addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val mic = actionPill("🎙", 0xFFF0F2FA.toInt(), 0xFF48536E.toInt()) { requestVoiceInput() }
        composer.addView(mic, LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(6) })
        sendButton = actionPill("➤", 0xFF4D5FE0.toInt(), 0xFFFFFFFF.toInt()) { sendMessage() }
        composer.addView(sendButton, LinearLayout.LayoutParams(dp(46), dp(46)))
        root.addView(composer, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })

        val clear = TextView(this).apply {
            text = "Clear conversation"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(0xFF7B8499.toInt())
            setPadding(dp(8), dp(8), dp(8), dp(3))
            setOnClickListener { clearConversation() }
        }
        root.addView(clear)
        setContentView(root)
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun actionPill(text: String, bg: Int, fg: Int, action: () -> Unit) = TextView(this).apply {
        this.text = text
        textSize = 14f
        gravity = Gravity.CENTER
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(fg)
        background = rounded(bg, dp(15).toFloat())
        setPadding(dp(10), dp(8), dp(10), dp(8))
        isClickable = true
        isFocusable = true
        setOnClickListener { action() }
    }

    private fun rounded(color: Int, radius: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun setMode(online: Boolean) {
        onlineMode = online
        updateModeUi()
    }

    private fun updateModeUi() {
        modeDemo.background = rounded(if (!onlineMode) 0xFF4D5FE0.toInt() else 0xFFFFFFFF.toInt(), dp(15).toFloat())
        modeDemo.setTextColor(if (!onlineMode) 0xFFFFFFFF.toInt() else 0xFF65708A.toInt())
        modeOnline.background = rounded(if (onlineMode) 0xFF4D5FE0.toInt() else 0xFFFFFFFF.toInt(), dp(15).toFloat())
        modeOnline.setTextColor(if (onlineMode) 0xFFFFFFFF.toInt() else 0xFF65708A.toInt())
        status.text = if (onlineMode) "Online AI • API connection required" else "Offline Demo • sample responses only"
    }

    private fun addMessage(fromUser: Boolean, text: String) {
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = if (fromUser) Gravity.END else Gravity.START
            setPadding(0, dp(5), 0, dp(5))
        }
        val bubble = TextView(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(if (fromUser) 0xFFFFFFFF.toInt() else 0xFF26314A.toInt())
            setPadding(dp(14), dp(11), dp(14), dp(11))
            background = rounded(if (fromUser) 0xFF4D5FE0.toInt() else 0xFFF0F2F8.toInt(), dp(17).toFloat())
            maxWidth = (resources.displayMetrics.widthPixels * 0.76f).toInt()
        }
        line.addView(bubble)
        chat.addView(line)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun sendMessage() {
        if (busy) return
        val question = input.text.toString().trim()
        if (question.isEmpty()) return
        input.setText("")
        addMessage(true, question)

        if (!onlineMode) {
            val reply = "यह Offline Demo है। आपका message मिल गया: ‘$question’\n\nअसली AI जवाब पाने के लिए Online AI चुनें और Settings में किसी AI provider की API details भरें।"
            addMessage(false, reply)
            speak(reply)
            return
        }

        setBusy(true)
        status.text = "AI is thinking…"
        scope.launch {
            val result = try {
                withContext(Dispatchers.IO) { onlineReply(question) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Connection error: ${e.message ?: "Please try again."}"
            }
            addMessage(false, result)
            speak(result)
            setBusy(false)
            updateModeUi()
        }
    }

    private fun setBusy(value: Boolean) {
        busy = value
        sendButton.isEnabled = !value
        sendButton.alpha = if (value) 0.55f else 1f
        input.isEnabled = !value
    }

    private fun onlineReply(question: String): String {
        val settings = try { securePrefs } catch (_: Exception) {
            return "Secure settings initialize नहीं हो पाईं। App data clear करके API settings दोबारा save करें।"
        }
        val url = settings.getString("url", "https://api.openai.com/v1/chat/completions").orEmpty().trim()
        val key = settings.getString("key", "").orEmpty().trim()
        val model = settings.getString("model", "gpt-4o-mini").orEmpty().trim()
        val parsedUrl = url.toHttpUrlOrNull()
        if (parsedUrl == null || parsedUrl.scheme != "https") {
            return "Settings में valid HTTPS API endpoint भरें। उदाहरण: https://api.openai.com/v1/chat/completions"
        }
        if (key.isBlank() || model.isBlank()) return "पहले Settings में API key और model name भरें।"

        history.add(JSONObject().put("role", "user").put("content", question))
        while (history.size > 20) history.removeAt(0)
        return try {
            val messageArray = JSONArray()
            history.forEach { messageArray.put(it) }
            val body = JSONObject()
                .put("model", model)
                .put("messages", messageArray)
                .toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(parsedUrl)
                .header("Authorization", "Bearer $key")
                .header("Content-Type", "application/json")
                .post(body)
                .build()
            client.newCall(request).execute().use { response ->
                val responseText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    history.removeAt(history.lastIndex)
                    "API error ${response.code}: ${responseText.take(350)}"
                } else {
                    val content = extractAssistantText(JSONObject(responseText))
                    if (content.isBlank()) {
                        history.removeAt(history.lastIndex)
                        "API से खाली जवाब मिला। Endpoint और model settings जाँचें।"
                    } else {
                        history.add(JSONObject().put("role", "assistant").put("content", content))
                        while (history.size > 20) history.removeAt(0)
                        content
                    }
                }
            }
        } catch (e: Exception) {
            if (history.isNotEmpty() && history.last().optString("role") == "user") history.removeAt(history.lastIndex)
            "Connection error: ${e.message ?: "Network unavailable. Please try again."}"
        }
    }

    private fun extractAssistantText(json: JSONObject): String {
        val content = json.optJSONArray("choices")?.optJSONObject(0)
            ?.optJSONObject("message")?.opt("content")
        return when (content) {
            is String -> content.trim()
            is JSONArray -> buildString {
                for (i in 0 until content.length()) {
                    val part = content.optJSONObject(i)
                    append(part?.optString("text").orEmpty())
                }
            }.trim()
            else -> ""
        }
    }

    private fun showSettings() {
        val current = try { securePrefs } catch (e: Exception) {
            toast("Secure settings open नहीं हो पाईं: ${e.localizedMessage ?: "Unknown error"}")
            return
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val endpoint = settingField("API endpoint", "https://api.openai.com/v1/chat/completions", current.getString("url", "https://api.openai.com/v1/chat/completions"))
        val apiKey = settingField("API key (saved encrypted)", "Paste your API key", current.getString("key", ""), true)
        val model = settingField("Model name", "e.g. gpt-4o-mini", current.getString("model", "gpt-4o-mini"))
        panel.addView(endpoint)
        panel.addView(apiKey)
        panel.addView(model)
        AlertDialog.Builder(this)
            .setTitle("Online AI settings")
            .setMessage("Use an HTTPS chat-completions endpoint from your AI provider. Never share your API key.")
            .setView(panel)
            .setPositiveButton("Save") { _, _ ->
                val urlText = endpoint.text.toString().trim()
                if (urlText.toHttpUrlOrNull()?.scheme != "https") {
                    toast("Please enter a valid HTTPS endpoint.")
                    return@setPositiveButton
                }
                current.edit()
                    .putString("url", urlText)
                    .putString("key", apiKey.text.toString().trim())
                    .putString("model", model.text.toString().trim())
                    .apply()
                toast("Settings saved securely on this phone.")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun settingField(title: String, hintText: String, value: String?, secret: Boolean = false): EditText {
        val field = EditText(this).apply {
            hint = hintText
            setText(value.orEmpty())
            textSize = 14f
            setSingleLine(true)
            inputType = if (secret) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            if (secret) transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
        }
        field.contentDescription = title
        return field
    }

    private fun requestVoiceInput() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startVoiceInput()
        } else {
            askMicPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startVoiceInput() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("इस फोन पर speech recognition उपलब्ध नहीं है।")
            return
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { speech ->
            speech.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    input.setText(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty())
                    input.setSelection(input.text.length)
                    recognizer?.destroy()
                    recognizer = null
                }
                override fun onError(error: Int) {
                    toast("Voice input नहीं हो पाया। दोबारा कोशिश करें।")
                    recognizer?.destroy()
                    recognizer = null
                }
                override fun onReadyForSpeech(params: Bundle?) { status.text = "Listening… बोलिए" }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { updateModeUi() }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "अपना सवाल बोलिए")
            }
            try { speech.startListening(intent) } catch (_: Exception) {
                speech.destroy()
                recognizer = null
                toast("Voice input शुरू नहीं हो पाया।")
            }
        }
    }

    private fun clearConversation() {
        if (busy) return
        history.clear()
        chat.removeAllViews()
        addMessage(false, "नई बातचीत शुरू हो गई है। बताइए, मैं आपकी क्या मदद करूँ?")
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            val hindiResult = tts.setLanguage(Locale("hi", "IN"))
            if (hindiResult == TextToSpeech.LANG_MISSING_DATA || hindiResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.language = Locale.getDefault()
            }
        }
    }

    private fun speak(text: String) {
        if (::tts.isInitialized) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "chat_ai_reply")
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    override fun onDestroy() {
        recognizer?.destroy()
        recognizer = null
        scope.cancel()
        if (::tts.isInitialized) tts.shutdown()
        super.onDestroy()
    }
}
