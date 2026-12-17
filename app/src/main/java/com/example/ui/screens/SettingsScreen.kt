package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.example.BuildConfig
import com.example.data.BackupSummary
import com.example.data.EqualiserStore
import com.example.remote.DynamicLabsScreen
import com.example.ui.account.GoogleAccountSyncHelper
import com.example.ui.account.GoogleSignInOutcome
import coil.compose.AsyncImage
import java.io.File
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AurisSettings
import com.example.model.ArtworkTreatment
import com.example.model.EqProfile
import com.example.model.FolderSummary
import com.example.model.ListeningStats
import com.example.model.LyricsStyle
import com.example.remote.EclipseRemoteManager
import com.example.ui.design.GlassCircleButton
import com.example.ui.design.GlassPillButton
import com.example.ui.design.GlassSegments
import com.example.ui.design.NeonSlider
import com.example.ui.design.PillToggle
import com.example.ui.design.aurisGlass
import com.example.ui.design.softSurface
import com.example.ui.theme.AurisColors
import com.example.ui.theme.AurisFontStyle
import com.example.ui.theme.AurisPaletteTheme
import com.example.ui.theme.AurisType
import com.example.update.InAppUpdateState
import com.example.update.UpdateDownloadPhase
import kotlin.math.log10
import kotlin.math.pow

