package com.routerguard.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.routerguard.network.NetworkGatewayDetector
import com.routerguard.ui.UiStrings

/**
 * Fallback Web Mode: opens the local router admin page inside an in-app WebView
 * strictly confined to private RFC 1918 local network addresses.
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebModeScreen(
    url: String,
    strings: UiStrings,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    val content: @Composable (Modifier) -> Unit = { m ->
        AndroidView(
            modifier = m.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val host = request?.url?.host ?: return true
                            // Block navigation outside private local network
                            return !NetworkGatewayDetector.isPrivateIpv4(host)
                        }
                    }
                    loadUrl(url)
                }
            },
        )
    }

    if (onBack != null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("${strings.tabWeb} · $url") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        }
                    },
                )
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding)) {
                content(Modifier)
            }
        }
    } else {
        content(modifier)
    }
}
