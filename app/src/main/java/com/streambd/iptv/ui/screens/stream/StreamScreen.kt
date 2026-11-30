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
import androidx.compose.material.icons.filled.Menu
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.streambd.iptv.data.models.StreamSource
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.AppButton
import com.streambd.iptv.ui.components.AppIconButton
import com.streambd.iptv.ui.components.AppTextField
import com.streambd.iptv.ui.components.CollapsibleSection
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.M3TonalLabel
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
 * Exact PlayZ TV Network Stream Screen (`fragment_ns.xml`):
 *  • Flat `#1E2638` PlayZ Toolbar + History button
 *  • Midnight Navy Glass canvas (`PlayzAppGlassBrush`)
 *  • `#121A27` + `#33FFFFFF` bordered PlayZ Stream card + Royal Blue `#3A5BFE` Play CTA
 *  • Inline Recent Streams strip + collapsible Headers & DRM section
 */
@Composable
fun StreamScreen(
    mainViewModel: MainViewModel,
    tmdbViewModel: TmdbViewModel,
    navController: NavController,
    onMenuClick: (() -> Unit)? = null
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
    val isTv = LocalDeviceProfile.current.isTv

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
                PremiumButton("Cancel", { showCustomUaDialog = false })
                PremiumButton("Apply", {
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
                    .padding(horizontal = 4.dp, vertical = 4.dp)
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
            subtitle = if (historyUrls.isEmpty())
                "No recent streams yet"
            else
                "${historyUrls.size} recent stream${if (historyUrls.size > 1) "s" else ""}",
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

    var advancedExpanded by remember {
        mutableStateOf(
            cookieValue.isNotBlank() || refererValue.isNotBlank() || originValue.isNotBlank() ||
                drmLicenseUrl.isNotBlank() || userAgent != "Default" ||
                pipeExtras.headers.isNotEmpty()
        )
    }
    val advancedSummary = listOfNotNull(
        "Cookie".takeIf { cookieValue.isNotBlank() },
        "Referer".takeIf { refererValue.isNotBlank() },
        "Origin".takeIf { originValue.isNotBlank() },
        "UA: $userAgent".takeIf { userAgent != "Default" },
        "DRM: $drmScheme".takeIf { !drmScheme.equals("None", ignoreCase = true) }
    ).joinToString(" · ").ifEmpty { "Cookie, Referer, Origin, UA & DRM" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayzAppGlassBrush)
    ) {
        // ── Exact PlayZ TV `#1E2638` Flat Toolbar ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PlayzToolbar)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onMenuClick != null && !isTv) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onMenuClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = "Menu",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
            }

            Text(
                text = "Network Stream",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )

            FocusSurface(
                onClick = { showHistoryDialog = true },
                shape = RoundedCornerShape(18.dp),
                containerColor = PlayzCardBg,
                focusedContainerColor = PlayzPrimary,
                restingBorderColor = PlayzCardStroke,
                ringColor = PlayzPrimary
            ) { _ ->
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (historyUrls.isEmpty()) "History" else "History (${historyUrls.size})",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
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
                    .padding(top = 12.dp, bottom = d.bottomBarClearance),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // ── PlayZ Network Streamer Card (`fragment_ns.xml`) ──
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PlayzCardBg)
                        .border(1.dp, PlayzCardStroke, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column {
                        Text(
                            text = "Play Direct Stream",
                            color = PlayzTextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "M3U8 · MPD · MP4 · Pipe Headers (|referer=...)",
                            color = PlayzTextSecondary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    StreamTextField(
                        label = "Media Stream URL",
                        value = mediaStreamUrl,
                        onValueChange = { mediaStreamUrl = it },
                        modifier = Modifier.initialFocus()
                    )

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
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    AppButton(
                        text = "Play Stream",
                        onClick = handlePlay,
                        icon = Icons.Default.PlayArrow,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // ── Inline Recent Streams Shelf ──
                if (historyUrls.isNotEmpty()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Recent Streams",
                                color = PlayzTextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tap to play",
                                color = PlayzTextSecondary,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = historyUrls.take(8),
                                key = { idx, item -> "rec_${idx}_${item.url}" }
                            ) { _, item ->
                                FocusSurface(
                                    onClick = { playFromHistory(item) },
                                    modifier = Modifier.width(208.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    containerColor = PlayzCardBg,
                                    focusedContainerColor = PlayzTabActiveGlow,
                                    restingBorderColor = PlayzCardStroke,
                                    ringColor = PlayzPrimary,
                                    contentAlignment = Alignment.CenterStart,
                                    propagateMinConstraints = true
                                ) { _ ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(11.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(PlayzTabActiveGlow),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayArrow,
                                                contentDescription = null,
                                                tint = PlayzPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = hostLabelOf(item.url),
                                                color = PlayzTextPrimary,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            val tag = buildList {
                                                if (item.userAgent != "Default") add(item.userAgent)
                                                if (!item.drmScheme.equals("None", ignoreCase = true) && item.drmLicense.isNotBlank()) {
                                                    add(item.drmScheme.uppercase())
                                                }
                                            }.joinToString(" · ").ifEmpty { "Direct URL" }
                                            M3TonalLabel(
                                                text = tag,
                                                containerColor = PlayzToolbar,
                                                contentColor = PlayzTextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Advanced Headers & DRM Card (`fragment_ns.xml` dropdown style) ──
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PlayzCardBg)
                        .border(1.dp, PlayzCardStroke, RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    CollapsibleSection(
                        title = "Headers & DRM",
                        summary = advancedSummary,
                        expanded = advancedExpanded,
                        onToggle = { advancedExpanded = !advancedExpanded }
                    ) {
                        StreamTextField(
                            label = "Cookie Value",
                            value = cookieValue,
                            onValueChange = { cookieValue = it }
                        )
                        StreamTextField(
                            label = "Referer Value",
                            value = refererValue,
                            onValueChange = { refererValue = it }
                        )
                        StreamTextField(
                            label = "Origin Value",
                            value = originValue,
                            onValueChange = { originValue = it }
                        )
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
                                value = drmScheme,
                                onClick = { showDrmSchemeDropdown = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        StreamTextField(
                            label = "DRM License URL",
                            value = drmLicenseUrl,
                            onValueChange = { drmLicenseUrl = it }
                        )
                    }
                }
            }
        }
    }
}
