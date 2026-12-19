package com.kailashkhatiwada.kazo.data

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * PO-token / visitor-data handling.
 *
 * Honest status (verified against NewPipe Extractor v0.27.1 sources):
 * `YoutubeStreamExtractor.setPoTokenProvider()` is currently a documented
 * NO-OP in the extractor — it never calls the provider, because the
 * extractor does not yet use a client that supports PO tokens (SABR).
 * Kazo still:
 *   1. registers a PoTokenProvider (see ExtractorRepo) so a future
 *      extractor version that enables it will use Kazo's token with no
 *      further changes;
 *   2. captures the visitorData + sign-in cookie from a real YouTube
 *      WebView session (below), which are the inputs BotGuard token
 *      minting needs;
 *   3. surfaces the real "Sign in to confirm you're not a bot" error and
 *      offers SoundCloud as a working fallback source.
 * Full BotGuard minting (running Google's attestation JS challenge in a
 * hidden WebView, as NewPipe does) is the remaining step once the
 * extractor actually consumes tokens; minting tokens nobody reads would
 * only add fragility today.
 */
object PoTokenManager {

    /** Read the YouTube cookie from the WebView cookie jar and store it
     *  on-device only. Returns true if a sign-in cookie was found. */
    fun captureCookie(context: Context): Boolean {
        val cookie = CookieManager.getInstance()
            .getCookie("https://www.youtube.com") ?: return false
        val looksSignedIn = cookie.contains("SAPISID") ||
            cookie.contains("LOGIN_INFO") || cookie.contains("__Secure-3PSID")
        if (cookie.isNotBlank()) {
            Secrets.put(context, Secrets.YOUTUBE_COOKIE, cookie)
        }
        return looksSignedIn
    }

    /** Load YouTube in a hidden WebView and extract visitorData from the
     *  page config (ytcfg), storing it on-device for future PO-token use. */
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun refreshVisitorData(context: Context): String? =
        withContext(Dispatchers.Main) {
            withTimeoutOrNull(20_000) {
                suspendCancellableCoroutine { cont ->
                    val webView = WebView(context.applicationContext)
                    webView.settings.javaScriptEnabled = true
                    webView.settings.domStorageEnabled = true
                    webView.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            val js = """
                                (function() {
                                  try {
                                    if (window.ytcfg && window.ytcfg.get) {
                                      return window.ytcfg.get('VISITOR_DATA') || '';
                                    }
                                  } catch (e) {}
                                  return '';
                                })()
                            """.trimIndent()
                            view?.evaluateJavascript(js) { result ->
                                val visitor = result?.trim('"')?.takeIf {
                                    it.isNotBlank() && it != "null"
                                }
                                if (visitor != null) {
                                    Secrets.put(context, Secrets.VISITOR_DATA, visitor)
                                }
                                captureCookie(context)
                                runCatching { webView.destroy() }
                                if (cont.isActive) cont.resume(visitor)
                            }
                        }
                    }
                    cont.invokeOnCancellation { runCatching { webView.destroy() } }
                    webView.loadUrl("https://www.youtube.com")
                }
            }
        }
}
