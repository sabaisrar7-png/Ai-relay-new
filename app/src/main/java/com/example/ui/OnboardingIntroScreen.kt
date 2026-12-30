package com.example.ui

import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AccountPreferencesStore
import com.example.data.AiProvider
import com.example.ui.components.BrandLogoBadge
import com.example.ui.components.StudioCard
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldFree
import com.example.ui.theme.HairlineOutline
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.ZincWhite
import com.example.webview.RelayWebViewPool

data class WebViewLoginTarget(
    val title: String,
    val subtitle: String,
    val poolKey: String,
    val url: String
)

@Composable
fun OnboardingIntroScreen(
    webViewPool: RelayWebViewPool,
    openedProviders: Set<String>,
    onMarkOpened: (String) -> Unit,
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    var loginTarget by remember { mutableStateOf<WebViewLoginTarget?>(null) }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            Column(modifier = Modifier.background(ObsidianBg)) {
                HorizontalDivider(thickness = 1.dp, color = HairlineSubtle)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                webViewPool.flushCookies()
                                onComplete()
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("onboarding_skip_button")
                        ) {
                            Text("Skip for now", color = SlateMuted)
                        }

                        Button(
                            onClick = {
                                webViewPool.flushCookies()
                                onComplete()
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("onboarding_start_button")
                        ) {
                            Text(
                                text = "Start Using AI Relay",
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
            ) {
                item {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        BrandLogoBadge(sizeDp = 50)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Connect Your 4 AI Accounts",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = ZincWhite,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Sign in once — your sessions stay strictly on-device in Android CookieManager. You can add more accounts or custom AI links anytime in Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                items(AccountPreferencesStore.INTRO_PROVIDERS, key = { it.name }) { provider ->
                    val isOpened = provider.name in openedProviders
                    val hostHint = when (provider) {
                        AiProvider.CHATGPT -> "chatgpt.com • Persistent in-app tab"
                        AiProvider.CLAUDE -> "claude.ai • Persistent in-app tab"
                        AiProvider.DEEPSEEK -> "chat.deepseek.com • Persistent in-app tab"
                        AiProvider.GEMINI -> "gemini.google.com • Secure Chrome sign-in tab"
                        else -> provider.webUrl.orEmpty()
                    }
                    StudioCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = provider.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ZincWhite
                                    )
                                    if (isOpened) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = EmeraldContainer,
                                            border = BorderStroke(1.dp, EmeraldFree.copy(alpha = 0.35f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = "Opened",
                                                    tint = EmeraldFree,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = "Opened",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EmeraldFree
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = hostHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (provider == AiProvider.GEMINI) {
                                Button(
                                    onClick = {
                                        onMarkOpened(provider.name)
                                        RelayWebViewPool.openGeminiCustomTab(context)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isOpened) CharcoalSurface else CobaltPrimary,
                                        contentColor = ZincWhite
                                    ),
                                    border = if (isOpened) BorderStroke(1.dp, HairlineOutline) else null,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("onboarding_open_${provider.name.lowercase()}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInBrowser,
                                        contentDescription = "Open Gemini sign-in tab",
                                        tint = ZincWhite,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isOpened) "Reopen" else "Sign in")
                                }
                            } else {
                                Button(
                                    onClick = {
                                        val url = provider.webUrl ?: return@Button
                                        onMarkOpened(provider.name)
                                        loginTarget = WebViewLoginTarget(
                                            title = "Sign in to ${provider.displayName}",
                                            subtitle = url.removePrefix("https://"),
                                            poolKey = webViewPool.keyForProvider(provider),
                                            url = url
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isOpened) CharcoalSurface else CobaltPrimary,
                                        contentColor = ZincWhite
                                    ),
                                    border = if (isOpened) BorderStroke(1.dp, HairlineOutline) else null,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("onboarding_sign_in_${provider.name.lowercase()}")
                                ) {
                                    Text(if (isOpened) "Reopen" else "Sign in")
                                }
                            }
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CharcoalSurface,
                        border = BorderStroke(1.dp, HairlineOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = CobaltBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Private & clean by default: no forced account, no User-Agent spoofing, and free OpenRouter agent routers stay OFF until you turn them on in Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                    }
                }
            }
        }
    }

    loginTarget?.let { target ->
        WebViewLoginDialog(
            target = target,
            webViewPool = webViewPool,
            onDismiss = {
                webViewPool.flushCookies()
                loginTarget = null
            }
        )
    }
}

@Composable
fun WebViewLoginDialog(
    target: WebViewLoginTarget,
    webViewPool: RelayWebViewPool,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Column(modifier = Modifier.background(CharcoalSurface)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { webViewPool.goBackByKey(target.poolKey) },
                            modifier = Modifier.testTag("login_dialog_back")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Go back",
                                tint = SlateMuted
                            )
                        }
                        IconButton(
                            onClick = { webViewPool.reloadByKey(target.poolKey) },
                            modifier = Modifier.testTag("login_dialog_reload")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Reload page",
                                tint = SlateMuted
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp)
                        ) {
                            Text(
                                text = target.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ZincWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = target.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("login_dialog_done")
                        ) {
                            Text("Done", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = HairlineSubtle)
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(ObsidianBg)
            ) {
                androidx.compose.runtime.key(target.poolKey) {
                    AndroidView(
                        factory = {
                            webViewPool.getOrCreateByKey(target.poolKey, target.url).apply {
                                (parent as? ViewGroup)?.removeView(this)
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
