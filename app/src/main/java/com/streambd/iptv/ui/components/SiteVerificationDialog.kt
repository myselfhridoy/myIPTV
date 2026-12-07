package com.streambd.iptv.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.streambd.iptv.utils.DebugPlaybackTrace as Trace
import com.streambd.iptv.utils.WebAdPolicy
import com.streambd.iptv.utils.WebOrigin
import com.streambd.iptv.utils.WebVerificationTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A normal user-facing WebView: no injected JavaScript, no automatic challenge
 * clicks, and no claim that a cookie or onPageFinished means verification passed.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SiteVerificationDialog(
    target: WebVerificationTarget,
    onCancel: () -> Unit,
    onRetry: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var webView by remember(target) { mutableStateOf<WebView?>(null) }
    var currentHost by remember(target) { mutableStateOf(WebOrigin.from(target.url)?.host.orEmpty()) }
    var loadIssue by remember(target) { mutableStateOf<String?>(null) }
    var finishing by remember(target) { mutableStateOf(false) }
    val traceId = remember(target) { Trace.newVerificationId() }

    DisposableEffect(target) {
        Trace.emit(Trace.Event.VERIFY_OPEN, traceId)
        onDispose {
            Trace.emit(Trace.Event.VERIFY_DISPOSE, traceId, a = if (webView != null) 1 else 0)
            webView?.let { view ->
                try { view.stopLoading() } catch (_: Exception) { }
                try { (view.parent as? ViewGroup)?.removeView(view) } catch (_: Exception) { }
                try {
                    view.destroy()
                    Trace.emit(Trace.Event.VERIFY_DESTROY_RETURNED, traceId)
                } catch (_: Exception) {
                    Trace.emit(Trace.Event.VERIFY_DESTROY_FAILED, traceId)
                }
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (!finishing) {
                Trace.emit(Trace.Event.VERIFY_DISMISS, traceId)
                onCancel()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.97f).fillMaxHeight(0.94f),
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.large
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Text("Verify site", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Complete any verification on $currentHost, then choose Retry. " +
                        "On TV, use the remote or a USB mouse if needed.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
                loadIssue?.let { issue ->
                    Text(issue, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                AndroidView(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    factory = { context ->
                        val container = FrameLayout(context)
                        try {
                            val view = WebView(context)
                            webView = view
                            CookieManager.getInstance().setAcceptCookie(true)
                            // Per-WebView policy: widgets embedded by the site
                            // may need third-party cookies; no global export.
                            CookieManager.getInstance().setAcceptThirdPartyCookies(view, true)
                            val requestedPageHost = WebOrigin.from(target.url)?.host
                            view.settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                allowFileAccess = false
                                allowContentAccess = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                javaScriptCanOpenWindowsAutomatically = false
                                // Default WebChromeClient declines new windows;
                                // false can load target=_blank in this same view.
                                setSupportMultipleWindows(true)
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                target.userAgent?.let { userAgentString = it }
                            }
                            view.isFocusable = true
                            view.isFocusableInTouchMode = true
                            view.webChromeClient = WebChromeClient()
                            view.webViewClient = object : WebViewClient() {
                                override fun onPageStarted(v: WebView?, url: String?, favicon: Bitmap?) {
                                    super.onPageStarted(v, url, favicon)
                                    Trace.emit(Trace.Event.VERIFY_PAGE_STARTED, traceId)
                                    url?.let { WebOrigin.from(it)?.host }?.let { currentHost = it }
                                    loadIssue = null
                                }

                                override fun onPageFinished(v: WebView?, url: String?) {
                                    super.onPageFinished(v, url)
                                    Trace.emit(Trace.Event.VERIFY_PAGE_FINISHED, traceId)
                                }

                                override fun shouldOverrideUrlLoading(v: WebView?, request: WebResourceRequest?): Boolean {
                                    if (request == null) return true
                                    val uri = request.url
                                    if (WebAdPolicy.shouldBlock(uri, requestedPageHost)) return true
                                    val scheme = uri.scheme?.lowercase().orEmpty()
                                    if ((scheme == "http" || scheme == "https") &&
                                        WebOrigin.from(uri.toString()) != null
                                    ) return false
                                    val about = uri.toString().lowercase()
                                    return about != "about:blank" && about != "about:srcdoc"
                                }

                                override fun shouldInterceptRequest(
                                    v: WebView?, request: WebResourceRequest?
                                ): WebResourceResponse? {
                                    if (request != null && WebAdPolicy.shouldBlock(request.url, requestedPageHost)) {
                                        return WebAdPolicy.blockedResponse()
                                    }
                                    return super.shouldInterceptRequest(v, request)
                                }

                                override fun onReceivedSslError(
                                    v: WebView?,
                                    handler: android.webkit.SslErrorHandler?,
                                    error: android.net.http.SslError?
                                ) {
                                    Trace.emit(Trace.Event.VERIFY_SSL_ERROR, traceId, a = error?.primaryError ?: -1)
                                    handler?.cancel()
                                    loadIssue = "Secure connection failed. Verification was stopped."
                                }

                                override fun onReceivedError(
                                    v: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        Trace.emit(Trace.Event.VERIFY_MAIN_LOAD_ERROR, traceId, a = error?.errorCode ?: 0)
                                        loadIssue = "The site could not be loaded. Check your connection and WebView."
                                    }
                                }
                            }
                            container.addView(
                                view,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                            view.loadUrl(target.url, target.pageHeaders)
                            view.post { view.requestFocus(View.FOCUS_DOWN) }
                        } catch (_: Exception) {
                            loadIssue = "Android System WebView could not be opened on this device."
                            container.addView(TextView(context).apply { text = "WebView unavailable" })
                        }
                        container
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = {
                        Trace.emit(Trace.Event.VERIFY_CANCEL, traceId)
                        onCancel()
                    }, enabled = !finishing) { Text("Cancel") }
                    TextButton(onClick = { webView?.requestFocus(View.FOCUS_DOWN) }, enabled = !finishing && webView != null) {
                        Text("Focus page")
                    }
                    Button(
                        enabled = !finishing && webView != null,
                        onClick = {
                            Trace.emit(Trace.Event.VERIFY_RETRY, traceId)
                            finishing = true
                            scope.launch {
                                try {
                                    // Persistence is best-effort, not proof of clearance.
                                    withContext(Dispatchers.IO) { CookieManager.getInstance().flush() }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) { }
                                onRetry()
                            }
                        }
                    ) { Text(if (finishing) "Please wait…" else "Retry") }
                }
            }
        }
    }
}
