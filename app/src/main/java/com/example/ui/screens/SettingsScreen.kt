package com.example.ui.screens

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.example.ui.theme.LiveCrimsonText
import com.example.ui.components.heCount
import com.example.ui.components.Bidi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.PitchGreen
import com.example.ui.theme.ElectricSapphireBright
import com.example.ui.theme.ElectricSapphireContainer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.example.data.football.HighlightlyUsage
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.ui.update.AppUpdateSettingsContent
import com.example.data.cloud.PlaylistProfile
import com.example.data.cloud.PlaylistType
import com.example.data.iptv.ChannelNameCleaner
import com.example.data.iptv.IsraeliChannelDictionary
import com.example.data.iptv.SyncProgress
import com.example.data.iptv.XtreamAccountInfo
import com.example.data.local.AutoSyncInterval
import com.example.data.local.BufferProfile
import com.example.data.local.DisplayModePreference
import com.example.data.local.PreferredLanguagePref
import com.example.data.local.SubtitleColorPref
import com.example.data.local.SubtitleSizePref
import com.example.data.local.SubtitleStylePrefs
import com.example.ui.components.LocalIsTvMode
import com.example.ui.components.SignOutDialog
import com.example.ui.providers.DeleteProviderDialog
import com.example.ui.components.LuminaFilterPill
import com.example.ui.components.SyncProgressBanner
import com.example.ui.components.luminaInteractive
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SlateMutedText
import com.example.ui.components.luminaSwitchColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    userEmail: String,
    userDisplayName: String,
    playlists: List<PlaylistProfile>,
    activePlaylist: PlaylistProfile?,
    accountInfo: XtreamAccountInfo?,
    syncProgress: SyncProgress,
    displayModePref: DisplayModePreference,
    isHardwareTv: Boolean,
    cleanChannelNames: Boolean,
    autoSyncInterval: AutoSyncInterval,
    autoSyncWifiOnly: Boolean,
    lastLocalSyncMs: Long,
    pinnedCategoriesCount: Int,
    hiddenCategoriesCount: Int,
    channelCount: Int,
    vodCount: Int,
    seriesCount: Int,
    onAddProvider: () -> Unit,
    onEditProvider: (PlaylistProfile) -> Unit,
    onSelectProvider: (PlaylistProfile) -> Unit,
    onDeleteProvider: (PlaylistProfile) -> Unit,
    onSyncNow: () -> Unit,
    onRefreshEpg: () -> Unit,
    onChangeDisplayMode: (DisplayModePreference) -> Unit,
    onToggleCleanChannelNames: (Boolean) -> Unit,
    onChangeAutoSyncInterval: (AutoSyncInterval) -> Unit,
    onToggleAutoSyncWifiOnly: (Boolean) -> Unit,
    onToggleBackgroundSync: (Boolean) -> Unit = {},
    onOpenCategoryManager: () -> Unit,
    onSignOut: () -> Unit,
    bufferProfile: BufferProfile = BufferProfile.BALANCED,
    autoReconnect: Boolean = true,
    matchRefreshRate: Boolean = false,
    onToggleMatchRefreshRate: (Boolean) -> Unit = {},
    autoPlayLastChannel: Boolean = false,
    subtitleStyle: SubtitleStylePrefs = SubtitleStylePrefs(),
    epgTimeOffsetMinutes: Int = 0,
    extraEpgUrl: String = "",
    epgMatchedCount: Int = 0,
    onChangeBufferProfile: (BufferProfile) -> Unit = {},
    onToggleAutoReconnect: (Boolean) -> Unit = {},
    onToggleAutoPlayLastChannel: (Boolean) -> Unit = {},
    onChangeSubtitleSize: (SubtitleSizePref) -> Unit = {},
    onChangeSubtitleColor: (SubtitleColorPref) -> Unit = {},
    onToggleSubtitleDarkBg: (Boolean) -> Unit = {},
    onChangeEpgTimeOffset: (Int) -> Unit = {},
    onSaveExtraEpgUrl: (String) -> Unit = {},
    antiSpoilerMode: Boolean = false,
    preferIsraeliStreams: Boolean = true,
    followedLeaguesCount: Int = 0,
    followedTeamsCount: Int = 0,
    onToggleAntiSpoilerMode: (Boolean) -> Unit = {},
    onTogglePreferIsraeliStreams: (Boolean) -> Unit = {},
    onOpenFootballCenter: () -> Unit = {},
    highlightlyKey: String = "",
    highlightlyUsage: HighlightlyUsage = HighlightlyUsage(),
    onSaveHighlightlyKey: (String) -> Unit = {},
    morningSummary: Boolean = false,
    onToggleMorningSummary: (Boolean) -> Unit = {},
    autoRemindFollowedTeams: Boolean = true,
    onToggleAutoRemindFollowedTeams: (Boolean) -> Unit = {},
    epgKeywords: String = "",
    onSaveEpgKeywords: (String) -> Unit = {},
    hebrewChannelNames: Boolean = true,
    autoIsraeliEpg: Boolean = true,
    lastEpgSources: String = "",
    onToggleHebrewChannelNames: (Boolean) -> Unit = {},
    onToggleAutoIsraeliEpg: (Boolean) -> Unit = {},
    liveOnlyMode: Boolean = false,
    /** True on a low-memory device, where "live TV only" is worth suggesting. */
    liveOnlyRecommended: Boolean = false,
    onToggleLiveOnlyMode: (Boolean) -> Unit = {},
    preferredAudioLang: PreferredLanguagePref = PreferredLanguagePref.AUTO,
    preferredSubtitleLang: PreferredLanguagePref = PreferredLanguagePref.AUTO,
    onChangePreferredAudioLang: (PreferredLanguagePref) -> Unit = {},
    onChangePreferredSubtitleLang: (PreferredLanguagePref) -> Unit = {},
    hiddenChannelsCount: Int = 0,
    onOpenHiddenChannels: () -> Unit = {},
    initialCategory: SettingsCategory = SettingsCategory.PROVIDERS
) {
    val isTv = LocalIsTvMode.current
    val hPad = if (isTv) 32.dp else 16.dp

    // On TV the settings are split into categories with a side menu; phones keep one long list.
    var selectedName by rememberSaveable { mutableStateOf(initialCategory.name) }
    val selected = SettingsCategory.fromName(selectedName)
    val show: (SettingsCategory) -> Boolean = { settingsSectionVisible(it, isTv, selected) }
    val listState = rememberLazyListState()
    LaunchedEffect(selected) { listState.scrollToItem(0) }

    var confirmDelete by remember { mutableStateOf<PlaylistProfile?>(null) }
    confirmDelete?.let { pl ->
        DeleteProviderDialog(
            providerName = pl.name,
            onConfirm = {
                confirmDelete = null
                onDeleteProvider(pl)
            },
            onDismiss = { confirmDelete = null }
        )
    }
    var confirmSignOut by remember { mutableStateOf(false) }
    if (confirmSignOut) {
        SignOutDialog(
            onConfirm = {
                confirmSignOut = false
                onSignOut()
            },
            onDismiss = { confirmSignOut = false }
        )
    }

    Row(modifier = Modifier.fillMaxSize()) {
        if (isTv) {
            SettingsCategoryNav(
                selected = selected,
                onSelect = { selectedName = it.name },
                modifier = Modifier
                    .width(240.dp)
                    .fillMaxHeight()
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("settings_list"),
            contentPadding = PaddingValues(
                start = hPad,
                end = hPad,
                top = 14.dp,
                bottom = if (isTv) 48.dp else 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "settings_title") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isTv) selected.titleHe else "הגדרות וספקי IPTV",
                        style = MaterialTheme.typography.headlineMedium,
                        color = PlatinumText
                    )
                    Text(
                        text = "Lumina TV • גרסה ${BuildConfig.VERSION_NAME} (בנייה ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMutedText,
                        modifier = Modifier.testTag("settings_app_version_text")
                    )
                }
            }

            if (show(SettingsCategory.GENERAL)) {
                item(key = "settings_app_update") {
                    SettingsSectionCard(
                        title = "עדכוני אפליקציה",
                        subtitle = "גרסה ${BuildConfig.VERSION_NAME} (בנייה ${BuildConfig.VERSION_CODE})"
                    ) {
                        AppUpdateSettingsContent()
                    }
                }
                if (!isTv) item(key = "settings_morning_summary") {
                    SettingsSectionCard(
                        title = "הערב בטלוויזיה",
                        subtitle = "התראה כל בוקר ב־9:00 עם מה שמשודר הערב בערוצים שלך"
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onToggleMorningSummary(!morningSummary) })
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "סיכום בוקר בטלפון",
                                style = MaterialTheme.typography.titleSmall,
                                color = PlatinumText,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = morningSummary,
                                onCheckedChange = null,
                                colors = luminaSwitchColors(),
                                modifier = Modifier.testTag("toggle_morning_summary")
                            )
                        }
                    }
                }
                item(key = "settings_error_log") {
                    ErrorLogSettingsCard()
                }
            }

            // Sync progress matters on both the providers and the sync pages.
            if (show(SettingsCategory.PROVIDERS) || show(SettingsCategory.CATALOG)) {
                item(key = "settings_sync") {
                    SyncProgressBanner(syncProgress = syncProgress)
                }
            }

            // 1. Android TV / Form-Factor Display Mode Card
            if (show(SettingsCategory.GENERAL)) {
                item(key = "settings_tv_mode") {
                    SettingsSectionCard(
                        title = "תצוגת טלוויזיה (Android TV / 10-Foot UI)",
                        subtitle = if (isHardwareTv) {
                            "זוהה מכשיר Android TV — מצב טלוויזיה פעיל אוטומטית"
                        } else {
                            "ניתן להפעיל מצב טלוויזיה לבדיקה או לשימוש בשלט גם מטאבלט"
                        }
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DisplayModePreference.entries.forEach { mode ->
                                LuminaFilterPill(
                                    label = when (mode) {
                                        DisplayModePreference.AUTO -> "אוטומטי"
                                        DisplayModePreference.TV -> "טלוויזיה (TV)"
                                        DisplayModePreference.TOUCH -> "טלפון/מגע"
                                    },
                                    selected = displayModePref == mode,
                                    onClick = { onChangeDisplayMode(mode) },
                                    testTag = "display_mode_${mode.name.lowercase()}"
                                )
                            }
                        }
                    }
                }
            }

            // 1a. Football Matchday, Anti-Spoiler & Israeli Streams Card
            if (show(SettingsCategory.FOOTBALL)) {
                item(key = "settings_football_prefs") {
                    SettingsSectionCard(
                        title = "כדורגל חי, ספוילרים ועדיפות שידור",
                        subtitle = "$followedLeaguesCount ליגות • $followedTeamsCount קבוצות במעקב • נתוני משחקים בזמן אמת"
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onToggleAntiSpoilerMode(!antiSpoilerMode) })
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VisibilityOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "מצב מניעת ספוילרים",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText
                                )
                                Text(
                                    text = "מסתיר תוצאות וגולים עד שתלחץ לחשיפה (מתאים לדיליי שידורי IPTV)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMutedText
                                )
                            }
                            Switch(
                                checked = antiSpoilerMode,
                                onCheckedChange = null, // the whole row toggles (one focus stop on TV, bigger tap target)
                                colors = luminaSwitchColors(),
                                modifier = Modifier.testTag("toggle_anti_spoiler")
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onTogglePreferIsraeliStreams(!preferIsraeliStreams) })
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SportsSoccer,
                                contentDescription = null,
                                tint = PitchGreen
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "העדפת ערוצים ישראליים במשחקים 🇮🇱",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText
                                )
                                Text(
                                    text = "מציג בראש הרשימה את ספורט 5, ספורט 1-4 ו-ONE לפני שידורים זרים",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMutedText
                                )
                            }
                            Switch(
                                checked = preferIsraeliStreams,
                                onCheckedChange = null, // the whole row toggles (one focus stop on TV, bigger tap target)
                                colors = luminaSwitchColors(),
                                modifier = Modifier.testTag("toggle_prefer_israeli")
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onToggleAutoRemindFollowedTeams(!autoRemindFollowedTeams) })
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = null,
                                tint = CinemaGold
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "תזכורת אוטומטית למשחקי הקבוצות שלי",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText
                                )
                                Text(
                                    text = "כל משחק של קבוצה במעקב מקבל תזכורת 5 דקות לפני. תזכורת שביטלת לא תחזור.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMutedText
                                )
                            }
                            Switch(
                                checked = autoRemindFollowedTeams,
                                onCheckedChange = null, // the whole row toggles
                                colors = luminaSwitchColors(),
                                modifier = Modifier.testTag("toggle_auto_remind_teams")
                            )
                        }

                        EpgKeywordsSection(savedKeywords = epgKeywords, onSave = onSaveEpgKeywords)

                        HighlightlyKeySection(
                            savedKey = highlightlyKey,
                            usage = highlightlyUsage,
                            onSave = onSaveHighlightlyKey
                        )

                        OutlinedButton(
                            onClick = onOpenFootballCenter,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_open_football_button")
                        ) {
                            Icon(Icons.Filled.SportsSoccer, contentDescription = null, tint = PitchGreen)
                            Spacer(Modifier.width(8.dp))
                            Text("פתח מרכז כדורגל ובחר ליגות/קבוצות")
                        }
                    }
                }
            }

            // 1b. Smart Display & Category Manager Card
            if (show(SettingsCategory.CATALOG)) {
                item(key = "settings_smart_catalog") {
                    SettingsSectionCard(
                        title = "חוויית צפייה וניהול קטגוריות",
                        subtitle = "נקה שמות ערוצים רועשים והצמד או הסתר קטגוריות מיותרות בענן"
                    ) {
                        // "Live TV only" for weak devices (per device, not synced)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onToggleLiveOnlyMode(!liveOnlyMode) })
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LiveTv,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "שידור חי בלבד",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText
                                )
                                Text(
                                    text = when {
                                        liveOnlyMode -> "סרטים וסדרות לא נטענים במכשיר הזה. כיבוי יטען אותם מחדש"
                                        liveOnlyRecommended -> "מומלץ למכשיר הזה: בלי סרטים וסדרות, פחות זיכרון ופחות קריסות"
                                        else -> "בלי סרטים וסדרות, למכשירים חלשים. חל רק על המכשיר הזה"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!liveOnlyMode && liveOnlyRecommended) CinemaGold else SlateMutedText
                                )
                            }
                            Switch(
                                checked = liveOnlyMode,
                                onCheckedChange = null, // the whole row toggles (one focus stop on TV, bigger tap target)
                                colors = luminaSwitchColors(),
                                modifier = Modifier.testTag("toggle_live_only_mode")
                            )
                        }

                        // Clean channel names toggle with live preview
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onToggleCleanChannelNames(!cleanChannelNames) })
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoFixHigh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ניקוי שמות ערוצים אוטומטי",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText
                                )
                                val sampleRaw = "IL | VIP RAW: YES SPORT 5 PLUS FHD"
                                val preview = IsraeliChannelDictionary.formatDisplayName(
                                    rawName = sampleRaw,
                                    categoryName = "IL Sports",
                                    cleanNames = cleanChannelNames,
                                    hebrewIsraeliNames = hebrewChannelNames
                                )
                                Text(
                                    text = "תצוגה: $preview",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (cleanChannelNames || hebrewChannelNames) CinemaGold else SlateMutedText
                                )
                            }
                            Switch(
                                checked = cleanChannelNames,
                                onCheckedChange = null, // the whole row toggles (one focus stop on TV, bigger tap target)
                                colors = luminaSwitchColors(),
                                modifier = Modifier.testTag("toggle_clean_channel_names")
                            )
                        }

                        // Hebrew display names for recognized Israeli channels toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onToggleHebrewChannelNames(!hebrewChannelNames) })
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "הצג שמות ערוצים ישראליים בעברית",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText
                                )
                                Text(
                                    text = "מציג ספורט 5, ספורט 1-4, כאן 11, קשת 12, yes ו-HOT בעברית (עם חיפוש בעברית)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMutedText
                                )
                            }
                            Switch(
                                checked = hebrewChannelNames,
                                onCheckedChange = null, // the whole row toggles (one focus stop on TV, bigger tap target)
                                colors = luminaSwitchColors(),
                                modifier = Modifier.testTag("toggle_hebrew_channel_names")
                            )
                        }

                        // Category manager button
                        if (activePlaylist != null) {
                            OutlinedButton(
                                onClick = onOpenCategoryManager,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_category_manager_button")
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "נהל קטגוריות ($pinnedCategoriesCount מוצמדות • $hiddenCategoriesCount מוסתרות)"
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenHiddenChannels,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_hidden_channels_button")
                            ) {
                                Icon(Icons.Filled.VisibilityOff, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("ערוצים מוסתרים ($hiddenChannelsCount)")
                            }
                        }
                    }
                }
            }

                // 1c. Background sync: on/off, interval, Wi-Fi only, sync now, last sync time
            if (show(SettingsCategory.CATALOG)) {
                item(key = "settings_auto_sync") {
                    val backgroundSyncOn = autoSyncInterval != AutoSyncInterval.MANUAL
                    SettingsSectionCard(
                        title = "סנכרון ברקע",
                        subtitle = lastSyncLabel(lastLocalSyncMs)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onToggleBackgroundSync(!backgroundSyncOn) })
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "עדכון אוטומטי של ערוצים, סרטים ולוח שידורים",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText
                                )
                                Text(
                                    text = if (backgroundSyncOn) {
                                        "פועל גם כשהאפליקציה סגורה"
                                    } else {
                                        "כבוי: הקטלוג מתעדכן רק כשלוחצים על סנכרן עכשיו"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMutedText
                                )
                            }
                            Switch(
                                checked = backgroundSyncOn,
                                onCheckedChange = null, // the whole row toggles (one focus stop on TV, bigger tap target)
                                colors = luminaSwitchColors(),
                                modifier = Modifier.testTag("toggle_background_sync")
                            )
                        }

                        if (backgroundSyncOn) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AutoSyncInterval.entries
                                    .filter { it != AutoSyncInterval.MANUAL }
                                    .forEach { interval ->
                                        LuminaFilterPill(
                                            label = interval.labelHe,
                                            selected = autoSyncInterval == interval,
                                            onClick = { onChangeAutoSyncInterval(interval) },
                                            testTag = "auto_sync_${interval.name.lowercase()}"
                                        )
                                    }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onToggleAutoSyncWifiOnly(!autoSyncWifiOnly) })
                                    .background(ObsidianSurfaceElevated)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Wifi,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "רק ב-Wi-Fi או בכבל רשת",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PlatinumText
                                    )
                                    Text(
                                        text = "לא מוריד את הקטלוג על גבי רשת סלולרית",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SlateMutedText
                                    )
                                }
                                Switch(
                                    checked = autoSyncWifiOnly,
                                    onCheckedChange = null, // the whole row toggles (one focus stop on TV, bigger tap target)
                                    colors = luminaSwitchColors(),
                                    modifier = Modifier.testTag("toggle_auto_sync_wifi_only")
                                )
                            }
                        }

                        Button(
                            onClick = onSyncNow,
                            enabled = activePlaylist != null && !syncProgress.isSyncing,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("background_sync_now_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (syncProgress.isSyncing) "מסנכרן..." else "סנכרן עכשיו")
                        }
                    }
                }
            }

            // 1d. Player Stability, Buffer Profile & Auto-Play Last Channel ("מצב ממיר")
            if (show(SettingsCategory.PLAYER)) {
                item(key = "settings_player_stability") {
                    SettingsSectionCard(
                        title = "נגן, יציבות ומצב ממיר (מומלץ לכדורגל)",
                        subtitle = bufferProfile.descriptionHe
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BufferProfile.entries.forEach { profile ->
                                LuminaFilterPill(
                                    label = profile.labelHe,
                                    selected = bufferProfile == profile,
                                    onClick = { onChangeBufferProfile(profile) },
                                    testTag = "buffer_profile_${profile.name.lowercase()}"
                                )
                            }
                        }

                        // Auto-Reconnect toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onToggleAutoReconnect(!autoReconnect) })
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Speed,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "חיבור מחדש אוטומטי בשידור חי",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText
                                )
                                Text(
                                    text = "מתקן אוטומטית ניתוקים רגעיים בזמן משחקים בלי להציג מסך שגיאה",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMutedText
                                )
                            }
                            Switch(
                                checked = autoReconnect,
                                onCheckedChange = null, // the whole row toggles (one focus stop on TV, bigger tap target)
                                colors = luminaSwitchColors(),
                                modifier = Modifier.testTag("toggle_auto_reconnect")
                            )
                        }

                        // TV: refresh rate matching toggle
                        if (isTv) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onToggleMatchRefreshRate(!matchRefreshRate) })
                                    .background(ObsidianSurfaceElevated)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LiveTv,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "התאמת קצב הרענון של המסך לשידור",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PlatinumText
                                    )
                                    Text(
                                        text = "תנועה חלקה יותר בספורט ובסרטים. המסך מחשיך לשנייה כשהקצב מתחלף",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SlateMutedText
                                    )
                                }
                                Switch(
                                    checked = matchRefreshRate,
                                    onCheckedChange = null, // the whole row toggles (one focus stop on TV, bigger tap target)
                                    modifier = Modifier.testTag("toggle_match_refresh_rate")
                                )
                            }
                        }

                        // Auto-Play Last Channel toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onToggleAutoPlayLastChannel(!autoPlayLastChannel) })
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LiveTv,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "פתיחה אוטומטית על הערוץ האחרון (מצב ממיר)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText
                                )
                                Text(
                                    text = "מפעיל מיד את ערוץ השידור החי האחרון עם פתיחת האפליקציה",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMutedText
                                )
                            }
                            Switch(
                                checked = autoPlayLastChannel,
                                onCheckedChange = null, // the whole row toggles (one focus stop on TV, bigger tap target)
                                colors = luminaSwitchColors(),
                                modifier = Modifier.testTag("toggle_auto_play_last")
                            )
                        }
                    }
                }
            }

            // 1e. Subtitle Styling & Preferred Audio/Subtitle Languages
            if (show(SettingsCategory.PLAYER)) {
                item(key = "settings_subtitles") {
                    SettingsSectionCard(
                        title = "שפת שמע, כתוביות ועיצוב",
                        subtitle = "בחר שפת ברירת מחדל לסרטים וסדרות והתאם את עיצוב הכתוביות"
                    ) {
                        Text(
                            text = "שפת שמע מועדפת (ברירת מחדל)",
                            style = MaterialTheme.typography.labelLarge,
                            color = PlatinumText
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PreferredLanguagePref.entries.forEach { lang ->
                                LuminaFilterPill(
                                    label = lang.labelHe,
                                    selected = preferredAudioLang == lang,
                                    onClick = { onChangePreferredAudioLang(lang) },
                                    testTag = "pref_audio_lang_${lang.name.lowercase()}"
                                )
                            }
                        }

                        Text(
                            text = "שפת כתוביות מועדפת (ברירת מחדל)",
                            style = MaterialTheme.typography.labelLarge,
                            color = PlatinumText
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PreferredLanguagePref.entries.forEach { lang ->
                                LuminaFilterPill(
                                    label = lang.labelHe,
                                    selected = preferredSubtitleLang == lang,
                                    onClick = { onChangePreferredSubtitleLang(lang) },
                                    testTag = "pref_sub_lang_${lang.name.lowercase()}"
                                )
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SubtitleSizePref.entries.forEach { sz ->
                                LuminaFilterPill(
                                    label = sz.labelHe,
                                    selected = subtitleStyle.size == sz,
                                    onClick = { onChangeSubtitleSize(sz) },
                                    testTag = "sub_size_${sz.name.lowercase()}"
                                )
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SubtitleColorPref.entries.forEach { col ->
                                LuminaFilterPill(
                                    label = col.labelHe,
                                    selected = subtitleStyle.color == col,
                                    onClick = { onChangeSubtitleColor(col) },
                                    testTag = "sub_color_${col.name.lowercase()}"
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onToggleSubtitleDarkBg(!subtitleStyle.darkBackground) })
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ClosedCaption,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "תיבת רקע כהה מאחורי הכתוביות",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText
                                )
                                Text(
                                    text = "משפר חדות וקריאות על רקע בהיר כמו מגרש כדורגל",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMutedText
                                )
                            }
                            Switch(
                                checked = subtitleStyle.darkBackground,
                                onCheckedChange = null, // the whole row toggles (one focus stop on TV, bigger tap target)
                                colors = luminaSwitchColors(),
                                modifier = Modifier.testTag("toggle_subtitle_bg")
                            )
                        }

                        // Live Preview Box
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianCanvas)
                                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(14.dp))
                                .padding(vertical = 16.dp, horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "שער אדיר בדקה ה-90! איזו דרמה!",
                                color = Color(subtitleStyle.color.argb),
                                fontSize = subtitleStyle.size.spSize.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (subtitleStyle.darkBackground) Color.Black.copy(alpha = 0.72f)
                                        else Color.Transparent
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // 1f. EPG Tuning: Coverage, Time-Shift Offset & Optional Backup XMLTV URL
            if (show(SettingsCategory.EPG)) {
                item(key = "settings_epg_tuning") {
                    var backupEpgInput by remember(extraEpgUrl) { mutableStateOf(extraEpgUrl) }
                    val coverageText = if (channelCount > 0) {
                        "כיסוי נוכחי: ${heCount(epgMatchedCount, "ערוץ אחד", "ערוצים")} מתוך ${"%,d".format(Locale.US, channelCount)} עם לוח שידורים"
                    } else {
                        "כוונן הפרשי שעות או הוסף מקור XMLTV משלים להשלמת ערוצים חסרים"
                    }

                    SettingsSectionCard(
                        title = "שיפור לוח השידורים (EPG)",
                        subtitle = coverageText
                    ) {
                        // Built-in automatic public Israeli XMLTV EPG feed
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .luminaInteractive(shape = RoundedCornerShape(14.dp), tvScale = 1f, onClick = { onToggleAutoIsraeliEpg(!autoIsraeliEpg) })
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "השלם לוח שידורים ישראלי אוטומטית (EPG)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText
                                )
                                Text(
                                    text = "מושך לוח שידורים ישראלי מלא בעברית (ספורט 5, ספורט 1-4, ONE, 11–14, yes, HOT) גם אם הספק לא מספק",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMutedText
                                )
                            }
                            Switch(
                                checked = autoIsraeliEpg,
                                onCheckedChange = null, // the whole row toggles (one focus stop on TV, bigger tap target)
                                colors = luminaSwitchColors(),
                                modifier = Modifier.testTag("toggle_auto_israeli_epg")
                            )
                        }

                        // Time-shift offset stepper (-24h .. +24h in 30-min increments + 1-tap presets)
                        val absMin = abs(epgTimeOffsetMinutes)
                        val hrs = absMin / 60
                        val mins = absMin % 60
                        val sign = when {
                            epgTimeOffsetMinutes > 0 -> "+"
                            epgTimeOffsetMinutes < 0 -> "-"
                            else -> ""
                        }
                        val offsetDisplay = if (epgTimeOffsetMinutes == 0) {
                            "ללא הזזה (0:00)"
                        } else {
                            String.format(Locale.US, "%s%d:%02d שעות", sign, hrs, mins)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianSurfaceElevated)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = CinemaGold
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "תיקון שעות ותאריך EPG (Time-Shift)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PlatinumText
                                    )
                                    Text(
                                        text = offsetDisplay,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (epgTimeOffsetMinutes == 0) SlateMutedText else CinemaGold
                                    )
                                }
                                IconButton(
                                    onClick = { onChangeEpgTimeOffset((epgTimeOffsetMinutes - 30).coerceAtLeast(-1440)) },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("epg_offset_minus")
                                ) {
                                    Icon(Icons.Filled.Remove, contentDescription = "הפחת 30 דקות", tint = PlatinumText)
                                }
                                IconButton(
                                    onClick = { onChangeEpgTimeOffset((epgTimeOffsetMinutes + 30).coerceAtMost(1440)) },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("epg_offset_plus")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "הוסף 30 דקות", tint = PlatinumText)
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val presets = listOf(
                                    -1440 to "-24 שעות",
                                    -120 to "-2 שעות",
                                    0 to "רגיל (0)",
                                    120 to "+2 שעות",
                                    1440 to "+24 שעות"
                                )
                                presets.forEach { (minutes, label) ->
                                    LuminaFilterPill(
                                        label = label,
                                        selected = epgTimeOffsetMinutes == minutes,
                                        onClick = { onChangeEpgTimeOffset(minutes) },
                                        testTag = "epg_offset_preset_$minutes"
                                    )
                                }
                            }
                        }

                        // External Backup XMLTV URLs (supports multiple comma/newline separated feeds)
                        OutlinedTextField(
                            value = backupEpgInput,
                            onValueChange = { backupEpgInput = it },
                            label = { Text("כתובות XMLTV משלימות (ניתן כמה, מופרדות בפסיק או שורה)") },
                            placeholder = { Text("https://example.com/il-epg.xml.gz, https://example.com/sports.xml.gz") },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("extra_epg_url_input")
                        )

                        Button(
                            onClick = { onSaveExtraEpgUrl(backupEpgInput) },
                            enabled = !syncProgress.isSyncing,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("save_extra_epg_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("שמור ועדכן לוח שידורים (EPG)")
                        }

                        if (lastEpgSources.isNotBlank()) {
                            Text(
                                text = "מקורות EPG פעילים: $lastEpgSources",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMutedText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ObsidianCanvas.copy(alpha = 0.7f))
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("epg_sources_diagnostics")
                            )
                        }
                    }
                }
            }

            // 2. Active Catalog Stats & Quick Actions
            if (activePlaylist != null && show(SettingsCategory.PROVIDERS)) {
                item(key = "settings_active_stats") {
                    SettingsSectionCard(
                        title = "סטטוס ספק פעיל: ${Bidi.isolate(activePlaylist.name)}",
                        subtitle = listOf(
                            heCount(channelCount, "ערוץ אחד", "ערוצים"),
                            heCount(vodCount, "סרט אחד", "סרטים"),
                            heCount(seriesCount, "סדרה אחת", "סדרות")
                        ).joinToString(" • ")
                    ) {
                        if (accountInfo != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ObsidianSurfaceElevated)
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val status = xtreamStatus(accountInfo.status)
                                Text(
                                    text = buildAnnotatedString {
                                        append("סטטוס: ")
                                        withStyle(SpanStyle(color = if (status.isProblem) LiveCrimsonText else PlatinumText)) {
                                            append(Bidi.isolate(status.label))
                                        }
                                        append(" • תוקף: ${accountInfo.expiryDateFormatted}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlatinumText
                                )
                                Text(
                                    text = "חיבורים: ${accountInfo.activeConnections}/${accountInfo.maxConnections}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMutedText
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onSyncNow,
                                enabled = !syncProgress.isSyncing,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sync_catalog_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("רענן קטלוג")
                            }
                            OutlinedButton(
                                onClick = onRefreshEpg,
                                enabled = !syncProgress.isSyncing,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sync_epg_button")
                            ) {
                                Icon(Icons.Filled.Tv, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("עדכן EPG")
                            }
                        }
                    }
                }
            }

            // 3. IPTV Providers List (Cloud Synced)
            if (show(SettingsCategory.PROVIDERS)) {
                item(key = "settings_providers_hdr") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ספקי ה-IPTV שלך (מסונכרן בענן)",
                            style = MaterialTheme.typography.titleLarge,
                            color = PlatinumText
                        )
                        Button(
                            onClick = onAddProvider,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .testTag("settings_add_provider_button")
                                .height(44.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("הוסף ספק")
                        }
                    }
                }

                items(playlists, key = { "pl_row_${it.id}" }) { pl ->
                    val isSelected = pl.id == activePlaylist?.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .luminaInteractive(
                                shape = RoundedCornerShape(14.dp),
                                tvScale = 1.02f,
                                unfocusedBorderColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    ObsidianGlassBorder
                                },
                                onClick = { onSelectProvider(pl) }
                            )
                            .background(ObsidianSurface)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.Tv,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else SlateMutedText,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pl.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = PlatinumText
                            )
                            val typeLabel = when (pl.playlistType) {
                                PlaylistType.XTREAM -> "Xtream Codes • ${pl.username}"
                                PlaylistType.M3U_URL -> "M3U URL"
                                PlaylistType.M3U_LOCAL -> "קובץ M3U מקומי"
                            }
                            Text(
                                text = typeLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMutedText
                            )
                        }
                        IconButton(
                            onClick = { onEditProvider(pl) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "ערוך ספק", tint = SlateMutedText)
                        }
                        IconButton(
                            onClick = { confirmDelete = pl },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "מחק ספק", tint = LiveCrimson)
                        }
                    }
                }
            }

            // 4. Google Cloud Account Card
            if (show(SettingsCategory.ACCOUNT)) {
                item(key = "settings_account") {
                    SettingsSectionCard(
                        title = "חשבון Google וסנכרון ענן",
                        subtitle = "הספקים, המועדפים והיסטוריית הצפייה נשמרים ומסונכרנים בין הטלפון ל-Android TV"
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianSurfaceElevated)
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudDone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userDisplayName.ifBlank { "משתמש Google" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText
                                )
                                if (userEmail.isNotBlank()) {
                                    Text(
                                        text = userEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateMutedText
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { confirmSignOut = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                tint = LiveCrimson
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("התנתק מחשבון Google", color = LiveCrimson)
                        }
                    }
                }
            }
        }
    }
}

