package com.idlix.tv.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.idlix.tv.R
import com.idlix.tv.data.api.ApiClient
import com.idlix.tv.data.api.IdlixSource
import com.idlix.tv.ui.theme.NetflixBlack
import com.idlix.tv.ui.theme.NetflixDarkCard
import com.idlix.tv.ui.theme.NetflixLightGray
import com.idlix.tv.ui.theme.NetflixRed
import com.idlix.tv.ui.theme.NetflixWhite
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject

private class TurnstileJsBridge(
    private val mainHandler: Handler,
    private val onTokenReceived: (String) -> Unit,
    private val onErrorReceived: (String) -> Unit
) {
    @JavascriptInterface
    fun onToken(token: String?) {
        val value = token?.trim().orEmpty()
        if (value.isNotBlank()) {
            mainHandler.post { onTokenReceived(value) }
        }
    }

    @JavascriptInterface
    fun onError(code: String?) {
        val err = code?.trim().orEmpty().ifBlank { "unknown" }
        mainHandler.post { onErrorReceived(err) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TurnstileVerificationDialog(
    siteKey: String,
    action: String,
    deviceId: String?,
    originUrl: String,
    onToken: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeOrigin = originUrl.ifBlank { IdlixSource.DEFAULT_BASE_URL }
    val safeAction = action.ifBlank { "play" }
    var statusError by remember { mutableStateOf<String?>(null) }

    val turnstileHtml = remember(siteKey, safeAction) {
        val quotedSiteKey = JSONObject.quote(siteKey)
        val quotedAction = JSONObject.quote(safeAction)
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <style>
            html, body {
              margin: 0; padding: 0; background: #16161D;
              display: flex; align-items: center; justify-content: center;
              min-height: 100%; overflow: hidden;
            }
            #turnstile-container { display: flex; align-items: center; justify-content: center; }
          </style>
        </head>
        <body>
          <div id="turnstile-container"></div>
          <script>
            window.onTurnstileReady = function() {
              try {
                if (!window.turnstile) { IdlixTurnstile.onError("turnstile_unavailable"); return; }
                var done = false;
                var deliver = function(t) {
                  if (done || !t) return;
                  done = true;
                  if (window.IdlixTurnstile && typeof window.IdlixTurnstile.onToken === "function")
                    window.IdlixTurnstile.onToken(t);
                };
                window.turnstile.render("#turnstile-container", {
                  sitekey: $quotedSiteKey,
                  action: $quotedAction,
                  theme: "dark",
                  appearance: "always",
                  callback: function(t) { deliver(t); },
                  "error-callback": function(c) {
                    console.log("IDLIX_TURNSTILE_ERROR=" + String(c || "?"));
                    if (window.IdlixTurnstile) IdlixTurnstile.onError(String(c || "?"));
                  },
                  "expired-callback": function() { try { window.turnstile.reset("#turnstile-container"); } catch (e) {} }
                });
              } catch (e) {
                console.error("IDLIX_TURNSTILE_RENDER_ERROR", e);
                if (window.IdlixTurnstile) IdlixTurnstile.onError("render_error");
              }
            };
          </script>
          <script src="https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit&onload=onTurnstileReady" async defer></script>
        </body>
        </html>
        """.trimIndent()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xCC000000))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(16.dp))
                .background(NetflixDarkCard)
                .border(BorderStroke(1.5.dp, NetflixRed.copy(alpha = 0.7f)), RoundedCornerShape(16.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = NetflixRed,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.turnstile_title),
                    color = NetflixWhite,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = stringResource(R.string.turnstile_desc),
                color = NetflixLightGray,
                fontSize = 12.sp
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(NetflixDarkCard),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(AndroidColor.parseColor("#16161D"))
                            runCatching { setLayerType(View.LAYER_TYPE_HARDWARE, null) }

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                loadsImagesAutomatically = true
                                cacheMode = WebSettings.LOAD_DEFAULT
                                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                useWideViewPort = true
                                loadWithOverviewMode = true
                            }

                            val cm = CookieManager.getInstance()
                            cm.setAcceptCookie(true)
                            cm.setAcceptThirdPartyCookies(this, true)

                            safeOrigin.toHttpUrlOrNull()?.let { parsed ->
                                ApiClient.cookieJar.getCookiesForUrl(parsed).forEach { c ->
                                    cm.setCookie(safeOrigin, "${c.name}=${c.value}; Path=${c.path}")
                                }
                            }
                            if (!deviceId.isNullOrBlank()) {
                                cm.setCookie(safeOrigin, "did=$deviceId; Path=/")
                            }
                            cm.flush()

                            val bridge = TurnstileJsBridge(
                                mainHandler = Handler(Looper.getMainLooper()),
                                onTokenReceived = onToken,
                                onErrorReceived = { code ->
                                    statusError = ctx.getString(R.string.turnstile_error_code, code)
                                }
                            )
                            addJavascriptInterface(bridge, "IdlixTurnstile")

                            webViewClient = WebViewClient()
                            webChromeClient = object : WebChromeClient() {
                                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                                    val msg = consoleMessage?.message().orEmpty()
                                    if (msg.contains("IDLIX_")) {
                                        Log.d("TurnstileVerify", "Console: $msg")
                                    }
                                    return super.onConsoleMessage(consoleMessage)
                                }
                            }

                            loadDataWithBaseURL(safeOrigin, turnstileHtml, "text/html", "UTF-8", null)
                            requestFocus()
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (statusError != null) {
                Text(
                    text = statusError!!,
                    color = NetflixRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = onCancel,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NetflixBlack,
                    contentColor = NetflixWhite
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.cancel),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
