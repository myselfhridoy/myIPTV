package com.streambd.iptv.ui.screens.stream

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.streambd.iptv.data.models.StreamSource
import com.streambd.iptv.ui.components.AppIconButton
import com.streambd.iptv.ui.components.AppTextField
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.PremiumButton
import com.streambd.iptv.ui.components.PremiumDialogScaffold
import com.streambd.iptv.ui.components.PremiumOptionRow
import com.streambd.iptv.ui.components.SelectField
import com.streambd.iptv.ui.components.TvFocusableItem
import com.streambd.iptv.ui.components.initialFocus
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzLiveRed
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.theme.PlayzToolbar
import com.streambd.iptv.ui.viewmodels.MainViewModel
import com.streambd.iptv.ui.viewmodels.TmdbViewModel
import com.streambd.iptv.utils.M3UParser
import org.json.JSONArray

private fun hostLabelOf(url: String): String =
    runCatching { Uri.parse(url).host?.removePrefix("www.") }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: url.take(28)

/**
 * Exact PlayZ TV Network Stream Screen (Screenshot 20 — `fragment_ns.xml`):
 *  • Flat `#1E2638` top toolbar (`Network Stream` + History icon)
 *  • 5 direct outlined inputs with trailing Paste icons (`Stream Url`, `Cookie`, `Referer`, `Origin`, `Drm License`)
 *  • Side-by-side 2 equal `#3A5BFE`-bordered dropdown cards (`Default ▾` & `ClearKey ▾`)
 *  • Bottom-right circular Play FAB (`#283246` dark circle + `1.5dp` `#3A5BFE` Royal Blue ring + white `▶`)
 */
