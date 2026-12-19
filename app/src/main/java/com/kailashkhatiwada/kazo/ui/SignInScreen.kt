package com.kailashkhatiwada.kazo.ui

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.kailashkhatiwada.kazo.data.PoTokenManager
import com.kailashkhatiwada.kazo.data.Secrets
import kotlinx.coroutines.launch

/**
 * Optional Google sign-in through a WebView. The resulting cookie is stored
 * ONLY on this phone (private preferences, excluded from backup) and is
 * attached to YouTube requests by Kazo's downloader. It is never committed,
 * logged, or sent anywhere except YouTube/Google.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SignInScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.userAgentString =
                "Mozilla/5.0 (Linux; Android 10; Infinix X657B) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/120.0.6099.230 Mobile Safari/537.36"
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = WebViewClient()
            loadUrl(
                "https://accounts.google.com/ServiceLogin?service=youtube" +
                    "&continue=https://www.youtube.com",
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SectionTitle("Google sign-in (optional)")
        Text(
            "Sign in below, wait until you see YouTube, then tap \"Save sign-in\". " +
                "This helps when YouTube says \"Sign in to confirm you're not a bot\". " +
                "Your password goes only to Google; Kazo saves only the cookie, " +
                "only on this phone.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.padding(horizontal = 16.dp)) {
            Button(onClick = {
                val ok = PoTokenManager.captureCookie(context)
                scope.launch { PoTokenManager.refreshVisitorData(context) }
                if (ok) {
                    vm.showMessage("Signed in ✅ Cookie saved on this phone only.")
                    vm.goBack()
                } else {
                    vm.showMessage(
                        "No sign-in cookie found yet. Finish signing in, " +
                            "wait for YouTube to load, then tap Save again.",
                    )
                }
            }) { Text("Save sign-in") }
            Spacer(Modifier.width(10.dp))
            OutlinedButton(onClick = {
                Secrets.clear(context, Secrets.YOUTUBE_COOKIE)
                CookieManager.getInstance().removeAllCookies(null)
                vm.showMessage("Signed out. Cookie deleted.")
            }) { Text("Sign out") }
        }
        Spacer(Modifier.height(10.dp))
        AndroidView(
            factory = { webView },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }
}
