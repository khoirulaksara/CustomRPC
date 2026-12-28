package com.example.customrpc.ui.screens

import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Brush
import com.example.customrpc.ui.theme.DiscordDarkBackground
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.edit
import androidx.core.net.toUri
import com.example.customrpc.R
import com.example.customrpc.RpcValidation
import com.example.customrpc.ui.theme.DiscordDarkBorder
import com.example.customrpc.ui.theme.DiscordDarkPrimary
import com.example.customrpc.ui.theme.DiscordDarkSecondary
import com.example.customrpc.ui.theme.DiscordDarkSurface
import com.example.customrpc.ui.theme.DiscordDarkText
import com.example.customrpc.ui.theme.DiscordDarkTextMuted

@Composable
fun LoginScreen(sharedPref: SharedPreferences, onLoginSuccess: () -> Unit) {
    var token by remember { mutableStateOf(sharedPref.getString("token", "").orEmpty()) }
    var isTokenVisible by remember { mutableStateOf(false) }
    var showWebLogin by remember { mutableStateOf(false) }
    var showTokenGuide by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to DiscordDarkPrimary.copy(alpha = 0.18f),
                        0.36f to DiscordDarkBackground,
                        1.0f to DiscordDarkBackground
                    )
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = DiscordDarkPrimary.copy(alpha = 0.18f),
            shape = RoundedCornerShape(999.dp)
        ) {
            Text(
                text = stringResource(R.string.step_indicator, 1),
                color = DiscordDarkPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Image(
            painter = painterResource(id = R.drawable.ic_app_logo_new),
            contentDescription = stringResource(R.string.cd_app_logo),
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(20.dp))
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.title_login),
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = DiscordDarkText
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.desc_login_intro),
            color = DiscordDarkTextMuted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = DiscordDarkSurface),
            border = BorderStroke(1.dp, DiscordDarkBorder),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedButton(
                    onClick = { showWebLogin = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, DiscordDarkPrimary.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = stringResource(R.string.btn_login_discord),
                        color = DiscordDarkText,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = DiscordDarkBorder)
                    Text(
                        text = stringResource(R.string.label_or_paste_manual),
                        fontSize = 12.sp,
                        color = DiscordDarkTextMuted
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = DiscordDarkBorder)
                }

                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text(stringResource(R.string.hint_token)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    visualTransformation = if (isTokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { isTokenVisible = !isTokenVisible }) {
                            Text(
                                text = stringResource(if (isTokenVisible) R.string.cd_hide_token else R.string.cd_show_token),
                                color = DiscordDarkTextMuted,
                                fontSize = 12.sp
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DiscordDarkPrimary,
                        unfocusedBorderColor = DiscordDarkBorder
                    )
                )

                Button(
                    onClick = {
                        if (token.isNotBlank()) {
                            sharedPref.edit { putString("token", token.trim()) }
                            onLoginSuccess()
                        } else {
                            Toast.makeText(context, context.getString(R.string.msg_enter_token), Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = token.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DiscordDarkPrimary)
                ) {
                    Text(stringResource(R.string.btn_login), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        TextButton(onClick = { showTokenGuide = true }) {
            Text(stringResource(R.string.btn_token_guide), color = DiscordDarkTextMuted)
        }
    }

    if (showTokenGuide) {
        AlertDialog(
            onDismissRequest = { showTokenGuide = false },
            title = { Text(stringResource(R.string.dialog_guide_title), color = Color.White) },
            text = { Text(stringResource(R.string.dialog_guide_msg), color = Color.White) },
            containerColor = DiscordDarkSecondary,
            confirmButton = {
                TextButton(
                    onClick = {
                        showTokenGuide = false
                        context.startActivity(Intent(Intent.ACTION_VIEW, "https://discord.com/login".toUri()))
                    }
                ) {
                    Text(stringResource(R.string.btn_open_login), color = DiscordDarkPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTokenGuide = false }) {
                    Text(stringResource(R.string.btn_close), color = Color.Gray)
                }
            }
        )
    }

    if (showWebLogin) {
        Dialog(
            onDismissRequest = { showWebLogin = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.setSupportMultipleWindows(false)
                        settings.allowFileAccess = true
                        settings.allowContentAccess = true

                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, true)

                        settings.userAgentString =
                            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

                        val tokenExtractorScript = """
                            (function() {
                                function isLoggedInPage() {
                                    var p = window.location.pathname || "";
                                    return p.indexOf('/channels') === 0 || p.indexOf('/app') === 0;
                                }

                                function tryExtract() {
                                    if (!isLoggedInPage()) return false;
                                    try {
                                        var t = window.localStorage.getItem('token') || window.localStorage.getItem('__AUTH_TOKEN__') || window.localStorage.token;
                                        if (t) {
                                            var clean = t.replace(/"/g, '').trim();
                                            if (clean.length > 40) {
                                                Android.onTokenReceived(clean, "LocalStorage");
                                                return true;
                                            }
                                        }
                                        try {
                                            if (window.webpackChunkdiscord_app) {
                                                window.webpackChunkdiscord_app.push([
                                                    ['__sniff__'],
                                                    {},
                                                    e => {
                                                        for (const c in e.c) {
                                                            const m = e.c[c].exports;
                                                            if (m && m.default && m.default.getToken !== undefined) {
                                                                const tok = m.default.getToken();
                                                                if (tok && tok.length > 40) {
                                                                    Android.onTokenReceived(tok, "Webpack");
                                                                }
                                                            }
                                                        }
                                                    }
                                                ]);
                                            }
                                        } catch (e) {}
                                    } catch (e) {}
                                    return false;
                                }

                                if (!window.xhrHooked) {
                                    window.xhrHooked = true;
                                    var originalOpen = XMLHttpRequest.prototype.open;
                                    XMLHttpRequest.prototype.open = function() {
                                        this.addEventListener('load', tryExtract);
                                        return originalOpen.apply(this, arguments);
                                    };

                                    var originalSetHeader = XMLHttpRequest.prototype.setRequestHeader;
                                    XMLHttpRequest.prototype.setRequestHeader = function(key, value) {
                                        if (isLoggedInPage() && key && key.toLowerCase() === 'authorization' && value.length > 40) {
                                            Android.onTokenReceived(value, "XHR");
                                        }
                                        originalSetHeader.apply(this, arguments);
                                    };
                                }

                                if (!window.fetchHooked) {
                                    window.fetchHooked = true;
                                    var originalFetch = window.fetch;
                                    window.fetch = function(input, init) {
                                        if (isLoggedInPage() && init && init.headers) {
                                            var auth = "";
                                            if (init.headers instanceof Headers) {
                                                auth = init.headers.get('Authorization') || init.headers.get('authorization');
                                            } else {
                                                auth = init.headers['Authorization'] || init.headers['authorization'];
                                            }
                                            if (auth && auth.length > 40) {
                                                Android.onTokenReceived(auth, "Fetch");
                                            }
                                        }
                                        return originalFetch.apply(this, arguments).then(function(res) {
                                            tryExtract();
                                            return res;
                                        });
                                    };
                                }

                                if (!window.snifferActive) {
                                    window.snifferActive = true;
                                    setInterval(tryExtract, 1500);
                                }
                                tryExtract();
                            })();
                        """.trimIndent()

                        addJavascriptInterface(object {
                            @JavascriptInterface
                            fun onTokenReceived(extToken: String, source: String = "Unknown") {
                                val raw = extToken.replace("\"", "").trim()
                                if (!RpcValidation.isPlausibleDiscordToken(raw)) return

                                Handler(Looper.getMainLooper()).post {
                                    if (showWebLogin) {
                                        Log.d("DiscordLogin", "Token captured via $source")
                                        token = raw
                                        showWebLogin = false
                                        Toast.makeText(
                                            ctx,
                                            ctx.getString(R.string.msg_token_saved),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        }, "Android")

                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(msg: ConsoleMessage?): Boolean = true
                        }

                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                view?.evaluateJavascript(tokenExtractorScript, null)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                view?.evaluateJavascript(tokenExtractorScript, null)
                                Handler(Looper.getMainLooper()).postDelayed({
                                    view?.evaluateJavascript(tokenExtractorScript, null)
                                }, 2000L)
                            }
                        }

                        loadUrl("https://discord.com/login")
                    }
                },
                onRelease = { webView ->
                    webView.stopLoading()
                    webView.loadUrl("about:blank")
                    webView.clearHistory()
                    webView.destroy()
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