/** Groups of settings shown as a side menu on TV. */
enum class SettingsCategory(val labelHe: String, val titleHe: String, val icon: ImageVector) {
    PROVIDERS("ספקים", "ספקי IPTV", Icons.Filled.LiveTv),
    CATALOG("ערוצים וסנכרון", "ערוצים, קטגוריות וסנכרון", Icons.Filled.Tune),
    PLAYER("נגן וכתוביות", "נגן, שמע וכתוביות", Icons.Filled.ClosedCaption),
    EPG("לוח שידורים", "לוח שידורים", Icons.Filled.Schedule),
    FOOTBALL("כדורגל", "כדורגל", Icons.Filled.SportsSoccer),
    GENERAL("תצוגה ועדכונים", "תצוגה ועדכונים", Icons.Filled.Tv),
    ACCOUNT("חשבון", "חשבון Google", Icons.Filled.CloudDone);

    companion object {
        fun fromName(name: String): SettingsCategory =
            entries.firstOrNull { it.name == name } ?: PROVIDERS
    }
}

/** Phones show every section; TV shows only the sections of the chosen category. */
internal fun settingsSectionVisible(
    section: SettingsCategory,
    isTv: Boolean,
    selected: SettingsCategory
): Boolean = !isTv || section == selected

@Composable
private fun SettingsCategoryNav(
    selected: SettingsCategory,
    onSelect: (SettingsCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(ObsidianSurface)
            .padding(horizontal = 14.dp, vertical = 16.dp)
            .testTag("settings_category_nav"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "הגדרות",
            style = MaterialTheme.typography.headlineSmall,
            color = PlatinumText,
            modifier = Modifier.padding(start = 6.dp, bottom = 10.dp)
        )
        SettingsCategory.entries.forEach { category ->
            val isSelected = category == selected
            var focused by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("settings_category_${category.name.lowercase()}")
                    .onFocusChanged { focused = it.hasFocus }
                    .luminaInteractive(
                        shape = RoundedCornerShape(14.dp),
                        tvScale = 1f,
                        onClick = { onSelect(category) }
                    )
                    .background(if (isSelected) ElectricSapphireContainer else Color.Transparent)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = category.icon,
                    contentDescription = null,
                    tint = when {
                        isSelected -> ElectricSapphireBright
                        focused -> PlatinumText
                        else -> SlateMutedText
                    },
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = category.labelHe,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isSelected || focused) PlatinumText else SlateMutedText,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(ObsidianSurface)
            .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = PlatinumText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SlateMutedText
            )
        }
        content()
    }
}

