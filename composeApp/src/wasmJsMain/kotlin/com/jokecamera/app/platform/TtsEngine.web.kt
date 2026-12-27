package com.jokecamera.app.platform

// Kotlin/Wasm has no `dynamic` type: JavaScript is reached through top-level
// functions whose whole body is one js(...) call, taking and returning only
// primitives, strings and function types.

private fun hasSpeechSynthesis(): Boolean =
    js("typeof window !== 'undefined' && 'speechSynthesis' in window && window.speechSynthesis != null")

private fun cancelSpeech(): Unit =
    js("{ if (window.speechSynthesis) { window.speechSynthesis.cancel(); } }")

private fun speakUtterance(text: String, onEnd: () -> Unit): Unit =
    js(
        """{
            const utterance = new SpeechSynthesisUtterance(text);
            utterance.lang = 'en-US';
            utterance.rate = 1.0;
            utterance.onend = () => onEnd();
            window.speechSynthesis.speak(utterance);
        }"""
    )

private fun runAfter(delayMs: Int, action: () -> Unit): Unit =
    js("{ setTimeout(() => action(), delayMs); }")

/**
 * Web TTS engine using the Web Speech API (SpeechSynthesis).
 */
class WebTtsEngine : TtsEngine {
    private var _isReady = false
    private var utteranceCallback: ((String) -> Unit)? = null

    override val isReady: Boolean get() = _isReady

    override fun initialize(onReady: () -> Unit, onError: (String) -> Unit) {
        _isReady = true
        onReady()
    }

    override fun speak(text: String, queueMode: QueueMode, utteranceId: String) {
        if (!hasSpeechSynthesis()) {
            utteranceCallback?.invoke(utteranceId)
            return
        }

        if (queueMode == QueueMode.FLUSH) {
            cancelSpeech()
        }

        speakUtterance(text) {
            utteranceCallback?.invoke(utteranceId)
        }
    }

    override fun speakSilence(durationMs: Long, queueMode: QueueMode, utteranceId: String) {
        runAfter(durationMs.toInt()) {
            utteranceCallback?.invoke(utteranceId)
        }
    }

    override fun stop() {
        cancelSpeech()
    }

    override fun shutdown() {
        stop()
        _isReady = false
    }

    override fun setOnUtteranceCompleted(callback: (String) -> Unit) {
        utteranceCallback = callback
    }
}

actual fun createTtsEngine(): TtsEngine = WebTtsEngine()
