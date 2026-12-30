package ai.antigem.ui.voice

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import ai.skydive.agent.service.VoiceOrbState

private class AuraOrbBridge(
    private val onOrbClick: () -> Unit
) {
    @JavascriptInterface
    fun onOrbTapped() {
        onOrbClick()
    }
}

/**
 * Port of Aura-NextGen-2's WebGL 3D particle orb (assets/orb/orb.html + three.min.js).
 * Preserves the exact RGB color cycle, Sphere <-> Triangle morph, drag-to-rotate,
 * soft bottom shadow, and tap trigger while driving state & live RMS from deepx-jarvis.
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun AuraOrbView(
    modifier: Modifier = Modifier,
    orbState: VoiceOrbState = VoiceOrbState.IDLE,
    audioLevel: Float = 0f,
    isPaused: Boolean = false,
    onOrbTapped: () -> Unit = {}
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastSentMode by remember { mutableStateOf("") }
    val latestOnOrbTapped by rememberUpdatedState(onOrbTapped)

    fun resolveMode(state: VoiceOrbState): String = when (state) {
        VoiceOrbState.LISTENING -> "listening"
        VoiceOrbState.THINKING -> "thinking"
        VoiceOrbState.SPEAKING -> "speaking"
        VoiceOrbState.IDLE -> "idle"
    }

    LaunchedEffect(isPaused, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (isPaused) {
            wv.evaluateJavascript("if (window.pauseOrb) window.pauseOrb();", null)
            wv.onPause()
        } else {
            wv.onResume()
            wv.evaluateJavascript("if (window.resumeOrb) window.resumeOrb();", null)
        }
    }

    DisposableEffect(webViewRef) {
        onDispose {
            webViewRef?.evaluateJavascript("if (window.pauseOrb) window.pauseOrb();", null)
            webViewRef?.onPause()
            webViewRef?.destroy()
        }
    }

    LaunchedEffect(orbState, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        val mode = resolveMode(orbState)
        if (mode == lastSentMode) return@LaunchedEffect
        lastSentMode = mode
        wv.evaluateJavascript(
            "if (window.setAuraMode) { window.setAuraMode('$mode'); } else if (window.JarvisOrb && window.JarvisOrb.setState) { window.JarvisOrb.setState('$mode'); }",
            null
        )
    }

    // Stream live RMS amplitude from deepx-jarvis audio engine into orb.html when active
    LaunchedEffect(audioLevel, isPaused, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (isPaused) return@LaunchedEffect
        val clamped = audioLevel.coerceIn(0f, 1f)
        if (clamped > 0.01f) {
            wv.evaluateJavascript(
                "if (window.JarvisOrb && window.JarvisOrb.setExternalAudio) { window.JarvisOrb.setExternalAudio($clamped, $clamped, $clamped); }",
                null
            )
        }
    }

    Box(
        modifier = modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { latestOnOrbTapped() }
        )
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(Color.TRANSPARENT)
                    setLayerType(WebView.LAYER_TYPE_NONE, null)
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    overScrollMode = View.OVER_SCROLL_NEVER
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        allowFileAccess = true
                        allowContentAccess = true
                        @Suppress("DEPRECATION")
                        allowFileAccessFromFileURLs = true
                        @Suppress("DEPRECATION")
                        allowUniversalAccessFromFileURLs = true
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        cacheMode = WebSettings.LOAD_NO_CACHE
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            val mode = resolveMode(orbState)
                            lastSentMode = mode
                            view?.evaluateJavascript(
                                "if (window.setAuraMode) { window.setAuraMode('$mode'); } else if (window.JarvisOrb && window.JarvisOrb.setState) { window.JarvisOrb.setState('$mode'); }",
                                null
                            )
                        }
                    }
                    addJavascriptInterface(
                        AuraOrbBridge { post { latestOnOrbTapped() } },
                        "AndroidBridge"
                    )
                    setOnTouchListener { v, event ->
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                                v.parent?.requestDisallowInterceptTouchEvent(true)
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                                v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                        false
                    }
                    loadUrl("file:///android_asset/orb/orb.html")
                    webViewRef = this
                }
            },
            update = { wv -> webViewRef = wv }
        )
    }
}
