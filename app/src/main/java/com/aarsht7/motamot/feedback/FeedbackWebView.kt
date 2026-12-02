package com.aarsht7.motamot.feedback

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.http.SslError
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.result.contract.ActivityResultContracts
import com.aarsht7.motamot.R

internal enum class FeedbackLoadState { LOADING, READY, FAILED, RENDERER_GONE }

/** One public form, no native JavaScript bridge or access to local app files. */
@SuppressLint("SetJavaScriptEnabled", "ViewConstructor")
internal class FeedbackWebView(
    context: Context,
    private val formUri: Uri,
    private val onState: (FeedbackLoadState) -> Unit,
    private val openExternal: (Uri) -> Unit,
    private val chooseFiles: (Intent) -> Boolean,
    private val onPickerUnavailable: () -> Unit,
) : WebView(context) {
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var multipleFiles = false
    private var failed = false
    private var disposed = false

    init {
        setBackgroundColor(context.getColor(R.color.mot_dark_background))
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
        }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                // CAPTCHA and other form resources may use their own frames.
                if (!request.isForMainFrame) return false
                return when (feedbackNavigation(request.url, request.hasGesture())) {
                    FeedbackNavigation.FORM -> false
                    FeedbackNavigation.BROWSER -> { openExternal(request.url); true }
                    FeedbackNavigation.BLOCK -> true
                }
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (!disposed && !failed) onState(FeedbackLoadState.READY)
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) fail()
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                if (request.isForMainFrame && response.statusCode >= 400) fail()
            }

            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                handler.cancel()
                fail()
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                failed = true
                if (!disposed) onState(FeedbackLoadState.RENDERER_GONE)
                return true // Retry creates a new WebView, including after a renderer exit.
            }
        }
        webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
                cancelFileSelection()
                fileCallback = callback
                multipleFiles = params.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                val launched = runCatching { chooseFiles(params.createIntent()) }.getOrDefault(false)
                if (!launched) {
                    cancelFileSelection()
                    onPickerUnavailable()
                }
                return true
            }
        }
    }

    fun start() {
        failed = false
        onState(FeedbackLoadState.LOADING)
        loadUrl(formUri.toString())
    }

    private fun fail() {
        if (!disposed) {
            failed = true
            onState(FeedbackLoadState.FAILED)
        }
    }

    fun finishFileSelection(resultCode: Int, data: Intent?) {
        val callback = fileCallback ?: return
        fileCallback = null
        // createIntent uses Android's standard content picker result contract.
        val selected = ActivityResultContracts.GetMultipleContents().parseResult(resultCode, data)
            .filter { it.scheme == "content" && !it.authority.isNullOrBlank() }
            .distinct().let { if (multipleFiles) it else it.take(1) }
        callback.onReceiveValue(selected.takeIf { it.isNotEmpty() }?.toTypedArray())
    }

    private fun cancelFileSelection() {
        val callback = fileCallback
        fileCallback = null
        callback?.onReceiveValue(null)
    }

    fun release() {
        if (disposed) return
        disposed = true
        cancelFileSelection()
        stopLoading()
        webChromeClient = null
        webViewClient = WebViewClient()
        destroy()
    }
}
