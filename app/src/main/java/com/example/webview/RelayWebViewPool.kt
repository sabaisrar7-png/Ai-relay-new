package com.example.webview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import com.example.data.AccountPreferencesStore
import com.example.data.AiProvider

/**
 * Retains persistent on-device WebView instances for non-Gemini external providers
 * (ChatGPT, Claude, DeepSeek, Grok, Qwen).
 *
 * Security invariants:
 * - Zero User-Agent spoofing (never attempts to bypass Google's disallowed_useragent block).
 * - Blocks intent://, market://, tel:, mailto:, and any non-https:// scheme inside WebViews.
 * - Uses Android CookieManager on-device only; never extracts, logs, or proxies session cookies.
 * - Gemini always opens via native Firebase AI Logic or Chrome Custom Tabs.
 */
class RelayWebViewPool(
    private val appContext: Context,
    private val onBlockedExternalLaunch: (String) -> Unit
) {
    private val views = mutableMapOf<String, WebView>()
    private val urls = mutableMapOf<String, String>()

    fun keyForProvider(provider: AiProvider): String = "builtin_${provider.name}"
    fun keyForCustom(tabId: String): String = "custom_$tabId"

    fun getOrCreate(provider: AiProvider): WebView {
        require(provider.supportsWebView) { "Gemini does not use a WebView tab." }
        val targetUrl = requireNotNull(provider.webUrl) { "Provider has no WebView URL." }
        return getOrCreateByKey(keyForProvider(provider), targetUrl)
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateByKey(key: String, initialUrl: String): WebView {
        urls[key] = initialUrl
        return views.getOrPut(key) {
            val webView = WebView(appContext)
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(webView, true)

            webView.setBackgroundColor(Color.parseColor("#09090B"))
            webView.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                @Suppress("DEPRECATION")
                allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                allowUniversalAccessFromFileURLs = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                setSupportMultipleWindows(false)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    safeBrowsingEnabled = true
                }
                // Standard Android WebView User-Agent preserved verbatim (zero spoofing).
            }

            webView.webChromeClient = WebChromeClient()
            webView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return true
                    val scheme = uri.scheme?.lowercase().orEmpty()
                    if (scheme != "https") {
                        onBlockedExternalLaunch("Blocked $scheme:// app launch to keep navigation inside AI Relay.")
                        return true
                    }
                    if (!AccountPreferencesStore.isSafeExternalHttpsUrl(uri)) {
                        onBlockedExternalLaunch("Blocked local or credentialed URL inside AI Relay.")
                        return true
                    }
                    return false
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    CookieManager.getInstance().flush()
                }
            }

            val parsed = runCatching { Uri.parse(initialUrl) }.getOrNull()
            if (AccountPreferencesStore.isSafeExternalHttpsUrl(parsed)) {
                webView.loadUrl(initialUrl)
            } else {
                onBlockedExternalLaunch("Blocked unsafe or non-HTTPS AI tab URL.")
            }
            webView
        }
    }

    fun flushCookies() {
        CookieManager.getInstance().flush()
    }

    fun clearAllSessions(onCleared: () -> Unit = {}) {
        WebStorage.getInstance().deleteAllData()
        views.values.forEach { webView ->
            webView.clearCache(true)
            webView.clearHistory()
            webView.clearFormData()
        }
        CookieManager.getInstance().removeAllCookies {
            CookieManager.getInstance().flush()
            views.forEach { (key, webView) ->
                val targetUrl = urls[key] ?: return@forEach
                val parsed = runCatching { Uri.parse(targetUrl) }.getOrNull()
                if (AccountPreferencesStore.isSafeExternalHttpsUrl(parsed)) {
                    webView.loadUrl(targetUrl)
                }
            }
            onCleared()
        }
    }

    fun reload(provider: AiProvider) {
        reloadByKey(keyForProvider(provider))
    }

    fun reloadByKey(key: String) {
        views[key]?.reload()
    }

    fun canGoBack(provider: AiProvider): Boolean = canGoBackByKey(keyForProvider(provider))

    fun canGoBackByKey(key: String): Boolean = views[key]?.canGoBack() == true

    fun goBack(provider: AiProvider) {
        goBackByKey(keyForProvider(provider))
    }

    fun goBackByKey(key: String) {
        views[key]?.goBack()
    }

    fun removeAndDestroy(key: String) {
        flushCookies()
        views.remove(key)?.destroy()
        urls.remove(key)
    }

    fun destroyAll() {
        flushCookies()
        views.values.forEach { it.destroy() }
        views.clear()
        urls.clear()
    }

    companion object {
        fun openGeminiCustomTab(context: Context) {
            val url = AiProvider.GEMINI.webUrl ?: return
            val uri = Uri.parse(url)
            val colorScheme = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(Color.parseColor("#09090B"))
                .setNavigationBarColor(Color.parseColor("#09090B"))
                .build()
            val customTabsIntent = CustomTabsIntent.Builder()
                .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
                .setDefaultColorSchemeParams(colorScheme)
                .setShowTitle(true)
                .build()
            runCatching {
                customTabsIntent.launchUrl(context, uri)
            }.onFailure {
                val browserIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri).apply {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { context.startActivity(browserIntent) }
            }
        }
    }
}
