package com.lu4p.fokuslauncher.ui.search

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lu4p.fokuslauncher.data.model.AppInfo
import com.lu4p.fokuslauncher.search.AiAnswerState
import com.lu4p.fokuslauncher.search.GlobalSearchContact
import com.lu4p.fokuslauncher.search.GlobalSearchFile
import com.lu4p.fokuslauncher.search.InstantToolResult
import com.lu4p.fokuslauncher.ui.util.LocalSystemAnimationsEnabled
import com.lu4p.fokuslauncher.ui.util.OnResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val SearchCanvasColor = Color(0xFF09090B)
private val SearchCardSurface = Color(0xFF141418)
private val SearchCardBorder = Color.White.copy(alpha = 0.08f)
private val SearchBarBorder = Color.White.copy(alpha = 0.14f)

private data class SearchHintChip(
    val label: String,
    val template: String,
    val icon: ImageVector,
)

private val QuickToolHints = listOf(
    SearchHintChip("Calc", "250 * 1.18", Icons.Default.Calculate),
    SearchHintChip("Units", "10 km to miles", Icons.Default.SwapHoriz),
    SearchHintChip("Currency", "100 usd to inr", Icons.Default.CurrencyExchange),
    SearchHintChip("Timer", "timer 10 min", Icons.Default.Timer),
    SearchHintChip("Alarm", "alarm 7:00 am", Icons.Default.Alarm),
    SearchHintChip("Define", "define ", Icons.AutoMirrored.Filled.MenuBook),
    SearchHintChip("Color", "#38BDF8", Icons.Default.Palette),
)

private object GlobalSearchIconCache {
    private val cache = LruCache<String, ImageBitmap>(80)

    fun get(packageName: String): ImageBitmap? = cache.get(packageName)

    suspend fun load(context: Context, packageName: String): ImageBitmap? {
        cache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                val bmp = drawable.toBitmap(width = 96, height = 96, config = Bitmap.Config.ARGB_8888)
                bmp.asImageBitmap().also { cache.put(packageName, it) }
            }.getOrNull()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalSearchScreen(
    modifier: Modifier = Modifier,
    viewModel: GlobalSearchViewModel = hiltViewModel(),
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val animationsEnabled = LocalSystemAnimationsEnabled.current

    val contactsPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.refreshPermissions()
        }