@Composable
fun StreamScreen(
    mainViewModel: MainViewModel,
    tmdbViewModel: TmdbViewModel,
    navController: NavController,
    @Suppress("UNUSED_PARAMETER") onMenuClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val sharedPreferences = context.getSharedPreferences(
        "stream_history_prefs",
        android.content.Context.MODE_PRIVATE
    )

    var mediaStreamUrl by remember { mutableStateOf(sharedPreferences.getString("draft_url", "") ?: "") }
    var cookieValue by remember { mutableStateOf(sharedPreferences.getString("draft_cookie", "") ?: "") }
    var refererValue by remember { mutableStateOf(sharedPreferences.getString("draft_referer", "") ?: "") }
    var originValue by remember { mutableStateOf(sharedPreferences.getString("draft_origin", "") ?: "") }
    var drmLicenseUrl by remember { mutableStateOf(sharedPreferences.getString("draft_drmLicense", "") ?: "") }

    var userAgent by remember { mutableStateOf(sharedPreferences.getString("draft_userAgent", "Default") ?: "Default") }
    var customUserAgent by remember { mutableStateOf(sharedPreferences.getString("draft_customUa", "") ?: "") }
    var showCustomUaDialog by remember { mutableStateOf(false) }

    var drmScheme by remember { mutableStateOf(sharedPreferences.getString("draft_drmScheme", "clearkey") ?: "clearkey") }
    var pipeExtras by remember {
        mutableStateOf(PipeExtras.fromJsonString(sharedPreferences.getString("draft_extras", null)))
    }

    LaunchedEffect(
        mediaStreamUrl, cookieValue, refererValue, originValue, drmLicenseUrl,
        userAgent, customUserAgent, drmScheme, pipeExtras
    ) {
        sharedPreferences.edit().apply {
            putString("draft_url", mediaStreamUrl)
            putString("draft_cookie", cookieValue)
            putString("draft_referer", refererValue)
            putString("draft_origin", originValue)
            putString("draft_drmLicense", drmLicenseUrl)
            putString("draft_userAgent", userAgent)
            putString("draft_customUa", customUserAgent)
            putString("draft_drmScheme", drmScheme)
            putString("draft_extras", pipeExtras.toJson().toString())
            apply()
        }
    }

    var showUserAgentDropdown by remember { mutableStateOf(false) }
    var showDrmSchemeDropdown by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showEmptyUrlErrorDialog by remember { mutableStateOf(false) }

    val historyUrls = remember {
        mutableStateListOf<StreamHistoryItem>().apply {
            val savedHistoryStr = sharedPreferences.getString("history_items_array", "[]") ?: "[]"
            try {
                val array = JSONArray(savedHistoryStr)
                for (i in 0 until array.length()) {
                    StreamHistoryItem.fromJson(array.getString(i))?.let { add(it) }
                }
            } catch (_: Exception) {
            }
        }
    }

    val lastNavAt = remember { LongArray(1) }

    fun persistHistory() {
        val array = JSONArray()
        historyUrls.forEach { array.put(it.toJson().toString()) }
        sharedPreferences.edit().putString("history_items_array", array.toString()).apply()
    }

    fun startPlayback(item: StreamHistoryItem) {
        val now = System.currentTimeMillis()
        if (now - lastNavAt[0] < 1000L) return
        lastNavAt[0] = now

        val headers = mutableMapOf<String, String>()
        resolveUserAgent(item.userAgent, item.customUa)?.let { headers["User-Agent"] = it }
        if (item.cookie.isNotBlank()) headers["Cookie"] = item.cookie
        if (item.referer.isNotBlank()) headers["Referer"] = item.referer
        if (item.origin.isNotBlank()) headers["Origin"] = item.origin
        headers.putAll(item.extraHeaders)

        val streamSource = StreamSource(
            url = item.url,
            provider = "Stream",
            headers = headers,
            drm = buildDrmConfig(item.drmScheme, item.drmLicense),
            tokenUrl = item.tokenUrl,
            tokenMatch = item.tokenMatch,
            tokenReplace = item.tokenReplace,
            tokenId = item.tokenId
        )

        mainViewModel.selectStream(streamSource)
        tmdbViewModel.clearSelectedMedia()
        navController.navigate(Routes.VOD_PLAYER) {
            launchSingleTop = true
        }
    }

    fun playFromHistory(item: StreamHistoryItem) {
        mediaStreamUrl = item.url
        cookieValue = item.cookie
        refererValue = item.referer
        originValue = item.origin
        drmLicenseUrl = item.drmLicense
        userAgent = item.userAgent
        if (item.customUa.isNotBlank()) customUserAgent = item.customUa
        drmScheme = item.drmScheme
        pipeExtras = PipeExtras(
            url = item.url,
            headers = item.extraHeaders,
            tokenUrl = item.tokenUrl,
            tokenMatch = item.tokenMatch,
            tokenReplace = item.tokenReplace,
            tokenId = item.tokenId
        )
        showHistoryDialog = false
        startPlayback(item)
    }

    val handlePlay: () -> Unit = handlePlay@{
        val raw = mediaStreamUrl.trim()
        if (raw.isBlank()) {
            showEmptyUrlErrorDialog = true
            return@handlePlay
        }

        var finalUrl = raw
        var finalCookie = cookieValue
        var finalReferer = refererValue
        var finalOrigin = originValue
        var finalUa = userAgent
        var finalCustomUa = customUserAgent
        var finalDrmScheme = drmScheme
        var finalDrmLicense = drmLicenseUrl
        val extras: PipeExtras

        if (raw.contains("|")) {
            val parsed = M3UParser.parseUrlHeaders(raw)
            finalUrl = parsed.cleanUrl
            parsed.headers["cookie"]?.let { finalCookie = it }
            parsed.headers["referer"]?.let { finalReferer = it }
            parsed.headers["origin"]?.let { finalOrigin = it }
            parsed.headers["user-agent"]?.let { v ->
                val match = USER_AGENTS.find { it != "Custom" && it.equals(v, ignoreCase = true) }
                if (match != null) {
                    finalUa = match
                } else {
                    finalUa = "Custom"
                    finalCustomUa = v
                }
            }
            parsed.custom["drm-type"]?.let { finalDrmScheme = normalizeDrmScheme(it) }
            (parsed.custom["drm-url"] ?: parsed.custom["drm-key"])?.let { finalDrmLicense = it }

            extras = PipeExtras(
                url = finalUrl,
                headers = parsed.headers.filterKeys { it.lowercase() !in STD_HEADERS },
                tokenUrl = parsed.custom["tokenurl"],
                tokenMatch = parsed.custom["tokenmatch"],
                tokenReplace = parsed.custom["tokenreplace"],
                tokenId = parsed.custom["tokenid"]?.toIntOrNull()
            )
        } else {
            extras = if (pipeExtras.url == raw) pipeExtras else PipeExtras()
        }

        if (finalUrl.isBlank()) {
            showEmptyUrlErrorDialog = true
            return@handlePlay
        }

        mediaStreamUrl = finalUrl
        cookieValue = finalCookie
        refererValue = finalReferer
        originValue = finalOrigin
        userAgent = finalUa
        if (finalUa == "Custom") customUserAgent = finalCustomUa
        drmScheme = finalDrmScheme
        drmLicenseUrl = finalDrmLicense
        pipeExtras = extras

        val newItem = StreamHistoryItem(
            url = finalUrl,
            cookie = finalCookie,
            referer = finalReferer,
            origin = finalOrigin,
            drmLicense = finalDrmLicense,
            userAgent = finalUa,
            drmScheme = finalDrmScheme,
            tokenUrl = extras.tokenUrl,
            tokenMatch = extras.tokenMatch,
            tokenReplace = extras.tokenReplace,
            tokenId = extras.tokenId,
            customUa = if (finalUa == "Custom") finalCustomUa else "",
            extraHeaders = extras.headers
        )
        historyUrls.removeAll { it.url == finalUrl }
        historyUrls.add(0, newItem)
        while (historyUrls.size > MAX_HISTORY) historyUrls.removeAt(historyUrls.lastIndex)
        persistHistory()

        startPlayback(newItem)
    }

    val d = AppTheme.dimens

    if (showEmptyUrlErrorDialog) {
        PremiumDialogScaffold(
            title = "Stream URL Required",
            subtitle = "Please enter or paste a valid M3U8, MPD, or MP4 stream link.",
            onDismiss = { showEmptyUrlErrorDialog = false },
            hasBody = false,
            actions = {
                PremiumButton("OK", { showEmptyUrlErrorDialog = false }, primary = true)
            }
        )
    }

    if (showCustomUaDialog) {
        PremiumDialogScaffold(
            title = "Custom User-Agent",
            subtitle = "Enter the exact User-Agent header value",
            onDismiss = { showCustomUaDialog = false },
            actions = {
                PremiumButton("CANCEL", { showCustomUaDialog = false })
                PremiumButton("APPLY", {
                    userAgent = "Custom"
                    showCustomUaDialog = false
                }, primary = true)
            }
        ) {
            AppTextField(
                value = customUserAgent,
                onValueChange = { customUserAgent = it },
                label = "User-Agent",
                imeAction = ImeAction.Done,
                onDone = {
                    userAgent = "Custom"
                    showCustomUaDialog = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .initialFocus(tvOnly = false)
            )
        }
    }

    if (showUserAgentDropdown) {
        PremiumDialogScaffold(
            title = "Select User-Agent",
            onDismiss = { showUserAgentDropdown = false },
            scrollContent = false
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(
                    items = USER_AGENTS,
                    key = { index, ua -> "ua_${index}_$ua" }
                ) { _, option ->
                    PremiumOptionRow(
                        title = option,
                        selected = userAgent == option,
                        modifier = if (userAgent == option) Modifier.initialFocus() else Modifier,
                        onClick = {
                            if (option == "Custom") {
                                showCustomUaDialog = true
                            } else {
                                userAgent = option
                            }
                            showUserAgentDropdown = false
                        }
                    )
                }
            }
        }
    }

    if (showDrmSchemeDropdown) {
        PremiumDialogScaffold(
            title = "Select DRM Scheme",
            onDismiss = { showDrmSchemeDropdown = false },
            scrollContent = false
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(
                    items = DRM_SCHEMES,
                    key = { index, drm -> "drm_${index}_$drm" }
                ) { _, option ->
                    PremiumOptionRow(
                        title = option,
                        selected = drmScheme == option,
                        modifier = if (drmScheme == option) Modifier.initialFocus() else Modifier,
                        onClick = {
                            drmScheme = option
                            showDrmSchemeDropdown = false
                        }
                    )
                }
            }
        }
    }

    if (showHistoryDialog) {
        PremiumDialogScaffold(
            title = "Stream History",
            subtitle = if (historyUrls.isEmpty()) "No recent streams yet"
            else "${historyUrls.size} recent stream${if (historyUrls.size > 1) "s" else ""}",
            onDismiss = { showHistoryDialog = false },
            scrollContent = false
        ) {
            if (historyUrls.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Links you play will appear here for 1-tap replay.",
                        color = PlayzTextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(
                        items = historyUrls.toList(),
                        key = { index, item -> "hist_${index}_${item.url}" }
                    ) { _, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TvFocusableItem(
                                onClick = { playFromHistory(item) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Column {
                                    Text(
                                        text = hostLabelOf(item.url),
                                        color = PlayzTextPrimary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.url,
                                        color = PlayzTextSecondary,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            AppIconButton(
                                icon = Icons.Default.Delete,
                                contentDescription = "Delete from history",
                                onClick = {
                                    historyUrls.remove(item)
                                    persistHistory()
                                },
                                tint = PlayzLiveRed,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayzAppGlassBrush)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Exact PlayZ Flat `#1E2638` Top Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PlayzToolbar)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Network Stream",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable { showHistoryDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = "Stream history",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            top = 12.dp,
                            bottom = d.bottomBarClearance + 76.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Exact PlayZ 5 Stacked Outlined Fields (Screenshot 20)
                    StreamTextField(
                        label = "Stream Url",
                        value = mediaStreamUrl,
                        onValueChange = { mediaStreamUrl = it },
                        modifier = Modifier.initialFocus()
                    )
                    StreamTextField(
                        label = "Cookie",
                        value = cookieValue,
                        onValueChange = { cookieValue = it }
                    )
                    StreamTextField(
                        label = "Referer",
                        value = refererValue,
                        onValueChange = { refererValue = it }
                    )
                    StreamTextField(
                        label = "Origin",
                        value = originValue,
                        onValueChange = { originValue = it }
                    )
                    StreamTextField(
                        label = "Drm License",
                        value = drmLicenseUrl,
                        onValueChange = { drmLicenseUrl = it }
                    )

                    // Exact PlayZ Side-by-Side `#3A5BFE`-Bordered Dropdowns (Screenshot 20)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SelectField(
                            label = "User-Agent",
                            value = userAgent,
                            onClick = { showUserAgentDropdown = true },
                            modifier = Modifier.weight(1f)
                        )
                        SelectField(
                            label = "DRM Scheme",
                            value = drmScheme.replaceFirstChar { it.uppercase() },
                            onClick = { showDrmSchemeDropdown = true },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (pipeExtras.url.isNotEmpty() && pipeExtras.url == mediaStreamUrl.trim()) {
                        val notes = buildList {
                            if (pipeExtras.headers.isNotEmpty())
                                add("Headers: " + pipeExtras.headers.keys.joinToString(", "))
                            if (pipeExtras.tokenUrl != null || pipeExtras.tokenId != null) add("Token")
                        }
                        if (notes.isNotEmpty()) {
                            Text(
                                text = "Detected: " + notes.joinToString(" · "),
                                color = PlayzPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Compact 1-tap Recent Streams strip if history exists
                    if (historyUrls.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Recent Streams",
                            color = PlayzTextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(
                                items = historyUrls.take(6),
                                key = { idx, item -> "rec_${idx}_${item.url}" }
                            ) { _, item ->
                                FocusSurface(
                                    onClick = { playFromHistory(item) },
                                    shape = RoundedCornerShape(10.dp),
                                    containerColor = PlayzCardBg,
                                    focusedContainerColor = PlayzTabActiveGlow,
                                    restingBorderColor = PlayzCardStroke,
                                    ringColor = PlayzPrimary
                                ) { _ ->
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = null,
                                            tint = PlayzPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = hostLabelOf(item.url),
                                            color = PlayzTextPrimary,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Exact PlayZ TV Screenshot 20 Floating Circular Play Button (`#283246` + `#3A5BFE` ring)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = d.bottomBarClearance + 14.dp)
                .size(58.dp)
                .shadow(12.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xFF2B3548))
                .border(1.5.dp, PlayzPrimary, CircleShape)
                .clickable(onClick = handlePlay),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Play stream",
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}
