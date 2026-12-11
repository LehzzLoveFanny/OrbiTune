package app.orbitune.ui.screens.auth

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.orbitune.core.YouTubeClientManager
import app.orbitune.data.prefs.OrbiTunePreferences
import app.orbitune.i18n.LocalAppStrings
import app.orbitune.ui.components.OrbiTuneLogoLoader
import app.orbitune.ui.theme.LocalOrbiTuneColors
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeLoginScreen(
    ytManager: YouTubeClientManager,
    prefs: OrbiTunePreferences,
    onLoginSuccess: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = LocalOrbiTuneColors.current
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var pageProgress by remember { mutableIntStateOf(0) }
    var isVerifying by remember { mutableStateOf(false) }
    var statusError by remember { mutableStateOf<String?>(null) }
    var detectedCookie by remember { mutableStateOf<String?>(null) }

    BackHandler(onBack = onCancel)

    fun verifyAndSaveCookie(cookie: String) {
        if (isVerifying) return
        isVerifying = true
        statusError = null
        scope.launch {
            ytManager.fetchAccountInfo(cookie)
                .onSuccess { info ->
                    prefs.saveYouTubeAccount(
                        cookie = cookie,
                        name = info?.name?.ifBlank { null } ?: s.ytAccountDefaultName,
                        email = info?.email?.ifBlank { null } ?: s.ytAccountSyncActive,
                        avatarUrl = info?.thumbnails?.lastOrNull()?.url,
                    )
                    isVerifying = false
                    onLoginSuccess()
                }
                .onFailure {
                    prefs.saveYouTubeAccount(
                        cookie = cookie,
                        name = s.ytAccountDefaultName,
                        email = s.ytAccountCookieConnected,
                        avatarUrl = null,
                    )
                    isVerifying = false
                    onLoginSuccess()
                }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("yt_login_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = s.back,
                        tint = colors.textPrimary,
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = s.ytLoginTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = s.ytLoginSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }

            if (detectedCookie != null) {
                Button(
                    onClick = { detectedCookie?.let(::verifyAndSaveCookie) },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    modifier = Modifier.testTag("yt_login_confirm_cookie"),
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(s.ytLoginUseCookie)
                }
            }
        }

        if (pageProgress in 1..99) {
            LinearProgressIndicator(
                progress = { pageProgress / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = colors.accent,
            )
        }

        if (statusError != null) {
            Text(
                text = statusError.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val cookieManager = CookieManager.getInstance()
                    cookieManager.setAcceptCookie(true)
                    WebView(ctx).apply {
                        cookieManager.setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                pageProgress = newProgress
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean = false

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                val rawCookie = cookieManager.getCookie("https://music.youtube.com")
                                    ?: cookieManager.getCookie(url)
                                if (!rawCookie.isNullOrBlank() &&
                                    (rawCookie.contains("SAPISID=") || rawCookie.contains("__Secure-3PAPISID="))
                                ) {
                                    detectedCookie = rawCookie
                                    if (url?.contains("music.youtube.com") == true) {
                                        verifyAndSaveCookie(rawCookie)
                                    }
                                }
                            }
                        }
                        loadUrl("https://accounts.google.com/ServiceLogin?continue=https://music.youtube.com")
                    }
                },
            )

            if (isVerifying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center,
                ) {
                    OrbiTuneLogoLoader(label = s.ytLoginConnecting)
                }
            }
        }
    }
}
