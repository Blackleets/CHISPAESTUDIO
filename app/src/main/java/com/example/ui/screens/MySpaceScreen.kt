package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Redeem
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChispaNotifications
import com.example.model.ContinueWatchingEntry
import com.example.model.MicroDrama
import com.example.model.Series
import com.example.ui.components.ChispaStatusBadge
import com.example.ui.components.SeriesPosterImage
import com.example.ui.components.TestAdBanner
import com.example.ui.components.formatDuration
import com.example.ui.components.formatPriceEur
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ChispaRed
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceElevated
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.VipGold
import com.example.ui.theme.VipGoldDark
import com.example.viewmodel.ChispaUiState

@Composable
fun MySpaceScreen(
    uiState: ChispaUiState,
    onOpenAuthClick: () -> Unit,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onOpenSeries: (Series) -> Unit,
    onContinueEpisode: (ContinueWatchingEntry) -> Unit,
    onToggleMicroDramaFavorite: (String) -> Unit = {},
    onToggleMicroDramaBookmark: (String) -> Unit = {},
    onOpenMicroDrama: (MicroDrama) -> Unit = {},
    onOpenPlans: () -> Unit,
    onOpenCheckIn: () -> Unit = {},
    onOpenPrivacy: () -> Unit,
    onOpenAdmin: () -> Unit,
    onRestorePurchases: () -> Unit = {},
    onDeleteAccountClick: () -> Unit = {},
    onToggleNotifications: (Boolean) -> Unit = {},
    onBannerDisplayed: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isSignedIn = uiState.currentUserId != null
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var hasNotificationPermission by remember {
        mutableStateOf(ChispaNotifications.hasNotificationPermission(context))
    }
    var permissionDeniedExplicitly by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        permissionDeniedExplicitly = !granted
        if (granted) {
            onToggleNotifications(true)
        } else {
            onToggleNotifications(false)
        }
    }

    val sectionWidthModifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 760.dp)

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("mi_espacio_screen")
    ) {
        // Account & Sync Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = NoirSurface),
                border = BorderStroke(1.dp, if (isSignedIn) EmeraldSuccess.copy(alpha = 0.45f) else NoirBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val photoUrl = uiState.currentUserPhotoUrl ?: uiState.userProfile?.avatarUrl
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (isSignedIn && !photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = photoUrl,
                                    contentDescription = stringResource(R.string.myspace_avatar_cd),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .testTag("profile_avatar_image")
                                )
                            } else {
                                Icon(
                                    imageVector = if (isSignedIn) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                    contentDescription = null,
                                    tint = if (isSignedIn) EmeraldSuccess else VipGold
                                )
                            }
                            Text(
                                text = if (isSignedIn) {
                                    stringResource(R.string.myspace_account_synced)
                                } else {
                                    stringResource(R.string.myspace_local_mode)
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = CrispWhite
                            )
                        }
                        if (uiState.hasActivePremiumSubscription) {
                            ChispaStatusBadge(stringResource(R.string.myspace_vip_active), VipGoldDark, VipGold)
                        } else if (uiState.hasPendingPaymentVerification) {
                            ChispaStatusBadge(stringResource(R.string.myspace_vip_pending), VipGoldDark, AmberWarning)
                        }
                    }

                    if (uiState.isAccountBlocked) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CrimsonError.copy(alpha = 0.18f)),
                            border = BorderStroke(1.dp, CrimsonError),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_blocked_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Block, contentDescription = null, tint = CrimsonError)
                                Text(
                                    text = stringResource(R.string.myspace_account_blocked),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CrispWhite
                                )
                            }
                        }
                    }

                    if (isSignedIn) {
                        Text(
                            text = "${uiState.currentUserName ?: stringResource(R.string.myspace_user_fallback)} · ${uiState.currentUserEmail ?: ""}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = SilverMuted
                        )
                        Text(
                            text = stringResource(R.string.myspace_cloud_sync_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverMuted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = onSignOutClick,
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.myspace_sign_out))
                            }
                            if (uiState.isAdmin) {
                                Button(
                                    onClick = onOpenAdmin,
                                    colors = ButtonDefaults.buttonColors(containerColor = VipGold, contentColor = NoirSurface),
                                    modifier = Modifier.testTag("open_admin_panel_button")
                                ) {
                                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.myspace_admin_panel), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.myspace_guest_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverMuted
                        )
                        Button(
                            onClick = onOpenAuthClick,
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_auth_screen_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.myspace_sign_in_or_register), fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onSignInClick,
                            enabled = !uiState.isAuthBusy,
                            border = BorderStroke(1.dp, NoirBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (uiState.isAuthBusy) {
                                CircularProgressIndicator(color = CrispWhite, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Text(stringResource(R.string.myspace_google_quick_access), color = CrispWhite, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (!uiState.authMessage.isNullOrBlank()) {
                        Text(
                            text = uiState.authMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = VipGold
                        )
                    }
                }
            }
        }

        // Cartera de Chispas & Check-in diario
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                border = BorderStroke(1.dp, VipGold.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .testTag("myspace_wallet_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = VipGold)
                            Column {
                                Text(
                                    text = stringResource(R.string.myspace_wallet_balance, uiState.effectiveCoinBalance),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = CrispWhite,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = stringResource(
                                        R.string.myspace_wallet_streak,
                                        uiState.effectiveCheckInStreak,
                                        uiState.rewardedAdsRemainingToday
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverMuted
                                )
                            }
                        }
                        if (uiState.canClaimDailyCheckIn) {
                            ChispaStatusBadge(stringResource(R.string.myspace_available_today), VipGoldDark, VipGold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenCheckIn,
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaRed),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_checkin_button")
                        ) {
                            Icon(Icons.Filled.Redeem, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (uiState.canClaimDailyCheckIn) {
                                    stringResource(R.string.checkin_title)
                                } else {
                                    stringResource(R.string.myspace_view_streak)
                                },
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenPlans,
                            border = BorderStroke(1.dp, VipGold.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("wallet_recharge_button")
                        ) {
                            Text(stringResource(R.string.myspace_recharge_chispas), color = VipGold, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Continuar viendo
        item {
            Text(
                text = stringResource(R.string.myspace_continue_watching, uiState.continueWatching.size),
                style = MaterialTheme.typography.titleLarge,
                color = CrispWhite,
                modifier = sectionWidthModifier
            )
        }
        if (uiState.continueWatching.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                    border = BorderStroke(1.dp, NoirBorder),
                    modifier = sectionWidthModifier
                ) {
                    Text(
                        text = stringResource(R.string.myspace_continue_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = sectionWidthModifier) {
                    items(uiState.continueWatching, key = { it.progress.episodeId }) { entry ->
                        val pct = (entry.progress.progressSeconds.toFloat() / entry.episode.durationSeconds.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = NoirSurface),
                            border = BorderStroke(1.dp, NoirBorder),
                            modifier = Modifier
                                .width(220.dp)
                                .clickable { onContinueEpisode(entry) }
                                .testTag("continue_card_${entry.episode.id}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    SeriesPosterImage(
                                        series = entry.series,
                                        modifier = Modifier
                                            .width(48.dp)
                                            .aspectRatio(9f / 16f)
                                            .clip(MaterialTheme.shapes.small)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.series.title, style = MaterialTheme.typography.titleMedium, color = CrispWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("Ep. ${entry.episode.episodeNumber} · ${entry.episode.title}", style = MaterialTheme.typography.bodyMedium, color = SilverMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${formatDuration(entry.progress.progressSeconds.toInt())} / ${formatDuration(entry.episode.durationSeconds.toInt())}", style = MaterialTheme.typography.labelSmall, color = VipGold)
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { pct },
                                    color = ChispaRed,
                                    trackColor = NoirBorder,
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Mi Lista (Series + MicroDramas guardados)
        val myListMicroDramas = uiState.myListMicroDramas
        val totalMyList = uiState.myListSeries.size + myListMicroDramas.size
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = sectionWidthModifier.testTag("myspace_mylist_section")
            ) {
                Icon(Icons.Filled.BookmarkAdded, contentDescription = null, tint = VipGold)
                Text(stringResource(R.string.myspace_mylist_title, totalMyList), style = MaterialTheme.typography.titleLarge, color = CrispWhite)
            }
        }
        if (totalMyList == 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                    border = BorderStroke(1.dp, NoirBorder),
                    modifier = sectionWidthModifier
                ) {
                    Text(
                        text = stringResource(R.string.myspace_mylist_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            if (uiState.myListSeries.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = sectionWidthModifier) {
                        items(uiState.myListSeries, key = { it.id }) { series ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = NoirSurface),
                                border = BorderStroke(1.dp, NoirBorder),
                                modifier = Modifier
                                    .width(136.dp)
                                    .clickable { onOpenSeries(series) }
                                    .testTag("mylist_card_${series.id}")
                            ) {
                                Column {
                                    SeriesPosterImage(
                                        series = series,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(9f / 16f)
                                    )
                                    Text(
                                        text = series.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CrispWhite,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (myListMicroDramas.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = sectionWidthModifier) {
                        items(myListMicroDramas, key = { "mylist_md_${it.id}" }) { drama ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = NoirSurface),
                                border = BorderStroke(1.dp, VipGold.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .width(184.dp)
                                    .clickable { onOpenMicroDrama(drama) }
                                    .testTag("mylist_microdrama_card_${drama.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ChispaStatusBadge(drama.effectiveCategory, NoirSurfaceElevated, VipGold)
                                        androidx.compose.material3.IconButton(
                                            onClick = { onToggleMicroDramaBookmark(drama.id) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("mylist_remove_microdrama_${drama.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.BookmarkAdded,
                                                contentDescription = stringResource(R.string.myspace_remove_from_mylist_cd),
                                                tint = VipGold
                                            )
                                        }
                                    }
                                    Text(
                                        text = drama.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CrispWhite,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatDuration(drama.effectiveDurationSeconds.toInt()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Favoritos (Me gusta + MicroDramas favoritos)
        val favoriteMicroDramas = uiState.microDramas.filter { it.favorite }
        val totalFavorites = uiState.likedSeries.size + favoriteMicroDramas.size
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = sectionWidthModifier.testTag("myspace_favorites_section")
            ) {
                Icon(Icons.Filled.Favorite, contentDescription = null, tint = ChispaRed)
                Text(stringResource(R.string.myspace_favorites_title, totalFavorites), style = MaterialTheme.typography.titleLarge, color = CrispWhite)
            }
        }
        if (totalFavorites == 0) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                    border = BorderStroke(1.dp, NoirBorder),
                    modifier = sectionWidthModifier
                ) {
                    Text(
                        text = stringResource(R.string.myspace_favorites_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            if (uiState.likedSeries.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = sectionWidthModifier) {
                        items(uiState.likedSeries, key = { "fav_${it.id}" }) { series ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = NoirSurface),
                                border = BorderStroke(1.dp, NoirBorder),
                                modifier = Modifier
                                    .width(136.dp)
                                    .clickable { onOpenSeries(series) }
                                    .testTag("favorite_card_${series.id}")
                            ) {
                                Column {
                                    SeriesPosterImage(
                                        series = series,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(9f / 16f)
                                    )
                                    Text(
                                        text = series.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CrispWhite,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (favoriteMicroDramas.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = sectionWidthModifier) {
                        items(favoriteMicroDramas, key = { "fav_md_${it.id}" }) { drama ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = NoirSurface),
                                border = BorderStroke(1.dp, ChispaRed.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .width(184.dp)
                                    .clickable { onOpenMicroDrama(drama) }
                                    .testTag("favorite_microdrama_card_${drama.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ChispaStatusBadge(drama.effectiveCategory, NoirSurfaceElevated, VipGold)
                                        androidx.compose.material3.IconButton(
                                            onClick = { onToggleMicroDramaFavorite(drama.id) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Favorite,
                                                contentDescription = stringResource(R.string.myspace_remove_from_favorites_cd),
                                                tint = ChispaRed
                                            )
                                        }
                                    }
                                    Text(
                                        text = drama.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CrispWhite,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatDuration(drama.effectiveDurationSeconds.toInt()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Historial
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = sectionWidthModifier
            ) {
                Icon(Icons.Filled.History, contentDescription = null, tint = SilverMuted)
                Text(stringResource(R.string.myspace_history_title, uiState.watchHistory.size), style = MaterialTheme.typography.titleLarge, color = CrispWhite)
            }
        }
        if (uiState.watchHistory.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurfaceElevated),
                    border = BorderStroke(1.dp, NoirBorder),
                    modifier = sectionWidthModifier
                ) {
                    Text(
                        text = stringResource(R.string.myspace_history_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverMuted,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(uiState.watchHistory.take(10), key = { "${it.episodeId}_${it.watchedAt?.seconds ?: 0L}" }) { item ->
                val parentSeries = uiState.series.firstOrNull { it.id == item.seriesId }
                Card(
                    colors = CardDefaults.cardColors(containerColor = NoirSurface),
                    border = BorderStroke(1.dp, NoirBorder),
                    modifier = sectionWidthModifier
                        .clickable {
                            if (parentSeries != null) onOpenSeries(parentSeries)
                        }
                        .testTag("history_item_${item.episodeId}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.seriesTitle, style = MaterialTheme.typography.labelSmall, color = ChispaRed)
                            Text("Ep. ${item.episodeNumber} · ${item.episodeTitle}", style = MaterialTheme.typography.titleMedium, color = CrispWhite)
                        }
                        Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.myspace_watch_series_cd), tint = SilverMuted)
                    }
                }
            }
        }

        // Suscripción y Compras
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = sectionWidthModifier.testTag("myspace_purchases_section")
            ) {
                Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, tint = VipGold)
                Text(stringResource(R.string.myspace_subscriptions_title), style = MaterialTheme.typography.titleLarge, color = CrispWhite)
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = NoirSurface),
                border = BorderStroke(1.dp, NoirBorder),
                modifier = sectionWidthModifier
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val activeSub = uiState.subscriptions.firstOrNull { it.status == "active" }
                    Text(
                        text = if (activeSub != null) {
                            stringResource(R.string.myspace_plan_vip_active, activeSub.plan.uppercase())
                        } else {
                            stringResource(R.string.myspace_plan_free, uiState.rewardedAdsRemainingToday)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (activeSub != null) EmeraldSuccess else CrispWhite
                    )
                    if (uiState.verifiedPayments.isEmpty()) {
                        Text(
                            text = stringResource(R.string.myspace_no_verified_payments),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverMuted
                        )
                    } else {
                        uiState.verifiedPayments.take(5).forEach { pay ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${pay.itemType.uppercase()} · ${pay.itemId}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SilverMuted
                                )
                                Text(
                                    text = formatPriceEur(pay.amountCents),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VipGold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Notificaciones contextuales (opt-in explícito)
        item {
            val isNotifChecked = uiState.effectiveNotificationsEnabled && hasNotificationPermission
            Card(
                colors = CardDefaults.cardColors(containerColor = NoirSurface),
                border = BorderStroke(
                    1.dp,
                    if (isNotifChecked) EmeraldSuccess.copy(alpha = 0.45f) else NoirBorder
                ),
                modifier = sectionWidthModifier.testTag("myspace_notifications_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = if (isNotifChecked) EmeraldSuccess else VipGold
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.myspace_notifications_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CrispWhite
                                )
                                Text(
                                    text = stringResource(R.string.myspace_notifications_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverMuted
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = isNotifChecked,
                            onCheckedChange = { enable ->
                                if (!enable) {
                                    permissionDeniedExplicitly = false
                                    onToggleNotifications(false)
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !ChispaNotifications.hasNotificationPermission(context)
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    hasNotificationPermission = true
                                    permissionDeniedExplicitly = false
                                    onToggleNotifications(true)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CrispWhite,
                                checkedTrackColor = EmeraldSuccess,
                                uncheckedThumbColor = SilverMuted,
                                uncheckedTrackColor = NoirSurfaceElevated
                            ),
                            modifier = Modifier.testTag("notifications_toggle_switch")
                        )
                    }

                    if (permissionDeniedExplicitly && !hasNotificationPermission) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = AmberWarning.copy(alpha = 0.14f)),
                            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("notifications_permission_denied_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.myspace_notifications_denied_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrispWhite
                                )
                                OutlinedButton(
                                    onClick = { ChispaNotifications.openSystemNotificationSettings(context) },
                                    border = BorderStroke(1.dp, AmberWarning),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("open_notification_settings_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.myspace_notifications_open_settings),
                                        color = AmberWarning
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Monetización & Privacidad actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = sectionWidthModifier) {
                OutlinedButton(
                    onClick = onOpenPlans,
                    border = BorderStroke(1.dp, VipGold.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_plans_button")
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = VipGold)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.myspace_open_plans), color = VipGold)
                }

                if (isSignedIn) {
                    OutlinedButton(
                        onClick = onRestorePurchases,
                        border = BorderStroke(1.dp, NoirBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("restore_play_purchases_button")
                    ) {
                        Text(stringResource(R.string.myspace_restore_purchases), color = SilverMuted)
                    }
                }

                OutlinedButton(
                    onClick = onOpenPrivacy,
                    border = BorderStroke(1.dp, NoirBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_privacy_button")
                ) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = EmeraldSuccess)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.myspace_open_privacy), color = CrispWhite)
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { showDeleteConfirmDialog = true },
                border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.55f)),
                modifier = sectionWidthModifier
                    .height(48.dp)
                    .testTag("delete_account_button")
            ) {
                Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = CrimsonError)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isSignedIn) {
                        stringResource(R.string.myspace_delete_account_btn)
                    } else {
                        stringResource(R.string.myspace_delete_local_btn)
                    },
                    color = CrimsonError
                )
            }
        }

        if (!uiState.hasActivePremiumSubscription) {
            item {
                Box(modifier = sectionWidthModifier.padding(top = 6.dp)) {
                    TestAdBanner(
                        config = uiState.monetizationConfig,
                        placementId = "chispa_banner_myspace",
                        onBannerDisplayed = onBannerDisplayed,
                        onUpgradeClick = onOpenPlans
                    )
                }
            }
        }
    }

    if (showDeleteConfirmDialog) {
        Dialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = NoirSurface,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .testTag("delete_account_confirm_dialog")
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (isSignedIn) {
                                stringResource(R.string.myspace_delete_account_title)
                            } else {
                                stringResource(R.string.myspace_delete_local_title)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = CrispWhite
                        )
                        Text(
                            text = if (isSignedIn) {
                                stringResource(R.string.myspace_delete_account_message)
                            } else {
                                stringResource(R.string.myspace_delete_local_message)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SilverMuted
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { showDeleteConfirmDialog = false }) {
                                Text(stringResource(R.string.action_cancel), color = CrispWhite)
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    showDeleteConfirmDialog = false
                                    onDeleteAccountClick()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                                modifier = Modifier.testTag("confirm_delete_account_button")
                            ) {
                                Text(stringResource(R.string.myspace_delete_confirm), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