/** Usage line under the Highlightly key field, in plain Hebrew. */
internal fun highlightlyUsageText(hasKey: Boolean, usage: HighlightlyUsage): String = when {
    !hasKey -> "בלי מפתח: ליגת העל תציג משחקים ותוצאות סיום בלבד"
    usage.status == HighlightlyUsage.Status.INVALID_KEY -> "המפתח לא התקבל. כדאי לבדוק שהועתק במלואו"
    usage.status == HighlightlyUsage.Status.EXHAUSTED -> "נגמרו הבקשות להיום. מחר המכסה מתחדשת"
    usage.remaining != null && usage.limit != null -> "נשארו היום ${usage.remaining} מתוך ${usage.limit} בקשות"
    usage.remaining != null -> "נשארו היום ${usage.remaining} בקשות"
    else -> "המפתח שמור. המונה יופיע אחרי הפתיחה הראשונה של מסך הסטטיסטיקה"
}

@Composable
private fun HighlightlyKeySection(
    savedKey: String,
    usage: HighlightlyUsage,
    onSave: (String) -> Unit
) {
    var input by remember(savedKey) { mutableStateOf(savedKey) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianSurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "נתונים חיים לליגת העל",
            style = MaterialTheme.typography.titleSmall,
            color = PlatinumText
        )
        Text(
            text = "סטטיסטיקה, אירועים והרכבים מ־Highlightly. מפתח חינמי (100 בקשות ביום) נשמר בחשבון שלך ועובר אוטומטית לכל מכשיר שמחובר אליו.",
            style = MaterialTheme.typography.labelSmall,
            color = SlateMutedText
        )
        OutlinedTextField(
            value = input,
            onValueChange = { input = it.trim() },
            label = { Text("מפתח Highlightly") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("highlightly_key_input")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = highlightlyUsageText(savedKey.isNotBlank(), usage),
                style = MaterialTheme.typography.labelSmall,
                color = if (usage.status == HighlightlyUsage.Status.INVALID_KEY ||
                    usage.status == HighlightlyUsage.Status.EXHAUSTED
                ) LiveCrimson else SlateMutedText,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { onSave(input) },
                enabled = input != savedKey,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("save_highlightly_key_button")
            ) {
                Text(if (input.isBlank() && savedKey.isNotBlank()) "מחק" else "שמור")
            }
        }
    }
}

