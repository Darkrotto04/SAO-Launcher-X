package com.aincrad.launcher.keyboard

import android.Manifest
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.inputmethodservice.InputMethodService
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.InputType
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Keyboard bergaya SAO (InputMethodService + Compose).
 * Fitur: saran kata & koreksi typo, belajar kata (lokal, tidak dari kolom sandi), geser spasi = gerak kursor,
 * tahan hapus = hapus berulang / geser kiri = hapus kata, tahan huruf = angka/simbol, shift & caps lock,
 * huruf besar otomatis, spasi 2x = titik, emoji, riwayat clipboard, ketik suara, numpad otomatis, tema SAO.
 * Tidak ada yang dikirim ke internet.
 */
class SaoKeyboardService : InputMethodService(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedState = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    lateinit var prefs: KeyboardPrefs
    lateinit var words: WordBank

    // State yang diamati UI
    val editor = mutableStateOf(EditorKind.TEXT)
    val enterLabel = mutableStateOf("↵")
    val suggestions = mutableStateOf<List<String>>(emptyList())
    val shift = mutableStateOf(ShiftState.OFF)
    val clipboard = mutableStateListOf<String>()
    val listening = mutableStateOf(false)
    val privateField = mutableStateOf(false)

    private var lastSpaceAt = 0L
    private var recognizer: SpeechRecognizer? = null
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        val cm = getSystemService(ClipboardManager::class.java)
        val t = runCatching { cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() }.getOrNull()
        if (!t.isNullOrBlank()) {
            clipboard.remove(t)
            clipboard.add(0, t.take(2000))
            while (clipboard.size > 25) clipboard.removeAt(clipboard.lastIndex)
        }
    }

    override fun onCreate() {
        super.onCreate()
        savedState.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        prefs = KeyboardPrefs(this)
        words = WordBank(this)
        runCatching { getSystemService(ClipboardManager::class.java).addPrimaryClipChangedListener(clipListener) }
    }

    override fun onCreateInputView(): View {
        window.window?.decorView?.let { d ->
            d.setViewTreeLifecycleOwner(this)
            d.setViewTreeViewModelStoreOwner(this)
            d.setViewTreeSavedStateRegistryOwner(this)
        }
        return ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@SaoKeyboardService)
            setViewTreeViewModelStoreOwner(this@SaoKeyboardService)
            setViewTreeSavedStateRegistryOwner(this@SaoKeyboardService)
            setContent { SaoKeyboardView(this@SaoKeyboardService) }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        styleTick.intValue++
        super.onStartInputView(info, restarting)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        val type = info?.inputType ?: 0
        val cls = type and InputType.TYPE_MASK_CLASS
        val variation = type and InputType.TYPE_MASK_VARIATION
        editor.value = when (cls) {
            InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME -> EditorKind.NUMBER
            else -> EditorKind.TEXT
        }
        // Kolom sandi / tanpa saran: jangan belajar & jangan tampilkan saran
        privateField.value = variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
            (cls == InputType.TYPE_CLASS_NUMBER && (type and InputType.TYPE_NUMBER_VARIATION_PASSWORD) != 0) ||
            (type and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0 ||
            (info?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
        enterLabel.value = when ((info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_GO -> "BUKA"
            EditorInfo.IME_ACTION_SEARCH -> "CARI"
            EditorInfo.IME_ACTION_SEND -> "KIRIM"
            EditorInfo.IME_ACTION_NEXT -> "LANJUT"
            EditorInfo.IME_ACTION_DONE -> "OK"
            else -> "↵"
        }
        shift.value = ShiftState.OFF
        cachedBefore = ""
        cachedCaps = 0
        refreshSuggestions()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        stopVoice()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    }

    override fun onDestroy() {
        runCatching { getSystemService(ClipboardManager::class.java).removePrimaryClipChangedListener(clipListener) }
        recognizer?.destroy()
        icExec.shutdownNow()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }

    override fun onUpdateSelection(oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, candidatesStart: Int, candidatesEnd: Int) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        refreshSuggestions()
    }

    // ---- Baca teks editor di thread latar + debounce.
    // Kolom web (WebView/Chrome) menjawab getTextBeforeCursor dengan lambat; bila dipanggil di thread utama
    // setiap ketukan, keyboard macet. Hasil disimpan di cache dan dipakai oleh aksi ketik.
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val icExec = java.util.concurrent.Executors.newSingleThreadExecutor()
    /** Naik tiap keyboard tampil agar setelan tema/font terbaru dipakai. */
    val styleTick = androidx.compose.runtime.mutableIntStateOf(0)
    @Volatile private var cachedBefore = ""
    @Volatile private var cachedCaps = 0
    private val refreshTask = Runnable {
        val ic = currentInputConnection ?: return@Runnable
        val type = currentInputEditorInfo?.inputType ?: 0
        icExec.execute {
            val before = runCatching { ic.getTextBeforeCursor(32, 0)?.toString() }.getOrNull() ?: ""
            val caps = runCatching { ic.getCursorCapsMode(type) }.getOrDefault(0)
            mainHandler.post {
                cachedBefore = before
                cachedCaps = caps
                applySuggestionsAndCaps()
            }
        }
    }
    private fun scheduleRefresh() {
        mainHandler.removeCallbacks(refreshTask)
        mainHandler.postDelayed(refreshTask, 90)
    }
    private fun localType(t: String) { cachedBefore = (cachedBefore + t).takeLast(32) }

    // ------------------------------------------------------------------ aksi ketik

    fun feedback(view: View?) {
        if (prefs.vibrate) view?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (prefs.sound) runCatching { getSystemService(android.media.AudioManager::class.java).playSoundEffect(android.media.AudioManager.FX_KEYPRESS_STANDARD, 0.5f) }
    }

    fun typeChar(raw: String) {
        val ic = currentInputConnection ?: return
        val s = if (shift.value != ShiftState.OFF) raw.uppercase() else raw
        if (!s[0].isLetterOrDigit() && s != "'") learnCurrentWord()
        ic.commitText(s, 1)
        localType(s)
        if (shift.value == ShiftState.ONCE) shift.value = ShiftState.OFF
        refreshSuggestions()
    }

    fun space() {
        val ic = currentInputConnection ?: return
        val now = System.currentTimeMillis()
        val before = cachedBefore.takeLast(2)
        learnCurrentWord()
        if (prefs.doubleSpacePeriod && now - lastSpaceAt < 450 && before.length == 2 && before[1] == ' ' && before[0].isLetterOrDigit()) {
            ic.deleteSurroundingText(1, 0)
            ic.commitText(". ", 1)
            cachedBefore = cachedBefore.dropLast(1); localType(". ")
        } else {
            ic.commitText(" ", 1)
            localType(" ")
        }
        lastSpaceAt = now
        autoCapitalize()
        refreshSuggestions()
    }

    fun backspace() {
        val ic = currentInputConnection ?: return
        // Tanpa getSelectedText (lambat di kolom web): DEL menghapus seleksi atau 1 karakter
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        cachedBefore = cachedBefore.dropLast(1)
        autoCapitalize()
        refreshSuggestions()
    }

    /** Hapus satu kata ke kiri. */
    fun deleteWord() {
        val ic = currentInputConnection ?: return
        val before = cachedBefore
        if (before.isEmpty()) return
        val trimmed = before.trimEnd()
        val cut = before.length - trimmed.length + (trimmed.length - (trimmed.lastIndexOfAny(charArrayOf(' ', '\n')) + 1))
        ic.deleteSurroundingText(cut.coerceAtLeast(1), 0)
        cachedBefore = cachedBefore.dropLast(cut.coerceAtLeast(1))
        refreshSuggestions()
    }

    fun enter() {
        val ic = currentInputConnection ?: return
        learnCurrentWord()
        val action = (currentInputEditorInfo?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val multiLine = ((currentInputEditorInfo?.inputType ?: 0) and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        if (!multiLine && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) ic.performEditorAction(action)
        else ic.commitText("\n", 1)
        autoCapitalize()
    }

    fun moveCursor(steps: Int) {
        val code = if (steps < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        repeat(kotlin.math.abs(steps)) { sendDownUpKeyEvents(code) }
    }

    fun commitRaw(text: String) {
        currentInputConnection?.commitText(text, 1)
        localType(text)
        refreshSuggestions()
    }

    fun pickSuggestion(word: String) {
        val ic = currentInputConnection ?: return
        val cur = currentWord()
        if (cur.isNotEmpty()) ic.deleteSurroundingText(cur.length, 0)
        ic.commitText("$word ", 1)
        cachedBefore = cachedBefore.dropLast(cur.length); localType("$word ")
        if (prefs.learn && !privateField.value) words.learn(word)
        shift.value = ShiftState.OFF
        refreshSuggestions()
    }

    fun selectAll() { currentInputConnection?.performContextMenuAction(android.R.id.selectAll) }
    fun copy() { currentInputConnection?.performContextMenuAction(android.R.id.copy) }
    fun cut() { currentInputConnection?.performContextMenuAction(android.R.id.cut) }
    fun paste() { currentInputConnection?.performContextMenuAction(android.R.id.paste) }
    fun undo() { sendDownUpKeyEventsWithMeta(KeyEvent.KEYCODE_Z, KeyEvent.META_CTRL_ON) }

    private fun sendDownUpKeyEventsWithMeta(code: Int, meta: Int) {
        val ic = currentInputConnection ?: return
        val t = android.os.SystemClock.uptimeMillis()
        ic.sendKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0, meta))
        ic.sendKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0, meta))
    }

    fun switchKeyboard() {
        if (!switchToNextInputMethod(false)) {
            getSystemService(android.view.inputmethod.InputMethodManager::class.java).showInputMethodPicker()
        }
    }

    fun openSettings() {
        startActivity(Intent(this, SaoKeyboardSettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun currentWord(): String {
        return cachedBefore.takeLastWhile { it.isLetterOrDigit() || it == '\'' }
    }

    private fun learnCurrentWord() {
        if (!prefs.learn || privateField.value) return
        val w = currentWord()
        if (w.isNotEmpty()) words.learn(w)
    }

    fun refreshSuggestions() {
        // Saran langsung dari cache, lalu disinkronkan dengan editor di latar
        suggestions.value = if (!prefs.suggestions || privateField.value || editor.value != EditorKind.TEXT) emptyList()
        else words.suggest(currentWord())
        scheduleRefresh()
    }

    private fun applySuggestionsAndCaps() {
        suggestions.value = if (!prefs.suggestions || privateField.value || editor.value != EditorKind.TEXT) emptyList()
        else words.suggest(currentWord())
        if (!prefs.autoCap || privateField.value || shift.value == ShiftState.LOCK) return
        shift.value = if (cachedCaps != 0) ShiftState.ONCE else ShiftState.OFF
    }

    private fun autoCapitalize() {
        // Dihitung di latar (lihat refreshTask)
        scheduleRefresh()
    }

    // ------------------------------------------------------------------ ketik suara

    fun toggleVoice() {
        if (listening.value) { stopVoice(); return }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, com.aincrad.launcher.ui.i18n.tr("Izinkan Mikrofon untuk SAO Launcher X di Setelan › Aplikasi"), Toast.LENGTH_LONG).show()
            runCatching {
                startActivity(
                    Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, com.aincrad.launcher.ui.i18n.tr("Pengenalan suara tidak tersedia di HP ini"), Toast.LENGTH_SHORT).show()
            return
        }
        val r = recognizer ?: SpeechRecognizer.createSpeechRecognizer(this).also { recognizer = it }
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { listening.value = true }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() { listening.value = false }
            override fun onError(error: Int) { listening.value = false }
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
            override fun onResults(results: Bundle?) {
                listening.value = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
                val before = cachedBefore.takeLast(1)
                commitRaw((if (before.isNotEmpty() && before != " " && before != "\n") " " else "") + text)
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        runCatching { r.startListening(intent) }
    }

    private fun stopVoice() {
        runCatching { recognizer?.stopListening() }
        listening.value = false
    }
}

enum class EditorKind { TEXT, NUMBER }
enum class ShiftState { OFF, ONCE, LOCK }