enum class SettingsDestination(val title: String) {
    Root("Settings"),
    ThemeAppearance("Theme & Appearance"),
    AudioPlayback("Audio & Playback"),
    AccountStats("Account & Stats"),
    LibraryPrivacy("Library & Privacy"),
    Labs("Labs"),
    UpdatesAbout("Updates & About"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AurisSettings,
    eqEnabled: Boolean,
    eqActiveProfile: EqProfile,
    listeningStats: ListeningStats = ListeningStats(),
    inAppUpdateState: InAppUpdateState = InAppUpdateState(),
    ytSignedIn: Boolean = false,
    ytAccountEmail: String? = null,
    ytSyncing: Boolean = false,
    ytSyncStatus: String? = null,
    onSignInYouTubeMusic: () -> Unit = {},
    onSyncYouTubeMusic: () -> Unit = {},
    onSignOutYouTubeMusic: () -> Unit = {},
    onRenameListener: (String) -> Unit = {},
    onOpenMemberCard: () -> Unit = {},
    onBack: () -> Unit,
    onOpenTheme: () -> Unit = {},
    onOpenEqualiser: () -> Unit,
    onOpenMusicFolders: () -> Unit,
    onOpenSpotifyBridge: () -> Unit,
    onOpenLabs: () -> Unit = {},
    onPickWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit,
    onToggleAutoMatchWallpaperTheme: (Boolean) -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenUpdateSheet: () -> Unit = {},
    onReplaySplash: () -> Unit = {},
    onUpdateSettings: ((AurisSettings) -> AurisSettings) -> Unit,
    onClearHistory: () -> Unit,
    onClearSearches: () -> Unit,
    audioCacheSizeBytes: Long = 0L,
    onClearAudioCache: () -> Unit = {},
    onRefreshAudioCacheSize: () -> Unit = {},
    onResetListeningStats: () -> Unit = {},
    downloadedTracksCount: Int = 0,
    downloadedTotalBytes: Long = 0L,
    onClearOfflineDownloads: () -> Unit = {},
    onExportBackup: (Uri, (Result<BackupSummary>) -> Unit) -> Unit = { _, _ -> },
    onRestoreBackup: (Uri, (Result<BackupSummary>) -> Unit) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val eclipseRemoteConfig by EclipseRemoteManager.config.collectAsState()
    var currentDestination by rememberSaveable { mutableStateOf(SettingsDestination.Root) }

    val navigateBack: () -> Unit = {
        if (currentDestination != SettingsDestination.Root) {
            currentDestination = SettingsDestination.Root
        } else {
            onBack()
        }
    }

    if (currentDestination != SettingsDestination.Labs) {
        BackHandler(onBack = navigateBack)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.BackgroundBrush),
    ) {
        AnimatedContent(
            targetState = currentDestination,
            transitionSpec = {
                val forward = targetState != SettingsDestination.Root
                (slideInHorizontally(tween(240)) { w -> if (forward) w / 4 else -w / 4 } + fadeIn(tween(200)))
                    .togetherWith(slideOutHorizontally(tween(220)) { w -> if (forward) -w / 5 else w / 5 } + fadeOut(tween(160)))
            },
            label = "settings_navigation",
        ) { destination ->
            if (destination == SettingsDestination.Labs) {
                DynamicLabsScreen(
                    onBack = { currentDestination = SettingsDestination.Root },
                )
            } else {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.navigationBars,
                    topBar = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            TopAppBar(
                                modifier = Modifier.statusBarsPadding(),
                                windowInsets = WindowInsets(0, 0, 0, 0),
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = Color.Transparent,
                                    titleContentColor = AurisColors.Ink,
                                    navigationIconContentColor = AurisColors.Ink,
                                ),
                                title = {
                                    Text(
                                        text = destination.title,
                                        style = AurisType.SectionEditorial.copy(
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                navigationIcon = {
                                    IconButton(
                                        onClick = navigateBack,
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("settings_top_back_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "Back",
                                        )
                                    }
                                },
                            )
                            HorizontalDivider(color = AurisColors.Hairline)
                        }
                    },
                ) { innerPadding ->
                    when (destination) {
                        SettingsDestination.Root -> SettingsRootMenu(
                            innerPadding = innerPadding,
                            settings = settings,
                            showGoogleSignIn = EclipseRemoteManager.isFeatureEnabled("google_sign_in_enabled", true),
                            showLabs = eclipseRemoteConfig.enabledModules.isNotEmpty(),
                            onUpdateSettings = onUpdateSettings,
                            onSelectCategory = { currentDestination = it },
                        )
                        SettingsDestination.ThemeAppearance -> SettingsAppearanceSubScreen(
                            innerPadding = innerPadding,
                            settings = settings,
                            onOpenTheme = onOpenTheme,
                            onPickWallpaper = onPickWallpaper,
                            onClearWallpaper = onClearWallpaper,
                            onToggleAutoMatchWallpaperTheme = onToggleAutoMatchWallpaperTheme,
                            onUpdateSettings = onUpdateSettings,
                        )
                    SettingsDestination.AudioPlayback -> SettingsAudioSubScreen(
                        innerPadding = innerPadding,
                        settings = settings,
                        eqEnabled = eqEnabled,
                        eqActiveProfile = eqActiveProfile,
                        audioCacheSizeBytes = audioCacheSizeBytes,
                        onRefreshAudioCacheSize = onRefreshAudioCacheSize,
                        onClearAudioCache = {
                            onClearAudioCache()
                            Toast.makeText(context, "Audio cache cleared", Toast.LENGTH_SHORT).show()
                        },
                        onOpenEqualiser = onOpenEqualiser,
                        onUpdateSettings = onUpdateSettings,
                        onOpenBatterySettings = {
                            runCatching {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(intent)
                            }
                        },
                    )
                    SettingsDestination.AccountStats -> SettingsAccountSubScreen(
                        innerPadding = innerPadding,
                        settings = settings,
                        stats = listeningStats,
                        ytSignedIn = ytSignedIn,
                        ytAccountEmail = ytAccountEmail,
                        ytSyncing = ytSyncing,
                        ytSyncStatus = ytSyncStatus,
                        onUpdateSettings = onUpdateSettings,
                        onSignInYouTubeMusic = onSignInYouTubeMusic,
                        onSyncYouTubeMusic = onSyncYouTubeMusic,
                        onSignOutYouTubeMusic = onSignOutYouTubeMusic,
                        onResetListeningStats = {
                            onResetListeningStats()
                            Toast.makeText(context, "Listening stats reset", Toast.LENGTH_SHORT).show()
                        },
                    )
                    SettingsDestination.LibraryPrivacy -> SettingsLibrarySubScreen(
                        innerPadding = innerPadding,
                        settings = settings,
                        downloadedTracksCount = downloadedTracksCount,
                        downloadedTotalBytes = downloadedTotalBytes,
                        onOpenSpotifyBridge = onOpenSpotifyBridge,
                        onOpenMusicFolders = onOpenMusicFolders,
                        onClearOfflineDownloads = onClearOfflineDownloads,
                        onExportBackup = onExportBackup,
                        onRestoreBackup = onRestoreBackup,
                        onClearHistory = {
                            onClearHistory()
                            Toast.makeText(context, "Listening history cleared", Toast.LENGTH_SHORT).show()
                        },
                        onClearSearches = {
                            onClearSearches()
                            Toast.makeText(context, "Recent searches cleared", Toast.LENGTH_SHORT).show()
                        },
                    )
                    SettingsDestination.UpdatesAbout -> SettingsUpdatesAboutSubScreen(
                        innerPadding = innerPadding,
                        settings = settings,
                        inAppUpdateState = inAppUpdateState,
                        onCheckUpdates = onCheckUpdates,
                        onOpenUpdateSheet = onOpenUpdateSheet,
                        onReplaySplash = onReplaySplash,
                        onUpdateSettings = onUpdateSettings,
                    )
                        SettingsDestination.Labs -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRootMenu(
    innerPadding: PaddingValues,
    settings: AurisSettings,
    showGoogleSignIn: Boolean,
    showLabs: Boolean,
    onUpdateSettings: ((AurisSettings) -> AurisSettings) -> Unit,
    onSelectCategory: (SettingsDestination) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .testTag("settings_list"),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showGoogleSignIn) {
            item(key = "google_account_root_card") {
                GoogleAccountRootCard(
                    settings = settings,
                    onUpdateSettings = onUpdateSettings,
                )
            }
        }
        item(key = "cat_audio") {
            SettingsCategoryCard(
                icon = Icons.Rounded.Equalizer,
                title = "Audio & Playback",
                subtitle = "Quality, cache, equalizer & Studio Voice DSP",
                onClick = { onSelectCategory(SettingsDestination.AudioPlayback) },
                testTag = "settings_category_audio",
            )
        }
        item(key = "cat_account") {
            SettingsCategoryCard(
                icon = Icons.Rounded.AccountCircle,
                title = "Account & Stats",
                subtitle = "Google account, YT Music sync & listening data",
                onClick = { onSelectCategory(SettingsDestination.AccountStats) },
                testTag = "settings_category_account",
            )
        }
        item(key = "cat_library") {
            SettingsCategoryCard(
                icon = Icons.Rounded.FolderOpen,
                title = "Library & Privacy",
                subtitle = "Link bridge, folders & history",
                onClick = { onSelectCategory(SettingsDestination.LibraryPrivacy) },
                testTag = "settings_category_library",
            )
        }
        if (showLabs) {
            item(key = "cat_labs") {
                SettingsCategoryCard(
                    icon = Icons.Rounded.Science,
                    title = "Labs",
                    subtitle = "Experimental Eclipse Core modules",
                    onClick = { onSelectCategory(SettingsDestination.Labs) },
                    testTag = "settings_labs_row",
                )
            }
        }
        item(key = "cat_updates_about") {
            SettingsCategoryCard(
                icon = Icons.Rounded.SystemUpdate,
                title = "Updates & About",
                subtitle = "Version v${BuildConfig.VERSION_NAME} & app info",
                onClick = { onSelectCategory(SettingsDestination.UpdatesAbout) },
                testTag = "settings_category_updates",
            )
        }
    }
}

@Composable
private fun GoogleAccountRootCard(
    settings: AurisSettings,
    onUpdateSettings: ((AurisSettings) -> AurisSettings) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK ||
        AurisColors.theme == AurisPaletteTheme.AMOLED_GHOST
    var isBusy by remember { mutableStateOf(false) }
    val runtimeSha1 = remember(context) { GoogleAccountSyncHelper.getRuntimeSigningSha1(context) }
    val sha1Preview = remember(runtimeSha1) { GoogleAccountSyncHelper.formatSha1Preview(runtimeSha1) }

    val accountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        isBusy = false
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedEmail = GoogleAccountSyncHelper.extractPickedAccountEmail(result.data)
            if (!pickedEmail.isNullOrBlank()) {
                val derivedName = GoogleAccountSyncHelper.deriveDisplayNameFromEmail(pickedEmail)
                onUpdateSettings {
                    it.copy(
                        googleEmail = pickedEmail,
                        googleDisplayName = derivedName,
                        googlePhotoUrl = "",
                    )
                }
                Toast.makeText(context, "Signed in as $pickedEmail", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val isSignedIn = settings.googleEmail.isNotBlank()
    val displayName = settings.googleDisplayName.ifBlank {
        if (isSignedIn) GoogleAccountSyncHelper.deriveDisplayNameFromEmail(settings.googleEmail) else ""
    }
    val initialChar = (displayName.firstOrNull() ?: settings.googleEmail.firstOrNull() ?: 'G').uppercaseChar()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .padding(16.dp)
            .testTag("settings_google_account_card"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (!isSignedIn) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(AurisColors.Accent.copy(alpha = 0.16f), CircleShape)
                        .border(1.dp, AurisColors.Accent.copy(alpha = 0.38f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        tint = AurisColors.Accent,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Google Account",
                        style = AurisType.TrackTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Sign in with your Google account",
                        style = AurisType.TrackSubtitle.copy(fontSize = 13.sp, color = AurisColors.InkSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            GlassPillButton(
                text = if (isBusy) "Signing in…" else "Continue with Google",
                leadingIcon = Icons.AutoMirrored.Rounded.Login,
                filled = true,
                onClick = {
                    if (isBusy) return@GlassPillButton
                    isBusy = true
                    scope.launch {
                        when (val outcome = GoogleAccountSyncHelper.signInWithCredentialManager(context)) {
                            is GoogleSignInOutcome.Success -> {
                                onUpdateSettings {
                                    it.copy(
                                        googleEmail = outcome.email,
                                        googleDisplayName = outcome.displayName,
                                        googlePhotoUrl = outcome.photoUrl,
                                    )
                                }
                                isBusy = false
                                Toast.makeText(context, "Signed in as ${outcome.email}", Toast.LENGTH_SHORT).show()
                            }
                            GoogleSignInOutcome.Cancelled -> {
                                isBusy = false
                            }
                            is GoogleSignInOutcome.FallbackRequired -> {
                                runCatching {
                                    accountPickerLauncher.launch(
                                        GoogleAccountSyncHelper.createNativeAccountPickerIntent(),
                                    )
                                }.onFailure {
                                    isBusy = false
                                }
                            }
                        }
                    }
                },
                testTag = "google_continue_button",
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(AurisColors.Accent.copy(alpha = 0.18f), CircleShape)
                        .border(1.dp, AurisColors.Accent.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initialChar.toString(),
                        style = AurisType.TrackTitle.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = AurisColors.Accent,
                        ),
                    )
                    if (settings.googlePhotoUrl.isNotBlank()) {
                        AsyncImage(
                            model = settings.googlePhotoUrl,
                            contentDescription = "Google profile picture",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = AurisType.TrackTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = settings.googleEmail,
                        style = AurisType.TrackSubtitle.copy(fontSize = 13.sp, color = AurisColors.InkSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(AurisColors.Accent.copy(alpha = 0.18f), CircleShape)
                        .border(1.dp, AurisColors.Accent.copy(alpha = 0.55f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "Signed in",
                        style = AurisType.TrackSubtitle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AurisColors.Accent,
                        ),
                        maxLines = 1,
                    )
                }
            }

            GlassPillButton(
                text = if (isBusy) "Signing out…" else "Sign Out",
                leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                filled = false,
                onClick = {
                    if (isBusy) return@GlassPillButton
                    isBusy = true
                    scope.launch {
                        GoogleAccountSyncHelper.clearCredentialState(context)
                        onUpdateSettings {
                            it.copy(
                                googleEmail = "",
                                googleDisplayName = "",
                                googlePhotoUrl = "",
                                ytMusicSyncEnabled = false,
                            )
                        }
                        isBusy = false
                        Toast.makeText(context, "Signed out of Google Account", Toast.LENGTH_SHORT).show()
                    }
                },
                testTag = "google_sign_out_button",
                modifier = Modifier.fillMaxWidth(),
            )
        }

        HorizontalDivider(color = AurisColors.Hairline)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "SHA-1: $sha1Preview",
                style = AurisType.MonoData.copy(
                    fontSize = 12.sp,
                    color = AurisColors.InkSecondary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            )
            Row(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("App SHA-1", runtimeSha1))
                        Toast.makeText(context, "App SHA-1 copied", Toast.LENGTH_SHORT).show()
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("copy_app_sha1_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    tint = AurisColors.Accent,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "Copy App SHA-1",
                    style = AurisType.TrackSubtitle.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AurisColors.Accent,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SettingsCategoryCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String? = null,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK ||
        AurisColors.theme == AurisPaletteTheme.AMOLED_GHOST
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .softSurface(shape = RoundedCornerShape(16.dp), elevated = isAmoled)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AurisColors.Accent.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                .border(1.dp, AurisColors.Accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AurisColors.Accent,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AurisType.TrackTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = AurisType.TrackSubtitle.copy(fontSize = 13.sp, color = AurisColors.InkSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = AurisColors.InkSecondary,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun SettingsAppearanceSubScreen(
    innerPadding: PaddingValues,
    settings: AurisSettings,
    onOpenTheme: () -> Unit,
    onPickWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit,
    onToggleAutoMatchWallpaperTheme: (Boolean) -> Unit,
    onUpdateSettings: ((AurisSettings) -> AurisSettings) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .testTag("settings_appearance_list"),
        contentPadding = PaddingValues(vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "theme_studio_group") {
            SettingsCardGroup(title = "THEME & WALLPAPERS") {
                SettingsNavRow(
                    title = "Theme & Wallpapers",
                    subtitle = "${AurisPaletteTheme.byId(settings.themeId).label} · Color swatches, presets & custom photo",
                    icon = Icons.Rounded.Palette,
                    onClick = onOpenTheme,
                    testTag = "settings_theme_row",
                )
            }
        }

        item(key = "theme_font_group") {
            SettingsCardGroup(title = "QUICK COLOR & TYPOGRAPHY") {
                ThemePickerRow(
                    selectedThemeId = settings.themeId,
                    onSelectTheme = { id -> onUpdateSettings { it.copy(themeId = id) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                FontStylePickerRow(
                    selectedFontId = settings.fontStyleId,
                    onSelectFont = { id -> onUpdateSettings { it.copy(fontStyleId = id) } },
                )
            }
        }

        item(key = "wallpaper_group") {
            SettingsCardGroup(title = "WALLPAPER") {
                CustomWallpaperRow(
                    wallpaperPath = settings.wallpaperPath,
                    wallpaperDim = settings.wallpaperDim,
                    autoMatchTheme = settings.autoMatchWallpaperTheme,
                    onPickWallpaper = onPickWallpaper,
                    onClearWallpaper = onClearWallpaper,
                    onToggleAutoMatchTheme = onToggleAutoMatchWallpaperTheme,
                    onDimChange = { dim -> onUpdateSettings { it.copy(wallpaperDim = dim) } },
                )
            }
        }

        item(key = "display_group") {
            SettingsCardGroup(title = "DISPLAY & VISUALS") {
                ArtworkTreatmentPickerRow(
                    selected = settings.artworkTreatment,
                    onSelect = { t -> onUpdateSettings { it.copy(artworkTreatment = t) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Text("Lyrics stage", style = AurisType.TrackTitle)
                    Spacer(Modifier.height(10.dp))
                    GlassSegments(
                        options = listOf("Verse", "Constellations", "Line"),
                        selectedIndex = settings.lyricsStyle.ordinal,
                        onSelect = { idx ->
                            onUpdateSettings { it.copy(lyricsStyle = LyricsStyle.entries[idx]) }
                        },
                    )
                }
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "Tactile surface depth",
                    subtitle = "Raised specular bevels and soft shadows on cards",
                    checked = settings.liquidGlass,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(liquidGlass = v) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "Haptics",
                    subtitle = "Tactile ticks on dials and playback controls",
                    checked = settings.hapticsEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(hapticsEnabled = v) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "Full screen",
                    subtitle = "Hide system status bar for an uninterrupted canvas",
                    checked = settings.fullScreen,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(fullScreen = v) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "App Open Animation",
                    subtitle = "Play smooth 3D launch splash on cold start",
                    checked = settings.splashAnimationEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(splashAnimationEnabled = v) } },
                )
            }
        }
    }
}

@Composable
private fun SettingsAudioSubScreen(
    innerPadding: PaddingValues,
    settings: AurisSettings,
    eqEnabled: Boolean,
    eqActiveProfile: EqProfile,
    audioCacheSizeBytes: Long,
    onRefreshAudioCacheSize: () -> Unit,
    onClearAudioCache: () -> Unit,
    onOpenEqualiser: () -> Unit,
    onUpdateSettings: ((AurisSettings) -> AurisSettings) -> Unit,
    onOpenBatterySettings: () -> Unit,
) {
    LaunchedEffect(Unit) {
        onRefreshAudioCacheSize()
    }

    val effectiveQuality = if (settings.dataSaver) "low" else settings.audioQuality
    val qualityOptions = listOf(
        "low" to "Low\n96 kbps",
        "balanced" to "Balanced\n160 kbps",
        "high" to "High\n320 kbps",
    )
    val cacheEnabled = EclipseRemoteManager.isFeatureEnabled("audio_cache_enabled", true)
    val cacheMb = audioCacheSizeBytes / (1024.0 * 1024.0)
    val cacheLabel = if (cacheEnabled) {
        "Audio Cache • ${"%.1f".format(cacheMb)} MB"
    } else {
        "Audio Cache • Off"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .testTag("settings_audio_list"),
        contentPadding = PaddingValues(top = 18.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "quality_cache_group") {
            SettingsCardGroup(title = "STREAMING QUALITY & CACHE") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column {
                        Text(text = "Audio Quality", style = AurisType.TrackTitle)
                        Text(
                            text = when (effectiveQuality) {
                                "low" -> "Low (96 kbps) · Saves mobile data"
                                "balanced" -> "Balanced (160 kbps) · Crisp everyday streaming"
                                else -> "High (320 kbps) · Best available clarity"
                            },
                            style = AurisType.TrackSubtitle,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        qualityOptions.forEach { (id, label) ->
                            val selected = effectiveQuality == id
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 52.dp)
                                    .testTag("audio_quality_$id")
                                    .clip(RoundedCornerShape(14.dp))
                                    .then(
                                        if (selected) {
                                            Modifier.background(AurisColors.Accent, RoundedCornerShape(14.dp))
                                        } else {
                                            Modifier
                                                .background(AurisColors.SurfaceElevated, RoundedCornerShape(14.dp))
                                                .border(0.75.dp, AurisColors.HairlineStrong, RoundedCornerShape(14.dp))
                                        },
                                    )
                                    .clickable {
                                        onUpdateSettings { s ->
                                            s.copy(
                                                audioQuality = id,
                                                dataSaver = if (id != "low") false else s.dataSaver,
                                            )
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = AurisType.TrackSubtitle.copy(
                                        fontSize = 12.sp,
                                        lineHeight = 15.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else AurisColors.Ink,
                                    ),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = AurisColors.Hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                    ) {
                        Text(
                            text = cacheLabel,
                            style = AurisType.TrackTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Smart 300 MB offline buffer for instant replay and fewer drops",
                            style = AurisType.TrackSubtitle,
                        )
                    }
                    GlassPillButton(
                        text = "Clear Cache",
                        filled = false,
                        onClick = onClearAudioCache,
                        testTag = "settings_clear_audio_cache_button",
                    )
                }
            }
        }

        item(key = "eq_dsp_group") {
            SettingsCardGroup(title = "EQUALIZER & STUDIO VOICE DSP") {
                SettingsNavRow(
                    title = "Parametric Equaliser",
                    subtitle = if (eqEnabled && !eqActiveProfile.isFlat) eqActiveProfile.name else "Off · True bypass",
                    icon = Icons.Rounded.Equalizer,
                    onClick = onOpenEqualiser,
                    testTag = "settings_eq_row",
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "Studio Voice & Audio Enhancer",
                    subtitle = "Vocal clarity presence, clean sub-bass & soft limiter",
                    checked = settings.studioAudioEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(studioAudioEnabled = v) } },
                )
                if (settings.studioAudioEnabled) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        StudioSliderRow(
                            label = "Vocal Clarity",
                            valueLabel = "+${"%.1f".format(settings.vocalClarityDb)} dB",
                            value = settings.vocalClarityDb,
                            range = 0f..6f,
                            useSecondaryAccent = false,
                            onValueChange = { v -> onUpdateSettings { it.copy(vocalClarityDb = v) } },
                        )
                        StudioSliderRow(
                            label = "Stereo Soundstage",
                            valueLabel = "${(settings.stereoWidth * 100).toInt()}%",
                            value = settings.stereoWidth,
                            range = 0f..1f,
                            useSecondaryAccent = false,
                            onValueChange = { v -> onUpdateSettings { it.copy(stereoWidth = v) } },
                        )
                        StudioSliderRow(
                            label = "Bass Presence",
                            valueLabel = "+${"%.1f".format(settings.bassDepthDb)} dB",
                            value = settings.bassDepthDb,
                            range = 0f..6f,
                            useSecondaryAccent = true,
                            onValueChange = { v -> onUpdateSettings { it.copy(bassDepthDb = v) } },
                        )
                    }
                }
                HorizontalDivider(color = AurisColors.Hairline)
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Volume Boost", style = AurisType.TrackTitle)
                        Text(
                            text = if (settings.volumeBoostDb <= 0.05f) {
                                "Off (0 dB)"
                            } else {
                                "+${"%.1f".format(settings.volumeBoostDb)} dB"
                            },
                            style = AurisType.MonoData.copy(color = AurisColors.Accent),
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Hardware loudness enhancer (0 to +6 dB) with safe limiter",
                        style = AurisType.TrackSubtitle,
                    )
                    Spacer(Modifier.height(4.dp))
                    NeonSlider(
                        value = settings.volumeBoostDb.coerceIn(0f, 6f),
                        onValueChange = { v -> onUpdateSettings { it.copy(volumeBoostDb = v.coerceIn(0f, 6f)) } },
                        valueRange = 0f..6f,
                        useSecondaryAccent = false,
                        tickCount = 12,
                    )
                }
            }
        }

        item(key = "playback_group") {
            SettingsCardGroup(title = "PLAYBACK & LYRICS") {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Crossfade", style = AurisType.TrackTitle)
                        Text(
                            text = if (settings.crossfadeSeconds == 0) "Off" else "${settings.crossfadeSeconds}s",
                            style = AurisType.MonoData.copy(color = AurisColors.Accent),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    NeonSlider(
                        value = settings.crossfadeSeconds.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(crossfadeSeconds = v.toInt()) } },
                        valueRange = 0f..12f,
                        useSecondaryAccent = false,
                        tickCount = 12,
                    )
                }
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "Data saver",
                    subtitle = "Prefer lighter 96 kbps audio streams on mobile data",
                    checked = settings.dataSaver,
                    onCheckedChange = { v ->
                        onUpdateSettings {
                            it.copy(
                                dataSaver = v,
                                audioQuality = if (v) "low" else it.audioQuality,
                            )
                        }
                    },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "Timed lyrics",
                    subtitle = "Fetch synced lyrics from LRCLIB, LyricsPlus, KuGou & YT Music",
                    checked = settings.timedLyricsEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(timedLyricsEnabled = v) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "Romanise lyrics",
                    subtitle = "Show Latin script beneath non-Latin verses",
                    checked = settings.romaniseLyrics,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(romaniseLyrics = v) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsToggleRow(
                    title = "Skip Non-Music Segments (SponsorBlock)",
                    subtitle = "Auto-skip intros, outros, and off-topic sections on YouTube tracks",
                    checked = settings.sponsorBlockEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(sponsorBlockEnabled = v) } },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsNavRow(
                    title = "Background playback protection",
                    subtitle = "Set Battery to 'No restrictions' so music never auto-stops",
                    icon = Icons.Rounded.BatteryChargingFull,
                    onClick = onOpenBatterySettings,
                    testTag = "settings_background_battery_row",
                )
            }
        }
    }
}

@Composable
private fun SettingsAccountSubScreen(
    innerPadding: PaddingValues,
    settings: AurisSettings,
    stats: ListeningStats,
    ytSignedIn: Boolean,
    ytAccountEmail: String?,
    ytSyncing: Boolean,
    ytSyncStatus: String?,
    onUpdateSettings: ((AurisSettings) -> AurisSettings) -> Unit,
    onSignInYouTubeMusic: () -> Unit,
    onSyncYouTubeMusic: () -> Unit,
    onSignOutYouTubeMusic: () -> Unit,
    onResetListeningStats: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmResetStats by remember { mutableStateOf(false) }
    var isGoogleBusy by remember { mutableStateOf(false) }

    val accountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        isGoogleBusy = false
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedEmail = GoogleAccountSyncHelper.extractPickedAccountEmail(result.data)
            if (!pickedEmail.isNullOrBlank()) {
                val derivedName = GoogleAccountSyncHelper.deriveDisplayNameFromEmail(pickedEmail)
                onUpdateSettings {
                    it.copy(
                        googleEmail = pickedEmail,
                        googleDisplayName = derivedName,
                        googlePhotoUrl = "",
                    )
                }
                Toast.makeText(context, "Signed in as $pickedEmail", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val isGoogleSignedIn = settings.googleEmail.isNotBlank()
    val googleName = settings.googleDisplayName.ifBlank {
        if (isGoogleSignedIn) GoogleAccountSyncHelper.deriveDisplayNameFromEmail(settings.googleEmail)
        else "Not signed in"
    }
    val initialChar = (googleName.firstOrNull() ?: settings.googleEmail.firstOrNull() ?: 'G').uppercaseChar()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .testTag("settings_account_list"),
        contentPadding = PaddingValues(top = 18.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "google_account_status_group") {
            SettingsCardGroup(title = "GOOGLE ACCOUNT") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(AurisColors.SurfaceElevated, CircleShape)
                                .border(1.dp, AurisColors.HairlineStrong, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = initialChar.toString(),
                                style = AurisType.TrackTitle.copy(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AurisColors.Accent,
                                ),
                            )
                            if (isGoogleSignedIn && settings.googlePhotoUrl.isNotBlank()) {
                                AsyncImage(
                                    model = settings.googlePhotoUrl,
                                    contentDescription = "Google account photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape),
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = googleName,
                                style = AurisType.TrackTitle.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (isGoogleSignedIn) settings.googleEmail else "Sign in from Settings or Profile",
                                style = AurisType.TrackSubtitle.copy(color = AurisColors.InkSecondary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (!isGoogleSignedIn) {
                        GlassPillButton(
                            text = if (isGoogleBusy) "Signing in…" else "Sign in with Google",
                            leadingIcon = Icons.AutoMirrored.Rounded.Login,
                            filled = true,
                            onClick = {
                                if (isGoogleBusy) return@GlassPillButton
                                isGoogleBusy = true
                                scope.launch {
                                    when (val outcome = GoogleAccountSyncHelper.signInWithCredentialManager(context)) {
                                        is GoogleSignInOutcome.Success -> {
                                            onUpdateSettings {
                                                it.copy(
                                                    googleEmail = outcome.email,
                                                    googleDisplayName = outcome.displayName,
                                                    googlePhotoUrl = outcome.photoUrl,
                                                )
                                            }
                                            isGoogleBusy = false
                                            Toast.makeText(context, "Signed in as ${outcome.email}", Toast.LENGTH_SHORT).show()
                                        }
                                        GoogleSignInOutcome.Cancelled -> {
                                            isGoogleBusy = false
                                        }
                                        is GoogleSignInOutcome.FallbackRequired -> {
                                            runCatching {
                                                accountPickerLauncher.launch(
                                                    GoogleAccountSyncHelper.createNativeAccountPickerIntent(),
                                                )
                                            }.onFailure {
                                                isGoogleBusy = false
                                            }
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        GlassPillButton(
                            text = if (isGoogleBusy) "Signing out…" else "Sign Out",
                            leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                            filled = false,
                            onClick = {
                                if (isGoogleBusy) return@GlassPillButton
                                isGoogleBusy = true
                                scope.launch {
                                    GoogleAccountSyncHelper.clearCredentialState(context)
                                    onUpdateSettings {
                                        it.copy(
                                            googleEmail = "",
                                            googleDisplayName = "",
                                            googlePhotoUrl = "",
                                            ytMusicSyncEnabled = false,
                                        )
                                    }
                                    onSignOutYouTubeMusic()
                                    isGoogleBusy = false
                                    Toast.makeText(context, "Signed out of Google Account", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        item(key = "yt_sync_compact_group") {
            val ytLinkedOrSynced = ytSignedIn || settings.ytMusicSyncEnabled
            if (isGoogleSignedIn) {
                SettingsCardGroup(title = "YOUTUBE MUSIC") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "YouTube Music",
                                    style = AurisType.TrackTitle.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (ytLinkedOrSynced) {
                                        "History & likes synced"
                                    } else {
                                        "Sync YouTube Music history & liked songs"
                                    },
                                    style = AurisType.TrackSubtitle.copy(color = AurisColors.InkSecondary),
                                )
                            }
                            PillToggle(
                                checked = ytLinkedOrSynced,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        if (ytSignedIn) {
                                            onUpdateSettings { it.copy(ytMusicSyncEnabled = true) }
                                            onSyncYouTubeMusic()
                                        } else {
                                            onSignInYouTubeMusic()
                                        }
                                    } else {
                                        onSignOutYouTubeMusic()
                                    }
                                },
                                testTag = "settings_yt_unified_toggle",
                            )
                        }

                        if (!ytSyncStatus.isNullOrBlank()) {
                            Text(
                                text = ytSyncStatus,
                                style = AurisType.MonoData.copy(
                                    color = if (ytLinkedOrSynced) AurisColors.Accent else AurisColors.InkSecondary,
                                ),
                            )
                        }

                        if (ytLinkedOrSynced) {
                            GlassPillButton(
                                text = if (ytSyncing) "Syncing…" else "Sync Now",
                                leadingIcon = Icons.Rounded.Sync,
                                filled = true,
                                onClick = { if (!ytSyncing) onSyncYouTubeMusic() },
                                testTag = "settings_yt_sync_button",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            } else {
                SettingsCardGroup(title = "YOUTUBE MUSIC") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "YouTube Music",
                                style = AurisType.TrackTitle.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = when {
                                    ytSignedIn && !ytAccountEmail.isNullOrBlank() -> "History & likes synced · $ytAccountEmail"
                                    ytSignedIn -> "History & likes synced"
                                    else -> "Sign in with Google above or link your browser session"
                                },
                                style = AurisType.TrackSubtitle.copy(color = AurisColors.InkSecondary),
                            )
                        }

                        if (!ytSyncStatus.isNullOrBlank()) {
                            Text(
                                text = ytSyncStatus,
                                style = AurisType.MonoData.copy(
                                    color = if (ytSignedIn) AurisColors.Accent else AurisColors.InkSecondary,
                                ),
                            )
                        }

                        if (ytSignedIn) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                GlassPillButton(
                                    text = if (ytSyncing) "Syncing…" else "Sync Now",
                                    leadingIcon = Icons.Rounded.Sync,
                                    filled = true,
                                    onClick = { if (!ytSyncing) onSyncYouTubeMusic() },
                                    testTag = "settings_yt_sync_button",
                                    modifier = Modifier.weight(1.25f),
                                )
                                GlassPillButton(
                                    text = "Disconnect",
                                    leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                                    filled = false,
                                    onClick = onSignOutYouTubeMusic,
                                    testTag = "settings_yt_signout_button",
                                    modifier = Modifier.weight(0.95f),
                                )
                            }
                        } else {
                            GlassPillButton(
                                text = "Open YouTube Music",
                                leadingIcon = Icons.Rounded.Sync,
                                filled = false,
                                onClick = onSignInYouTubeMusic,
                                testTag = "settings_yt_signin_button",
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }

        item(key = "reset_stats_group") {
            SettingsCardGroup(title = "LISTENING DATA") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Listening Stats",
                            style = AurisType.TrackTitle.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "${stats.totalPlays} plays recorded on this device. Your playlists and liked tracks are never touched.",
                            style = AurisType.TrackSubtitle.copy(color = AurisColors.InkSecondary),
                        )
                    }
                    GlassPillButton(
                        text = "Reset Listening Stats",
                        leadingIcon = Icons.Rounded.DeleteOutline,
                        filled = false,
                        onClick = { confirmResetStats = true },
                        testTag = "settings_reset_stats_button",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (confirmResetStats) {
        AlertDialog(
            onDismissRequest = { confirmResetStats = false },
            containerColor = AurisColors.SurfaceElevated,
            tonalElevation = 0.dp,
            titleContentColor = AurisColors.Ink,
            textContentColor = AurisColors.InkSecondary,
            title = {
                Text(
                    text = "Reset Listening Stats?",
                    style = AurisType.SectionEditorial.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            },
            text = {
                Text(
                    text = "This clears your play counts, Top Artists, and Top Tracks history. Your playlists, liked songs, and Google account stay safe.",
                    style = AurisType.TrackSubtitle.copy(
                        fontSize = 13.sp,
                        color = AurisColors.InkSecondary,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmResetStats = false
                        onResetListeningStats()
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("confirm_reset_stats_button"),
                ) {
                    Text(
                        text = "Reset",
                        style = AurisType.TrackTitle.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = AurisColors.Accent,
                        ),
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmResetStats = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(
                        text = "Cancel",
                        style = AurisType.TrackTitle.copy(
                            fontSize = 14.sp,
                            color = AurisColors.InkSecondary,
                        ),
                    )
                }
            },
        )
    }
}

@Composable
private fun SettingsLibrarySubScreen(
    innerPadding: PaddingValues,
    settings: AurisSettings,
    downloadedTracksCount: Int,
    downloadedTotalBytes: Long,
    onOpenSpotifyBridge: () -> Unit,
    onOpenMusicFolders: () -> Unit,
    onClearOfflineDownloads: () -> Unit,
    onExportBackup: (Uri, (Result<BackupSummary>) -> Unit) -> Unit,
    onRestoreBackup: (Uri, (Result<BackupSummary>) -> Unit) -> Unit,
    onClearHistory: () -> Unit,
    onClearSearches: () -> Unit,
) {
    val context = LocalContext.current
    var backupDialogTitle by remember { mutableStateOf<String?>(null) }
    var backupDialogMessage by remember { mutableStateOf<String?>(null) }
    var confirmClearDownloads by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        onExportBackup(uri) { result ->
            result.onSuccess { summary ->
                backupDialogTitle = "Backup Exported"
                backupDialogMessage = "Saved ${summary.playlistsCount} playlists, ${summary.favouritesCount} favourites, and your Theme & Audio preferences."
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    err.message ?: "Could not export backup file",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        onRestoreBackup(uri) { result ->
            result.onSuccess { summary ->
                backupDialogTitle = "Backup Restored"
                backupDialogMessage = "Merged ${summary.playlistsCount} playlists and ${summary.favouritesCount} favourites safely without erasing existing songs, plus restored your saved preferences."
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    err.message ?: "Selected file is not a valid Alya Beat backup",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val downloadsMb = downloadedTotalBytes / (1024.0 * 1024.0)
    val downloadsSummary = if (downloadedTracksCount == 0) {
        "No songs saved offline yet"
    } else {
        "$downloadedTracksCount ${if (downloadedTracksCount == 1) "song" else "songs"} • ${"%.1f".format(downloadsMb)} MB"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .testTag("settings_library_list"),
        contentPadding = PaddingValues(vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "library_sources_group") {
            SettingsCardGroup(title = "SOURCES & LOCAL FOLDERS") {
                SettingsNavRow(
                    title = "Music Link Bridge",
                    subtitle = if (settings.spotifyLinks.isEmpty()) {
                        "Import links from Spotify, YT Music, JioSaavn, Amazon & Gaana"
                    } else {
                        "${settings.spotifyLinks.size} connected ${if (settings.spotifyLinks.size == 1) "playlist" else "playlists"}"
                    },
                    icon = Icons.Rounded.Link,
                    onClick = onOpenSpotifyBridge,
                    testTag = "settings_spotify_bridge_row",
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsNavRow(
                    title = "Local music folders",
                    subtitle = "Choose which device folders appear in Library",
                    icon = Icons.Rounded.FolderOpen,
                    onClick = onOpenMusicFolders,
                )
            }
        }

        item(key = "backup_restore_group") {
            SettingsCardGroup(title = "BACKUP & RESTORE") {
                SettingsNavRow(
                    title = "Export Backup (JSON)",
                    subtitle = "Save your playlists, favourites, and Theme & Audio settings",
                    icon = Icons.Rounded.UploadFile,
                    onClick = { exportBackupLauncher.launch("AlyaBeat-Backup.json") },
                    testTag = "settings_export_backup_row",
                )
                HorizontalDivider(color = AurisColors.Hairline)
                SettingsNavRow(
                    title = "Restore Backup (JSON)",
                    subtitle = "Merge playlists, favourites, and settings from a backup file",
                    icon = Icons.Rounded.Restore,
                    onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                    testTag = "settings_restore_backup_row",
                )
            }
        }

        item(key = "offline_downloads_group") {
            SettingsCardGroup(title = "OFFLINE DOWNLOADS") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                    ) {
                        Text(
                            text = "Saved Offline Songs",
                            style = AurisType.TrackTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = downloadsSummary,
                            style = AurisType.TrackSubtitle,
                        )
                    }
                    GlassPillButton(
                        text = "Clear Offline Downloads",
                        leadingIcon = Icons.Rounded.Download,
                        filled = false,
                        onClick = {
                            if (downloadedTracksCount > 0) {
                                confirmClearDownloads = true
                            } else {
                                onClearOfflineDownloads()
                            }
                        },
                        testTag = "settings_clear_offline_downloads_button",
                    )
                }
            }
        }

        item(key = "privacy_group") {
            SettingsCardGroup(title = "PRIVACY & CACHE") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassPillButton(
                        text = "Clear History",
                        onClick = onClearHistory,
                        modifier = Modifier.weight(1f),
                    )
                    GlassPillButton(
                        text = "Clear Searches",
                        onClick = onClearSearches,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (confirmClearDownloads) {
        AlertDialog(
            onDismissRequest = { confirmClearDownloads = false },
            containerColor = AurisColors.SurfaceElevated,
            tonalElevation = 0.dp,
            titleContentColor = AurisColors.Ink,
            textContentColor = AurisColors.InkSecondary,
            title = {
                Text(
                    text = "Clear Offline Downloads?",
                    style = AurisType.SectionEditorial.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            },
            text = {
                Text(
                    text = "This removes all $downloadedTracksCount downloaded offline songs from device storage. Your playlists and liked tracks remain safe.",
                    style = AurisType.TrackSubtitle.copy(
                        fontSize = 13.sp,
                        color = AurisColors.InkSecondary,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearDownloads = false
                        onClearOfflineDownloads()
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("confirm_clear_offline_downloads_button"),
                ) {
                    Text(
                        text = "Clear",
                        style = AurisType.TrackTitle.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = AurisColors.Accent,
                        ),
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmClearDownloads = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(
                        text = "Cancel",
                        style = AurisType.TrackTitle.copy(
                            fontSize = 14.sp,
                            color = AurisColors.InkSecondary,
                        ),
                    )
                }
            },
        )
    }

    val dialogTitle = backupDialogTitle
    val dialogMessage = backupDialogMessage
    if (dialogTitle != null && dialogMessage != null) {
        AlertDialog(
            onDismissRequest = {
                backupDialogTitle = null
                backupDialogMessage = null
            },
            containerColor = AurisColors.SurfaceElevated,
            tonalElevation = 0.dp,
            titleContentColor = AurisColors.Ink,
            textContentColor = AurisColors.InkSecondary,
            title = {
                Text(
                    text = dialogTitle,
                    style = AurisType.SectionEditorial.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            },
            text = {
                Text(
                    text = dialogMessage,
                    style = AurisType.TrackSubtitle.copy(
                        fontSize = 13.sp,
                        color = AurisColors.InkSecondary,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        backupDialogTitle = null
                        backupDialogMessage = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(
                        text = "Done",
                        style = AurisType.TrackTitle.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = AurisColors.Accent,
                        ),
                    )
                }
            },
        )
    }
}

@Composable
private fun SettingsUpdatesAboutSubScreen(
    innerPadding: PaddingValues,
    settings: AurisSettings,
    inAppUpdateState: InAppUpdateState,
    onCheckUpdates: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
    onReplaySplash: () -> Unit,
    onUpdateSettings: ((AurisSettings) -> AurisSettings) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .testTag("settings_updates_list"),
        contentPadding = PaddingValues(top = 18.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "updates_group") {
            LiveUpdatesCard(
                updateState = inAppUpdateState,
                onCheckUpdates = onCheckUpdates,
                onOpenUpdateSheet = onOpenUpdateSheet,
            )
        }

        item(key = "launch_experience_group") {
            SettingsCardGroup(title = "LAUNCH EXPERIENCE") {
                SettingsToggleRow(
                    title = "App Open Animation",
                    subtitle = "Play multi-stage Frost-Sakura launch sequence on startup",
                    checked = settings.splashAnimationEnabled,
                    onCheckedChange = { enabled ->
                        onUpdateSettings { it.copy(splashAnimationEnabled = enabled) }
                    },
                )
                HorizontalDivider(color = AurisColors.Hairline)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Replay the 60fps Frost-Sakura launch animation anytime.",
                        style = AurisType.TrackSubtitle.copy(color = AurisColors.InkSecondary),
                    )
                    GlassPillButton(
                        text = "Preview Launch Animation",
                        leadingIcon = Icons.Rounded.AutoAwesome,
                        filled = true,
                        onClick = onReplaySplash,
                        testTag = "settings_preview_splash_button",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item(key = "about_group") {
            SettingsCardGroup(title = "ABOUT ALYA BEAT") {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Alya Beat • Version ${BuildConfig.VERSION_NAME}",
                        style = AurisType.TrackTitle.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Built by Rahul Debnath • @eclipse-lab-dev",
                        style = AurisType.CapsuleCaps.copy(color = AurisColors.Accent),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Clean multi-platform music player with Studio Voice DSP, smart audio caching, and verified GitHub APK updates.",
                        style = AurisType.TrackSubtitle.copy(color = AurisColors.InkSecondary),
                    )
                }
            }
        }
    }
}

@Composable
fun EqualiserScreen(
    enabled: Boolean,
    selectedId: String,
    activeProfile: EqProfile,
    tunings: List<EqProfile>,
    headphones: List<EqProfile>,
    imported: List<EqProfile>,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectProfile: (String) -> Unit,
    onImportText: (String, String) -> EqProfile?,
    onDeleteImported: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "AutoEq Profile"
        if (raw != null) {
            val result = onImportText(name, raw)
            if (result != null) {
                Toast.makeText(context, "Imported ${result.name}", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Unrecognised AutoEq / Wavelet file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val defaultFeatured = remember(headphones, search) {
        headphones.filter {
            it.brand.equals("Default", ignoreCase = true) && (
                search.isBlank() ||
                    it.name.contains(search, true) ||
                    (it.note?.contains(search, true) == true)
                )
        }
    }

    val filteredHeadphones = remember(headphones, search) {
        headphones.filter {
            !it.brand.equals("Default", ignoreCase = true) && (
                search.isBlank() ||
                    it.name.contains(search, true) ||
                    (it.brand?.contains(search, true) == true)
                )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding()
            .testTag("equaliser_list"),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "eq_header") {
            Column(modifier = Modifier.padding(top = 64.dp, start = 20.dp, end = 20.dp)) {
                Text(text = "PARAMETRIC BIQUAD DSP", style = AurisType.MicroCaps)
                Text(text = "Equaliser", style = AurisType.RoomScript)
            }
        }

        // Live Frequency Response Curve + Power Toggle
        item(key = "eq_curve") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .aurisGlass(RoundedCornerShape(22.dp))
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (enabled && !activeProfile.isFlat) activeProfile.name else "Bypassed (Flat)",
                            style = AurisType.SectionEditorial.copy(fontSize = 22.sp),
                        )
                        val headroom = if (enabled) activeProfile.peakBoostDb() else 0.0
                        Text(
                            text = if (enabled && !activeProfile.isFlat) {
                                "${activeProfile.filters.size} biquads · -${"%.1f".format(headroom)} dB headroom"
                            } else {
                                "Zero-cost bit-transparent bypass"
                            },
                            style = AurisType.MonoData,
                        )
                    }
                    PillToggle(
                        checked = enabled,
                        onCheckedChange = onToggleEnabled,
                        testTag = "eq_power_toggle",
                    )
                }

                Spacer(Modifier.height(16.dp))

                EqResponseGraph(
                    profile = if (enabled) activeProfile else com.example.model.EqTunings.FLAT,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp),
                )

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    listOf("20Hz", "500Hz", "2kHz", "20kHz").forEach { freq ->
                        Text(text = freq, style = AurisType.MonoData.copy(fontSize = 12.sp))
                    }
                }
            }
        }

        // Quick Actions: Reset to Default Featured + Import AutoEq / Wavelet
        item(key = "eq_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassPillButton(
                    text = "Default Featured",
                    filled = selectedId == EqualiserStore.DEFAULT_FEATURED_ID && enabled,
                    onClick = { onSelectProfile(EqualiserStore.DEFAULT_FEATURED_ID) },
                    testTag = "eq_default_featured_button",
                    modifier = Modifier.weight(1f),
                )
                GlassPillButton(
                    text = "Import (.txt)",
                    leadingIcon = Icons.Rounded.UploadFile,
                    onClick = { importLauncher.launch(arrayOf("text/plain", "*/*")) },
                    testTag = "eq_import_button",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Imported Profiles
        if (imported.isNotEmpty()) {
            item(key = "eq_imported_header") {
                EditorialSectionHeader(title = "Imported", strapline = "YOUR FILES")
            }
            items(imported, key = { it.id }) { profile ->
                EqProfileRow(
                    profile = profile,
                    selected = profile.id == selectedId && enabled,
                    onClick = { onSelectProfile(profile.id) },
                    onDelete = { onDeleteImported(profile.id) },
                )
            }
        }

        // Acoustic Tunings (7 presets)
        item(key = "eq_tunings_header") {
            EditorialSectionHeader(title = "Tunings", strapline = "CURATED STUDIO CURVES")
        }
        items(tunings, key = { it.id }) { profile ->
            EqProfileRow(
                profile = profile,
                selected = if (profile.isFlat) !enabled else (profile.id == selectedId && enabled),
                onClick = { onSelectProfile(profile.id) },
            )
        }

        // Default Featured Headphones & Devices (pinned BEFORE Apple & other brands!)
        if (defaultFeatured.isNotEmpty()) {
            item(key = "eq_default_featured_header") {
                EditorialSectionHeader(
                    title = "Default Featured",
                    strapline = "RECOMMENDED FOR ANY HEADPHONES · BEFORE BRAND LIST",
                )
            }
            items(defaultFeatured, key = { it.id }) { profile ->
                EqProfileRow(
                    profile = profile,
                    selected = profile.id == selectedId && enabled,
                    featured = true,
                    onClick = { onSelectProfile(profile.id) },
                )
            }
        }

        // Brand AutoEq Headphones (Apple, Sony, Sennheiser, etc.) + Filter Search
        item(key = "eq_hp_header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EditorialSectionHeader(
                    title = "Headphones",
                    strapline = "APPLE, SONY, SENNHEISER & AUTOEQ · ${filteredHeadphones.size}",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(48.dp)
                        .aurisGlass(CircleShape)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = AurisColors.InkSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (search.isEmpty()) {
                            Text("Filter Default, Apple, Sony, Sennheiser…", style = AurisType.TrackSubtitle)
                        }
                        BasicTextField(
                            value = search,
                            onValueChange = { search = it },
                            singleLine = true,
                            textStyle = AurisType.TrackTitle,
                            cursorBrush = SolidColor(AurisColors.Ink),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
        items(filteredHeadphones, key = { it.id }) { profile ->
            EqProfileRow(
                profile = profile,
                selected = profile.id == selectedId && enabled,
                onClick = { onSelectProfile(profile.id) },
            )
        }

        item(key = "eq_bottom_spacer") {
            Spacer(Modifier.height(120.dp))
        }
    }
}

@Composable
private fun EqResponseGraph(profile: EqProfile, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val midY = h / 2f
        val maxDb = 12.0

        // Hairline grid (-6, 0, +6 dB)
        listOf(-6.0, 0.0, 6.0).forEach { db ->
            val y = (midY - (db / maxDb) * (h * 0.44)).toFloat()
            drawLine(
                color = if (db == 0.0) AurisColors.HairlineStrong else AurisColors.Hairline,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1f,
            )
        }

        val samples = 120
        val logMin = log10(20.0)
        val logMax = log10(20000.0)
        val linePath = Path()
        val fillPath = Path()

        for (i in 0..samples) {
            val frac = i.toFloat() / samples
            val freq = 10.0.pow(logMin + (logMax - logMin) * frac)
            val db = profile.responseDb(freq).coerceIn(-maxDb, maxDb)
            val x = frac * w
            val y = (midY - (db / maxDb) * (h * 0.44)).toFloat()
            if (i == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, midY)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, midY)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(AurisColors.Accent.copy(alpha = 0.28f), AurisColors.Accent.copy(alpha = 0.03f))),
        )
        drawPath(
            path = linePath,
            color = AurisColors.Accent,
            style = Stroke(width = 2.6f, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun EqProfileRow(
    profile: EqProfile,
    selected: Boolean,
    featured: Boolean = false,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(16.dp))
            .then(
                when {
                    selected -> Modifier
                        .background(AurisColors.Accent.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                        .border(1.dp, AurisColors.Accent.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                    featured -> Modifier
                        .background(AurisColors.SurfaceElevated, RoundedCornerShape(16.dp))
                        .border(0.75.dp, AurisColors.HairlineStrong, RoundedCornerShape(16.dp))
                    else -> Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            val title = if (!profile.brand.isNullOrBlank()) "${profile.brand} · ${profile.name}" else profile.name
            Text(
                text = title,
                style = AurisType.TrackTitle.copy(
                    color = if (selected) AurisColors.Accent else AurisColors.Ink,
                ),
            )
            val sub = profile.note ?: profile.by?.let { "Measured by $it · ${profile.filters.size} bands" } ?: ""
            if (sub.isNotBlank()) {
                Text(text = sub, style = AurisType.TrackSubtitle)
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = AurisColors.Accent,
                modifier = Modifier.size(20.dp),
            )
        }
        if (onDelete != null) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete profile",
                    tint = AurisColors.InkTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun MusicFoldersScreen(
    folders: List<FolderSummary>,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onToggleFolder: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AurisColors.ScreenCanvas)
            .statusBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(top = 64.dp, start = 20.dp, end = 20.dp)) {
                Text(text = "LOCAL AUDIO", style = AurisType.MicroCaps)
                Text(text = "Folders", style = AurisType.RoomScript)
            }
        }
        if (!hasPermission) {
            item {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Allow audio library permission to choose local folders.", style = AurisType.EditorialBody)
                    GlassPillButton(text = "Allow Access", filled = true, onClick = onRequestPermission)
                }
            }
        } else if (folders.isEmpty()) {
            item {
                Text(
                    text = "No audio folders detected on this device.",
                    style = AurisType.EditorialBody,
                    modifier = Modifier.padding(20.dp),
                )
            }
        } else {
            items(folders, key = { it.path }) { folder ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .aurisGlass(RoundedCornerShape(16.dp))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(text = folder.displayName, style = AurisType.TrackTitle)
                        Text(
                            text = "${folder.path} · ${folder.trackCount} songs",
                            style = AurisType.TrackSubtitle,
                        )
                    }
                    PillToggle(
                        checked = folder.included,
                        onCheckedChange = { onToggleFolder(folder.path) },
                    )
                }
            }
        }
        item { Spacer(Modifier.height(120.dp)) }
    }
}

@Composable
private fun SettingsCardGroup(
    title: String,
    @Suppress("UNUSED_PARAMETER") pinkLead: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isAmoled = AurisColors.theme == AurisPaletteTheme.AMOLED_BLACK ||
        AurisColors.theme == AurisPaletteTheme.AMOLED_GHOST
    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Text(
            text = title,
            style = AurisType.MicroCaps,
            modifier = Modifier.padding(start = 6.dp, bottom = 10.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .softSurface(
                    shape = RoundedCornerShape(16.dp),
                    elevated = isAmoled,
                ),
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    useSecondaryAccent: Boolean = false,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = AurisType.TrackTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(text = subtitle, style = AurisType.TrackSubtitle)
        }
        PillToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
            useSecondaryAccent = useSecondaryAccent,
        )
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = AurisColors.Ink, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AurisType.TrackTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(text = subtitle, style = AurisType.TrackSubtitle)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = AurisColors.InkSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArtworkTreatmentPickerRow(
    selected: ArtworkTreatment,
    onSelect: (ArtworkTreatment) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column {
            Text(text = "Default artwork treatment", style = AurisType.TrackTitle)
            Text(
                text = if (selected == ArtworkTreatment.ORIGINAL) {
                    "Original · Stabilized crisp album covers (Recommended)"
                } else {
                    "${selected.label} · GPU-stabilized editorial filter"
                },
                style = AurisType.TrackSubtitle,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ArtworkTreatment.entries.forEach { t ->
                val isSelected = t == selected
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("artwork_treatment_${t.name.lowercase()}")
                        .clip(CircleShape)
                        .then(
                            if (isSelected) Modifier.background(AurisColors.Accent, CircleShape)
                            else Modifier
                                .background(AurisColors.SurfaceElevated, CircleShape)
                                .border(0.75.dp, AurisColors.HairlineStrong, CircleShape),
                        )
                        .clickable { onSelect(t) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = t.label,
                        style = AurisType.CapsuleCaps.copy(
                            fontSize = 12.sp,
                            letterSpacing = 0.6.sp,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else AurisColors.Ink,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemePickerRow(
    selectedThemeId: String,
    onSelectTheme: (String) -> Unit,
) {
    val active = AurisPaletteTheme.byId(selectedThemeId)
    val themes = AurisPaletteTheme.coreThemes

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text(
                text = "App Theme",
                style = AurisType.TrackTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${active.label} · ${active.tagline}",
                style = AurisType.TrackSubtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            themes.chunked(3).forEach { rowThemes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowThemes.forEach { entry ->
                        val isSelected = entry.id == active.id
                        val isAmoled = entry == AurisPaletteTheme.AMOLED_BLACK || entry == AurisPaletteTheme.AMOLED_GHOST
                        val isGhost = entry == AurisPaletteTheme.AMOLED_GHOST
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minWidth = 48.dp, minHeight = 72.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectTheme(entry.id) }
                                .padding(vertical = 6.dp, horizontal = 4.dp)
                                .testTag("theme_pill_${entry.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        brush = when {
                                            isGhost -> Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF121216)))
                                            isAmoled -> Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF0E0E12)))
                                            else -> Brush.verticalGradient(listOf(entry.palette.accent, entry.palette.canvasTop))
                                        },
                                        shape = CircleShape,
                                    )
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = when {
                                            isSelected -> Color.White
                                            isGhost -> Color(0xFF222228)
                                            else -> AurisColors.HairlineStrong
                                        },
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else if (isGhost) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color.White, CircleShape)
                                            .border(1.dp, Color(0xFF222228), CircleShape),
                                    )
                                } else if (isAmoled) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(entry.palette.accent, CircleShape),
                                    )
                                }
                            }
                            Text(
                                text = entry.label,
                                style = AurisType.TrackSubtitle.copy(
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) AurisColors.Ink else AurisColors.InkSecondary,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    repeat(3 - rowThemes.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun FontStylePickerRow(
    selectedFontId: String,
    onSelectFont: (String) -> Unit,
) {
    val active = AurisFontStyle.byId(selectedFontId)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column {
            Text(text = "Font Style", style = AurisType.TrackTitle)
            Text(text = active.tagline, style = AurisType.TrackSubtitle)
        }
        GlassSegments(
            options = AurisFontStyle.entries.map { it.label },
            selectedIndex = active.ordinal,
            onSelect = { idx -> onSelectFont(AurisFontStyle.entries[idx].id) },
        )
    }
}

@Composable
private fun StudioSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    useSecondaryAccent: Boolean = false,
    onValueChange: (Float) -> Unit,
) {
    val labelTint = if (useSecondaryAccent && AurisColors.IsGlowy) AurisColors.GlowSecondary else AurisColors.Accent
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = AurisType.TrackSubtitle.copy(color = AurisColors.Ink))
            Text(text = valueLabel, style = AurisType.MonoData.copy(color = labelTint))
        }
        NeonSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            useSecondaryAccent = useSecondaryAccent,
        )
    }
}

@Composable
private fun CustomWallpaperRow(
    wallpaperPath: String,
    wallpaperDim: Float,
    autoMatchTheme: Boolean,
    onPickWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit,
    onToggleAutoMatchTheme: (Boolean) -> Unit,
    onDimChange: (Float) -> Unit,
) {
    val file = remember(wallpaperPath) {
        if (wallpaperPath.isNotBlank()) File(wallpaperPath).takeIf { it.exists() } else null
    }
    val hasWallpaper = file != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text(text = "Custom App Wallpaper", style = AurisType.TrackTitle)
            Text(
                text = if (hasWallpaper) {
                    "Gallery wallpaper active · auto-adapts theme to photo"
                } else {
                    "Pick any photo from your phone gallery as Alya Beat app backdrop"
                },
                style = AurisType.TrackSubtitle,
            )
        }
        if (file != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, AurisColors.Accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
            ) {
                AsyncImage(
                    model = file,
                    contentDescription = "Selected custom wallpaper preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AurisColors.Void.copy(alpha = wallpaperDim)),
                )
                Text(
                    text = "LIVE PREVIEW · ${(wallpaperDim * 100).toInt()}% TINT",
                    style = AurisType.MicroCaps.copy(color = AurisColors.Ink),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GlassPillButton(
                text = if (hasWallpaper) "Change Photo" else "Choose Wallpaper",
                leadingIcon = Icons.Rounded.Wallpaper,
                filled = !hasWallpaper,
                onClick = onPickWallpaper,
                testTag = "settings_pick_wallpaper_button",
                modifier = Modifier.weight(1f),
            )
            if (hasWallpaper) {
                GlassPillButton(
                    text = "Remove",
                    onClick = onClearWallpaper,
                    testTag = "settings_remove_wallpaper_button",
                    modifier = Modifier.weight(0.75f),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(text = "Auto-match theme to wallpaper", style = AurisType.TrackSubtitle.copy(color = AurisColors.Ink))
                Text(
                    text = "Automatically switch theme when wallpaper changes",
                    style = AurisType.TrackSubtitle,
                )
            }
            PillToggle(
                checked = autoMatchTheme,
                onCheckedChange = onToggleAutoMatchTheme,
                testTag = "settings_auto_match_wallpaper_theme_toggle",
            )
        }
        if (hasWallpaper) {
            StudioSliderRow(
                label = "Wallpaper Tint & Dim",
                valueLabel = "${(wallpaperDim * 100).toInt()}%",
                value = wallpaperDim,
                range = 0.20f..0.85f,
                onValueChange = onDimChange,
            )
        }
    }
}

@Composable
private fun LiveUpdatesCard(
    updateState: InAppUpdateState,
    onCheckUpdates: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
) {
    val checking = updateState.phase == UpdateDownloadPhase.CHECKING
    val hasUpdate = updateState.availableUpdate != null
    val statusText = updateState.errorMessage ?: updateState.statusMessage
    val statusColor = when {
        updateState.errorMessage != null || updateState.phase == UpdateDownloadPhase.ERROR -> AurisColors.WarningAmber
        hasUpdate -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    SettingsCardGroup(title = "APP UPDATES") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(text = "Installed: v${BuildConfig.VERSION_NAME}", style = AurisType.TrackTitle.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = "Silent verified APK updates from @eclipse-lab-dev.",
                    style = AurisType.TrackSubtitle,
                )
            }

            if (!statusText.isNullOrBlank()) {
                Text(
                    text = statusText,
                    style = AurisType.MonoData.copy(color = statusColor),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassPillButton(
                    text = if (checking) "Checking…" else "Check for Updates",
                    leadingIcon = Icons.Rounded.Refresh,
                    filled = !hasUpdate,
                    onClick = { if (!checking) onCheckUpdates() },
                    testTag = "settings_check_updates_button",
                    modifier = Modifier.weight(1f),
                )
                if (hasUpdate) {
                    val ver = updateState.availableUpdate?.latestVersion.orEmpty()
                    GlassPillButton(
                        text = "Update v$ver",
                        filled = true,
                        onClick = onOpenUpdateSheet,
                        testTag = "settings_update_now_button",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}