@Composable
private fun EpgKeywordsSection(savedKeywords: String, onSave: (String) -> Unit) {
    var input by remember(savedKeywords) { mutableStateOf(savedKeywords) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianSurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "התראה לפי מילים במדריך",
            style = MaterialTheme.typography.titleSmall,
            color = PlatinumText
        )
        Text(
            text = "תוכנית שהשם שלה כולל אחת המילים תקבל תזכורת לבד (עד 10 ביום, ערוצים מועדפים קודם). מפרידים בפסיק.",
            style = MaterialTheme.typography.labelSmall,
            color = SlateMutedText
        )
        OutlinedTextField(
            value = input,
            onValueChange = { input = it.take(300) },
            label = { Text("לדוגמה: ביתר, דרבי, גמר") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("epg_keywords_input")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            OutlinedButton(
                onClick = { onSave(input) },
                enabled = input.trim() != savedKeywords,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("save_epg_keywords_button")
            ) {
                Text(if (input.isBlank() && savedKeywords.isNotBlank()) "כבה" else "שמור")
            }
        }
    }
}

/** Subtitle of the background-sync card: when the catalog was last synced on this device. */
internal fun lastSyncLabel(lastSyncMs: Long): String =
    if (lastSyncMs > 0L) {
        "סנכרון אחרון: " + SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(lastSyncMs))
    } else {
        "עדיין לא בוצע סנכרון במכשיר הזה"
    }