    val mediaPermissionsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            viewModel.refreshPermissions()
        }

    OnResumeEffect {
        viewModel.refreshPermissions()
        viewModel.reloadApps()
    }

    LaunchedEffect(Unit) {
        viewModel.clearQuery()
        runCatching { focusRequester.requestFocus() }
        if (animationsEnabled) delay(110L)
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
        (context as? Activity)?.window?.let { window ->
            WindowInsetsControllerCompat(window, view).show(WindowInsetsCompat.Type.ime())
        }
        delay(90L)
        val imeVisible = ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.ime()) == true
        if (!imeVisible) {
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
            (context as? Activity)?.window?.let { window ->
                WindowInsetsControllerCompat(window, view).show(WindowInsetsCompat.Type.ime())
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clearQuery()
        }
    }

    BackHandler {
        keyboardController?.hide()
        viewModel.clearQuery()
        onClose()
    }

    val trimmedQuery = uiState.query.trim()

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(SearchCanvasColor)
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .navigationBarsPadding(),
    ) {
        // Spotlight-style Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SearchCardSurface,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .border(1.dp, SearchBarBorder, RoundedCornerShape(16.dp)),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            keyboardController?.hide()
                            viewModel.clearQuery()
                            onClose()
                        },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Box(
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (uiState.query.isEmpty()) {
                            Text(
                                text = "Search anything…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = uiState.query,
                            onValueChange = viewModel::onQueryChange,
                            singleLine = true,
                            textStyle =
                                MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Normal,
                                ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions =
                                KeyboardActions(
                                    onSearch = {
                                        keyboardController?.hide()
                                        when {
                                            uiState.instantTool is InstantToolResult.AlarmAction -> {
                                                val alarm = uiState.instantTool as InstantToolResult.AlarmAction
                                                viewModel.triggerAlarm(alarm.hour, alarm.minute)
                                                onClose()
                                            }
                                            uiState.instantTool is InstantToolResult.TimerAction -> {
                                                val timer = uiState.instantTool as InstantToolResult.TimerAction
                                                viewModel.triggerTimer(timer.durationSeconds)
                                                onClose()
                                            }
                                            uiState.detectedWebsiteUrl != null -> {
                                                uiState.detectedWebsiteUrl?.let(viewModel::openUrl)
                                                onClose()
                                            }
                                            uiState.matchingApps.size == 1 &&
                                                uiState.matchingContacts.isEmpty() &&
                                                uiState.matchingFiles.isEmpty() &&
                                                uiState.instantTool == null -> {
                                                viewModel.launchApp(uiState.matchingApps.first())
                                                onClose()
                                            }
                                            uiState.settings.aiEnabled && trimmedQuery.contains(' ') -> {
                                                viewModel.askAi(trimmedQuery)
                                            }
                                            trimmedQuery.isNotEmpty() -> {
                                                viewModel.searchWeb(trimmedQuery)
                                                onClose()
                                            }
                                        }
                                    },
                                ),
                            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                        )
                    }

                    if (uiState.query.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.clearQuery() },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear",
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Global Search Settings",
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        if (trimmedQuery.isEmpty()) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().imePadding(),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                // Quick-launch apps strip
                if (uiState.quickApps.isNotEmpty()) {
                    item(key = "quick_apps_header") {
                        Text(
                            text = "QUICK LAUNCH",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        )
                    }
                    item(key = "quick_apps_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(uiState.quickApps, key = { "${it.packageName}_${it.userHandle}" }) { app ->
                                QuickAppTile(
                                    app = app,
                                    onClick = {
                                        keyboardController?.hide()
                                        viewModel.launchApp(app)
                                        onClose()
                                    },
                                )
                            }
                        }
                    }
                }

                // Instant Tool starters
                if (uiState.settings.toolsEnabled) {
                    item(key = "hints_header") {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "TRY INSTANT TOOLS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        )
                    }
                    item(key = "hints_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(QuickToolHints, key = { it.label }) { hint ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SearchCardSurface,
                                    modifier = Modifier
                                        .border(0.75.dp, SearchCardBorder, RoundedCornerShape(12.dp))
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { viewModel.onQueryChange(hint.template) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = hint.icon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = hint.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Permission prompt chips (only if missing)
                val needsContacts = uiState.settings.contactsEnabled && !uiState.hasContactsPermission
                val needsFiles = uiState.settings.filesEnabled && !uiState.hasFilesPermission
                if (needsContacts || needsFiles) {
                    item(key = "permissions_section") {
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (needsContacts) {
                                PermissionPill(
                                    label = "Enable Contacts",
                                    onClick = {
                                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                    },
                                )
                            }
                            if (needsFiles) {
                                PermissionPill(
                                    label = "Enable Files",
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                            val intent =
                                                Intent(
                                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                                    Uri.parse("package:${context.packageName}"),
                                                )
                                            runCatching { context.startActivity(intent) }
                                        } else {
                                            mediaPermissionsLauncher.launch(
                                                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE),
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                item(key = "subtle_tip") {
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Tip: Press search on your keyboard to open the top match or ask AI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.36f),
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).imePadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                // 1. Instant Tool Hero Card
                uiState.instantTool?.let { tool ->
                    item(key = "instant_tool") {
                        InstantToolCard(
                            tool = tool,
                            onCopy = { text -> copyToClipboard(context, text) },
                            onAction = {
                                when (tool) {
                                    is InstantToolResult.AlarmAction -> {
                                        keyboardController?.hide()
                                        viewModel.triggerAlarm(tool.hour, tool.minute)
                                        onClose()
                                    }
                                    is InstantToolResult.TimerAction -> {
                                        keyboardController?.hide()
                                        viewModel.triggerTimer(tool.durationSeconds)
                                        onClose()
                                    }
                                    else -> copyToClipboard(context, tool.copyValue)
                                }
                            },
                        )
                    }
                }

                // 2. AI Answer / Ask AI
                if (uiState.settings.aiEnabled) {
                    item(key = "ai_section") {
                        AiSectionCard(
                            query = trimmedQuery,
                            aiState = uiState.aiAnswer,
                            onAskAi = {
                                keyboardController?.hide()
                                viewModel.askAi(trimmedQuery)
                            },
                            onCopy = { answer -> copyToClipboard(context, answer) },
                            onClear = viewModel::clearAiAnswer,
                            onOpenSettings = onOpenSettings,
                        )
                    }
                }

                // 3. Direct Website
                uiState.detectedWebsiteUrl?.let { url ->
                    item(key = "website_direct") {
                        ActionResultRow(
                            icon = Icons.Default.Language,
                            title = url,
                            subtitle = "Open website directly",
                            onClick = {
                                keyboardController?.hide()
                                viewModel.openUrl(url)
                                onClose()
                            },
                        )
                    }
                }

                // 4. Apps
                if (uiState.matchingApps.isNotEmpty()) {
                    item(key = "header_apps") { SectionHeaderLabel("APPS") }
                    item(key = "card_apps") {
                        ResultGroupCard {
                            uiState.matchingApps.forEachIndexed { idx, app ->
                                AppResultRow(
                                    app = app,
                                    onClick = {
                                        keyboardController?.hide()
                                        viewModel.launchApp(app)
                                        onClose()
                                    },
                                )
                                if (idx < uiState.matchingApps.lastIndex) {
                                    ResultDivider()
                                }
                            }
                        }
                    }
                }

                // 5. Contacts
                if (uiState.settings.contactsEnabled &&
                    uiState.hasContactsPermission &&
                    uiState.matchingContacts.isNotEmpty()
                ) {
                    item(key = "header_contacts") { SectionHeaderLabel("CONTACTS") }
                    item(key = "card_contacts") {
                        ResultGroupCard {
                            uiState.matchingContacts.forEachIndexed { idx, contact ->
                                ContactResultRow(
                                    contact = contact,
                                    showWhatsApp = uiState.isWhatsAppInstalled,
                                    onCall = {
                                        keyboardController?.hide()
                                        viewModel.dialContact(contact.primaryNumber)
                                    },
                                    onSms = {
                                        keyboardController?.hide()
                                        viewModel.smsContact(contact.primaryNumber)
                                    },
                                    onWhatsApp = {
                                        keyboardController?.hide()
                                        viewModel.openWhatsApp(contact.primaryNumber)
                                    },
                                )
                                if (idx < uiState.matchingContacts.lastIndex) {
                                    ResultDivider()
                                }
                            }
                        }
                    }
                }

                // 6. Files
                if (uiState.settings.filesEnabled &&
                    uiState.hasFilesPermission &&
                    trimmedQuery.length >= 2 &&
                    uiState.matchingFiles.isNotEmpty()
                ) {
                    item(key = "header_files") { SectionHeaderLabel("FILES") }
                    item(key = "card_files") {
                        ResultGroupCard {
                            uiState.matchingFiles.forEachIndexed { idx, file ->
                                FileResultRow(
                                    file = file,
                                    onClick = {
                                        keyboardController?.hide()
                                        viewModel.openFile(file)
                                    },
                                )
                                if (idx < uiState.matchingFiles.lastIndex) {
                                    ResultDivider()
                                }
                            }
                        }
                    }
                }

                // 7. Device Settings
                if (uiState.settings.settingsSearchEnabled &&
                    uiState.matchingSettings.isNotEmpty()
                ) {
                    item(key = "header_settings") { SectionHeaderLabel("SETTINGS") }
                    item(key = "card_settings") {
                        ResultGroupCard {
                            uiState.matchingSettings.forEachIndexed { idx, setting ->
                                ActionResultRowInline(
                                    icon = Icons.Default.Settings,
                                    title = setting.title,
                                    subtitle = "Device setting",
                                    onClick = {
                                        keyboardController?.hide()
                                        viewModel.openSetting(setting)
                                    },
                                )
                                if (idx < uiState.matchingSettings.lastIndex) {
                                    ResultDivider()
                                }
                            }
                        }
                    }
                }

                // 8. Web Search fallback
                if (uiState.settings.websitesEnabled) {
                    item(key = "web_search_fallback") {
                        Spacer(Modifier.height(2.dp))
                        ActionResultRow(
                            icon = Icons.Default.Search,
                            title = "Search \"$trimmedQuery\"",
                            subtitle = "on ${uiState.settings.webSearchEngine.displayName}",
                            onClick = {
                                keyboardController?.hide()
                                viewModel.searchWeb(trimmedQuery)
                                onClose()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIconAvatar(
    packageName: String,
    label: String,
    sizeDp: Int = 36,
) {
    val context = LocalContext.current
    val iconBitmap by produceState<ImageBitmap?>(
        initialValue = GlobalSearchIconCache.get(packageName),
        key1 = packageName,
    ) {
        if (value == null) {
            value = GlobalSearchIconCache.load(context, packageName)
        }
    }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape((sizeDp * 0.28f).dp))
            .background(Color.White.copy(alpha = 0.08f)),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = iconBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = label.firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun QuickAppTile(
    app: AppInfo,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(68.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
    ) {
        AppIconAvatar(packageName = app.packageName, label = app.label, sizeDp = 44)
        Spacer(Modifier.height(6.dp))
        Text(
            text = app.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PermissionPill(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
        modifier = Modifier
            .border(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun ResultGroupCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SearchCardSurface)
            .border(0.75.dp, SearchCardBorder, RoundedCornerShape(14.dp)),
    ) {
        content()
    }
}

@Composable
private fun ResultDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 60.dp, end = 12.dp),
        thickness = 0.5.dp,
        color = Color.White.copy(alpha = 0.07f),
    )
}

@Composable
private fun SectionHeaderLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 0.8.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f),
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 6.dp),
    )
}

@Composable
private fun InstantToolCard(
    tool: InstantToolResult,
    onCopy: (String) -> Unit,
    onAction: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF171B24),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable { onAction() },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (tool) {
                is InstantToolResult.ColorPreview -> {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(tool.argb))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                    )
                }
                is InstantToolResult.AlarmAction, is InstantToolResult.TimerAction -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.16f),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Alarm,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
                else -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.16f),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tool.title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                    ),
                    color = Color.White,
                )
                Text(
                    text = tool.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.65f),
                )
            }
            IconButton(onClick = { onCopy(tool.copyValue) }) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy",
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun AiSectionCard(
    query: String,
    aiState: AiAnswerState,
    onAskAi: () -> Unit,
    onCopy: (String) -> Unit,
    onClear: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SearchCardSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.75.dp, SearchCardBorder, RoundedCornerShape(14.dp))
            .animateContentSize(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            when (aiState) {
                is AiAnswerState.Idle -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onAskAi() },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            modifier = Modifier.size(32.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Ask AI",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "\"$query\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                is AiAnswerState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Thinking…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                        )
                    }
                }
                is AiAnswerState.Success -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = aiState.providerLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onCopy(aiState.answer) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy answer",
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        IconButton(
                            onClick = onClear,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear answer",
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = aiState.answer,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (aiState.query != query) {
                        Spacer(modifier = Modifier.height(4.dp))
                        TextButton(onClick = onAskAi) {
                            Text("Ask AI: \"$query\"")
                        }
                    }
                }
                is AiAnswerState.Error -> {
                    Text(
                        text = aiState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Row {
                        TextButton(onClick = onAskAi) { Text("Retry") }
                        TextButton(onClick = onOpenSettings) { Text("AI Settings") }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppResultRow(
    app: AppInfo,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconAvatar(packageName = app.packageName, label = app.label, sizeDp = 36)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "App",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f),
            )
        }
    }
}

@Composable
private fun ContactResultRow(
    contact: GlobalSearchContact,
    showWhatsApp: Boolean,
    onCall: () -> Unit,
    onSms: () -> Unit,
    onWhatsApp: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCall)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            modifier = Modifier.size(36.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = contact.displayName.firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.displayName,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = contact.primaryNumber,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                maxLines = 1,
            )
        }
        IconButton(onClick = onCall, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.Call, contentDescription = "Call", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onSms, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.Sms, contentDescription = "Message", modifier = Modifier.size(18.dp))
        }
        if (showWhatsApp) {
            IconButton(onClick = onWhatsApp, modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "WhatsApp", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun FileResultRow(
    file: GlobalSearchFile,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.White.copy(alpha = 0.08f),
            modifier = Modifier.size(36.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file.name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            file.relativePath?.takeIf { it.isNotBlank() }?.let { path ->
                Text(
                    text = path,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ActionResultRowInline(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            modifier = Modifier.size(36.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
            )
        }
    }
}

@Composable
private fun ActionResultRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    ResultGroupCard {
        ActionResultRowInline(
            icon = icon,
            title = title,
            subtitle = subtitle,
            onClick = onClick,
        )
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Global Search", text))
    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
}