/** Settings card that opens the saved list of recent errors, for sending to whoever fixes them. */
@Composable
private fun ErrorLogSettingsCard() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var report by remember { mutableStateOf<String?>(null) }
    SettingsSectionCard(
        title = "דוח תקלות",
        subtitle = "שגיאות אחרונות שהאפליקציה נתקלה בהן ושרדה. שימושי לשליחה כשמשהו לא עובד."
    ) {
        LuminaFilterPill(
            label = "הצג דוח תקלות",
            selected = false,
            onClick = { report = com.example.data.diagnostics.CrashLog.recentErrors(context) ?: "לא נרשמו תקלות." },
            testTag = "settings_error_log_open"
        )
    }
    report?.let { text ->
        com.example.ui.components.CrashReportDialog(
            title = "דוח תקלות",
            report = text,
            onDismiss = { report = null },
            onClear = {
                com.example.data.diagnostics.CrashLog.clearRecentErrors(context)
                report = null
            }
        )
    }
}

/** The provider's account status in Hebrew; [isProblem] when the account can't be watched. */
internal data class XtreamStatus(val label: String, val isProblem: Boolean)

/** Translates the status values Xtream servers send; anything else is shown as it came. */
internal fun xtreamStatus(raw: String): XtreamStatus = when (raw.trim().lowercase(Locale.ROOT)) {
    "active" -> XtreamStatus("פעיל", isProblem = false)
    "trial" -> XtreamStatus("ניסיון", isProblem = false)
    "expired" -> XtreamStatus("פג תוקף", isProblem = true)
    "banned" -> XtreamStatus("חסום", isProblem = true)
    "disabled" -> XtreamStatus("מושבת", isProblem = true)
    else -> XtreamStatus(raw, isProblem = false)
}
