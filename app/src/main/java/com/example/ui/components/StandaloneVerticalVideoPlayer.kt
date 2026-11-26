package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.ChispaMediaCache
import com.example.data.ChispaTelemetry
import com.example.model.ChispaCdnValidator
import com.example.model.MicroDrama
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.ChispaRed
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceGlass
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.VipGold
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Self-contained vertical 9:16 video player backed by Media3 [ExoPlayer] with
 * basic playback controls (play/pause, seek bar, +/-10s skip, mute, buffering, retry)
 * and a Like overlay synced with Firestore `likesCount` using Firebase Auth identity.
 */
@Composable
fun VerticalVideoPlayer(
    microDrama: MicroDrama,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = true,
    repeatPlayback: Boolean = false,
    isLiked: Boolean? = null,
    isBookmarked: Boolean? = null,
    onToggleLike: ((Boolean) -> Unit)? = null,
    onToggleBookmark: ((Boolean) -> Unit)? = null,
    onRequireAuth: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    onPlaybackEnded: (() -> Unit)? = null
) {
    VerticalVideoPlayer(
        videoUrl = microDrama.videoUrl,
        modifier = modifier,
        title = microDrama.title,
        subtitle = microDrama.effectiveCategory,
        contentId = microDrama.id,
        firestoreCollection = "microdramas",
        likesCount = microDrama.likesCount,
        isLiked = isLiked,
        isBookmarked = isBookmarked,
        autoPlay = autoPlay,
        repeatPlayback = repeatPlayback,
        onToggleLike = onToggleLike,
        onToggleBookmark = onToggleBookmark,
        onRequireAuth = onRequireAuth,
        onBack = onBack,
        onPlaybackEnded = onPlaybackEnded
    )
}

@OptIn(UnstableApi::class)
@Composable
fun VerticalVideoPlayer(
    videoUrl: String,
    modifier: Modifier = Modifier,
    title: String = "",
    subtitle: String = "",
    contentId: String = "",
    firestoreCollection: String = "microdramas",
    likesCount: Long = 0L,
    isLiked: Boolean? = null,
    isBookmarked: Boolean? = null,
    autoPlay: Boolean = true,
    repeatPlayback: Boolean = false,
    onToggleLike: ((Boolean) -> Unit)? = null,
    onToggleBookmark: ((Boolean) -> Unit)? = null,
    onRequireAuth: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    onPlaybackEnded: (() -> Unit)? = null
) {
    val cleanUrl = remember(videoUrl) { videoUrl.trim() }
    val cleanContentId = remember(contentId) {
        contentId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
    }
    val hasPlayableSource = remember(cleanUrl) {
        ChispaCdnValidator.isValidHttpsUrl(cleanUrl) ||
            cleanUrl.startsWith("content://") ||
            cleanUrl.startsWith("android.resource://") ||
            cleanUrl.startsWith("asset:///")
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    val firebaseAuth = remember(context) {
        runCatching {
            if (FirebaseApp.getApps(context).isNotEmpty()) Firebase.auth else null
        }.getOrNull()
    }
    val firestoreDb = remember(context) {
        runCatching {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
            } else {
                null
            }
        }.getOrNull()
    }

    var currentUid by remember(firebaseAuth) { mutableStateOf(firebaseAuth?.currentUser?.uid) }
    var internalIsLiked by remember(cleanContentId, currentUid) { mutableStateOf(false) }
    var internalLikesCount by remember(cleanContentId, likesCount) { mutableLongStateOf(likesCount.coerceAtLeast(0L)) }
    var isLikeSyncBusy by remember(cleanContentId) { mutableStateOf(false) }
    var internalIsBookmarked by remember(cleanContentId, currentUid) { mutableStateOf(false) }
    var isBookmarkSyncBusy by remember(cleanContentId) { mutableStateOf(false) }
    var authPromptVisible by remember(cleanContentId, currentUid) { mutableStateOf(false) }
    var authPromptMessage by remember(cleanContentId) {
        mutableStateOf(context.getString(R.string.player_auth_prompt_like))
    }
    var likeErrorMessage by remember(cleanContentId) { mutableStateOf<String?>(null) }

    val effectiveIsLiked = isLiked ?: internalIsLiked
    val effectiveLikesCount = if (onToggleLike != null) likesCount.coerceAtLeast(0L) else internalLikesCount
    val effectiveIsBookmarked = isBookmarked ?: internalIsBookmarked

    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) {
            onDispose { }
        } else {
            val authListener = FirebaseAuth.AuthStateListener { authState ->
                currentUid = authState.currentUser?.uid
                if (authState.currentUser != null) {
                    authPromptVisible = false
                }
            }
            firebaseAuth.addAuthStateListener(authListener)
            onDispose { firebaseAuth.removeAuthStateListener(authListener) }
        }
    }

    val userLikesSubcollection = remember(firestoreCollection) {
        when (firestoreCollection) {
            "series" -> "user_likes"
            "episodes" -> "episode_likes"
            else -> "microdrama_likes"
        }
    }
    val markerTargetField = remember(firestoreCollection) {
        when (firestoreCollection) {
            "series" -> "seriesId"
            "episodes" -> "episodeId"
            else -> "microdramaId"
        }
    }

    DisposableEffect(firestoreDb, cleanContentId, firestoreCollection, currentUid, onToggleLike) {
        val uid = currentUid
        if (onToggleLike != null || firestoreDb == null || cleanContentId.isBlank() || uid == null) {
            onDispose { }
        } else {
            val docRegistration = firestoreDb.collection(firestoreCollection)
                .document(cleanContentId)
                .addSnapshotListener { snap, _ ->
                    if (snap != null && snap.exists()) {
                        val remoteLikes = snap.getLong("likesCount")
                        if (remoteLikes != null && !isLikeSyncBusy) {
                            internalLikesCount = remoteLikes.coerceAtLeast(0L)
                        }
                    }
                }
            val markerRegistration = firestoreDb.collection("users")
                .document(uid)
                .collection(userLikesSubcollection)
                .document(cleanContentId)
                .addSnapshotListener { snap, _ ->
                    if (snap != null && !isLikeSyncBusy) {
                        internalIsLiked = snap.exists()
                    }
                }
            onDispose {
                docRegistration.remove()
                markerRegistration.remove()
            }
        }
    }

    val userMyListSubcollection = remember(firestoreCollection) {
        when (firestoreCollection) {
            "series" -> "user_list"
            else -> "my_list_microdramas"
        }
    }

    DisposableEffect(firestoreDb, cleanContentId, firestoreCollection, currentUid, onToggleBookmark) {
        val uid = currentUid
        if (onToggleBookmark != null || firestoreDb == null || cleanContentId.isBlank() || uid == null) {
            onDispose { }
        } else {
            val registration = firestoreDb.collection("users")
                .document(uid)
                .collection(userMyListSubcollection)
                .document(cleanContentId)
                .addSnapshotListener { snap, _ ->
                    if (snap != null && !isBookmarkSyncBusy) {
                        internalIsBookmarked = snap.exists()
                    }
                }
            onDispose { registration.remove() }
        }
    }

    val handleLikeClick: () -> Unit = {
        likeErrorMessage = null
        if (onToggleLike != null) {
            onToggleLike(!effectiveIsLiked)
        } else {
            val uid = firebaseAuth?.currentUser?.uid ?: currentUid
            if (uid == null) {
                authPromptMessage = context.getString(R.string.player_auth_prompt_like)
                authPromptVisible = true
                onRequireAuth?.invoke()
            } else if (!isLikeSyncBusy && cleanContentId.isNotBlank() && firestoreDb != null) {
                val targetLiked = !internalIsLiked
                val previousCount = internalLikesCount
                val optimisticCount = (previousCount + if (targetLiked) 1L else -1L).coerceAtLeast(0L)
                internalIsLiked = targetLiked
                internalLikesCount = optimisticCount
                isLikeSyncBusy = true
                coroutineScope.launch {
                    val result = runCatching {
                        val targetRef = firestoreDb.collection(firestoreCollection).document(cleanContentId)
                        val markerRef = firestoreDb.collection("users")
                            .document(uid)
                            .collection(userLikesSubcollection)
                            .document(cleanContentId)
                        firestoreDb.runTransaction { tx ->
                            val markerSnap = tx.get(markerRef)
                            val targetSnap = tx.get(targetRef)
                            val alreadyLiked = markerSnap.exists()
                            val currentLikes = (targetSnap.getLong("likesCount") ?: 0L).coerceAtLeast(0L)
                            if (targetLiked && !alreadyLiked) {
                                tx.set(
                                    markerRef,
                                    mapOf(
                                        "userId" to uid,
                                        markerTargetField to cleanContentId,
                                        "likedAt" to FieldValue.serverTimestamp()
                                    )
                                )
                                if (targetSnap.exists()) {
                                    val nextLikes = (currentLikes + 1L).coerceAtMost(100_000_000L)
                                    tx.update(
                                        targetRef,
                                        mapOf(
                                            "likesCount" to nextLikes,
                                            "updatedAt" to FieldValue.serverTimestamp()
                                        )
                                    )
                                    nextLikes
                                } else {
                                    currentLikes + 1L
                                }
                            } else if (!targetLiked && alreadyLiked) {
                                tx.delete(markerRef)
                                if (targetSnap.exists() && currentLikes > 0L) {
                                    val nextLikes = (currentLikes - 1L).coerceAtLeast(0L)
                                    tx.update(
                                        targetRef,
                                        mapOf(
                                            "likesCount" to nextLikes,
                                            "updatedAt" to FieldValue.serverTimestamp()
                                        )
                                    )
                                    nextLikes
                                } else {
                                    (currentLikes - 1L).coerceAtLeast(0L)
                                }
                            } else {
                                currentLikes
                            }
                        }.await()
                    }
                    isLikeSyncBusy = false
                    result
                        .onSuccess { syncedLikes ->
                            internalLikesCount = syncedLikes.coerceAtLeast(0L)
                        }
                        .onFailure { err ->
                            internalIsLiked = !targetLiked
                            internalLikesCount = previousCount
                            likeErrorMessage = err.localizedMessage ?: context.getString(R.string.player_like_save_error)
                        }
                }
            } else if (cleanContentId.isBlank()) {
                val targetLiked = !internalIsLiked
                internalIsLiked = targetLiked
                internalLikesCount = (internalLikesCount + if (targetLiked) 1L else -1L).coerceAtLeast(0L)
            }
        }
    }

    val handleBookmarkClick: () -> Unit = {
        likeErrorMessage = null
        if (onToggleBookmark != null) {
            onToggleBookmark(!effectiveIsBookmarked)
        } else {
            val uid = firebaseAuth?.currentUser?.uid ?: currentUid
            if (uid == null) {
                authPromptMessage = context.getString(R.string.player_auth_prompt_mylist)
                authPromptVisible = true
                onRequireAuth?.invoke()
            } else if (!isBookmarkSyncBusy && cleanContentId.isNotBlank() && firestoreDb != null) {
                val targetBookmarked = !internalIsBookmarked
                internalIsBookmarked = targetBookmarked
                isBookmarkSyncBusy = true
                coroutineScope.launch {
                    val result = runCatching {
                        val docRef = firestoreDb.collection("users")
                            .document(uid)
                            .collection(userMyListSubcollection)
                            .document(cleanContentId)
                        if (targetBookmarked) {
                            val existing = docRef.get().await()
                            if (!existing.exists()) {
                                docRef.set(
                                    mapOf(
                                        "userId" to uid,
                                        markerTargetField to cleanContentId,
                                        "addedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                            }
                        } else {
                            docRef.delete().await()
                        }
                    }
                    isBookmarkSyncBusy = false
                    result.onFailure { err ->
                        internalIsBookmarked = !targetBookmarked
                        likeErrorMessage = err.localizedMessage ?: context.getString(R.string.player_mylist_save_error)
                    }
                }
            } else if (cleanContentId.isBlank()) {
                internalIsBookmarked = !internalIsBookmarked
            }
        }
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember(cleanUrl) { mutableStateOf(autoPlay && hasPlayableSource) }
    var isMuted by remember { mutableStateOf(false) }
    var isBuffering by remember(cleanUrl) { mutableStateOf(false) }
    var isEnded by remember(cleanUrl) { mutableStateOf(false) }
    var isLifecyclePaused by remember { mutableStateOf(false) }
    var playerError by remember(cleanUrl) { mutableStateOf<String?>(null) }
    var currentPositionMs by remember(cleanUrl) { mutableLongStateOf(0L) }
    var durationMs by remember(cleanUrl) { mutableLongStateOf(0L) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isLifecyclePaused = true
                Lifecycle.Event.ON_RESUME -> isLifecyclePaused = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val exoPlayer = remember(cleanUrl, hasPlayableSource) {
        if (!hasPlayableSource) {
            null
        } else {
            ChispaMediaCache.buildExoPlayer(context).apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(cleanUrl)))
                prepare()
            }
        }
    }

    DisposableEffect(exoPlayer) {
        if (exoPlayer == null) {
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    isBuffering = playbackState == Player.STATE_BUFFERING
                    if (playbackState == Player.STATE_READY) {
                        val dur = exoPlayer.duration
                        if (dur > 0L) durationMs = dur
                        isEnded = false
                    } else if (playbackState == Player.STATE_ENDED) {
                        isEnded = true
                        isPlaying = false
                        val dur = exoPlayer.duration
                        if (dur > 0L) {
                            durationMs = dur
                            currentPositionMs = dur
                        }
                        onPlaybackEnded?.invoke()
                    }
                }

                override fun onIsPlayingChanged(playing: Boolean) {
                    if (playing) isEnded = false
                }

                override fun onPlayerError(error: PlaybackException) {
                    isBuffering = false
                    isPlaying = false
                    ChispaTelemetry.recordNonFatal("standalone_player", error.errorCodeName, error)
                    playerError = context.getString(
                        R.string.standalone_video_error,
                        error.localizedMessage ?: error.errorCodeName
                    )
                }
            }
            exoPlayer.addListener(listener)
            onDispose {
                exoPlayer.removeListener(listener)
                exoPlayer.release()
            }
        }
    }

    LaunchedEffect(exoPlayer, repeatPlayback) {
        exoPlayer?.repeatMode = if (repeatPlayback) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    LaunchedEffect(exoPlayer, isPlaying, isMuted, isLifecyclePaused, hasPlayableSource) {
        if (exoPlayer != null && hasPlayableSource) {
            exoPlayer.volume = if (isMuted) 0f else 1f
            exoPlayer.playWhenReady = isPlaying && !isLifecyclePaused
        }
    }

    LaunchedEffect(exoPlayer, isPlaying, isLifecyclePaused) {
        while (exoPlayer != null && isPlaying && !isLifecyclePaused) {
            val dur = exoPlayer.duration
            if (dur > 0L) durationMs = dur
            if (exoPlayer.currentPosition > 0L || exoPlayer.playbackState == Player.STATE_READY) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            delay(250L)
        }
    }

    val togglePlayPause: () -> Unit = {
        if (exoPlayer != null) {
            if (isEnded) {
                exoPlayer.seekTo(0L)
                currentPositionMs = 0L
                isEnded = false
                isPlaying = true
            } else {
                isPlaying = !isPlaying
            }
        }
    }

    val seekRelativeMs: (Long) -> Unit = { deltaMs ->
        exoPlayer?.let { player ->
            val maxDur = player.duration.takeIf { it > 0L } ?: durationMs
            val target = (player.currentPosition + deltaMs).let { pos ->
                if (maxDur > 0L) pos.coerceIn(0L, maxDur) else pos.coerceAtLeast(0L)
            }
            player.seekTo(target)
            currentPositionMs = target
            if (isEnded && target < maxDur) isEnded = false
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("standalone_vertical_player_root"),
        contentAlignment = Alignment.Center
    ) {
        val stageModifier = if (maxWidth <= 540.dp) {
            Modifier
                .fillMaxWidth()
                .aspectRatio(9f / 16f)
        } else {
            Modifier
                .fillMaxHeight()
                .aspectRatio(9f / 16f)
                .widthIn(max = 460.dp)
                .clip(MaterialTheme.shapes.large)
        }

        Box(
            modifier = stageModifier
                .background(ObsidianBg)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible }
                    )
                }
                .testTag("standalone_vertical_video_stage")
        ) {
            if (exoPlayer != null && hasPlayableSource) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            player = exoPlayer
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) {
                            view.player = exoPlayer
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 72.dp, bottom = 72.dp, start = 24.dp, end = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = NoirSurfaceGlass,
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f)),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.testTag("standalone_player_invalid_source")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VideocamOff,
                                contentDescription = null,
                                tint = AmberWarning,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = stringResource(R.string.standalone_invalid_source_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = CrispWhite,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.standalone_invalid_source_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Top and bottom legibility scrims
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(
                        Brush.verticalGradient(listOf(ObsidianBg.copy(alpha = 0.8f), Color.Transparent))
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(190.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.9f))
                        )
                    )
            )

            if (isBuffering && playerError == null) {
                CircularProgressIndicator(
                    color = ChispaRed,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .testTag("standalone_player_buffering")
                )
            }

            if (playerError != null) {
                Surface(
                    color = NoirSurface,
                    border = BorderStroke(1.dp, CrimsonError),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                        .testTag("standalone_player_error_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = CrimsonError,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = playerError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrispWhite,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = {
                                playerError = null
                                exoPlayer?.prepare()
                                isPlaying = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaRed)
                        ) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            }

            // Top Bar (Back + Title + Mute)
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onBack != null) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("basic_player_back_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(NoirSurfaceGlass),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.action_back),
                                        tint = CrispWhite
                                    )
                                }
                            }
                        }
                        if (title.isNotBlank() || subtitle.isNotBlank()) {
                            Column(modifier = Modifier.weight(1f)) {
                                if (subtitle.isNotBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VipGold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (title.isNotBlank()) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CrispWhite,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = { isMuted = !isMuted },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("basic_player_mute_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(NoirSurfaceGlass),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isMuted) {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = if (isMuted) {
                                    stringResource(R.string.player_unmute_cd)
                                } else {
                                    stringResource(R.string.player_mute_cd)
                                },
                                tint = CrispWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Center Transport Controls (-10s, Play/Pause/Replay, +10s)
            AnimatedVisibility(
                visible = controlsVisible && hasPlayableSource && playerError == null && !isBuffering,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { seekRelativeMs(-10_000L) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("basic_player_rewind_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(NoirSurfaceGlass),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Replay10,
                                contentDescription = stringResource(R.string.player_rewind_10_cd),
                                tint = CrispWhite
                            )
                        }
                    }

                    Surface(
                        color = ChispaRed.copy(alpha = 0.92f),
                        shape = CircleShape,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(60.dp)
                            .clickable(onClick = togglePlayPause)
                            .testTag("basic_player_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when {
                                    isEnded -> Icons.Filled.Replay
                                    isPlaying -> Icons.Filled.Pause
                                    else -> Icons.Filled.PlayArrow
                                },
                                contentDescription = when {
                                    isEnded -> stringResource(R.string.player_replay_cd)
                                    isPlaying -> stringResource(R.string.player_pause_cd)
                                    else -> stringResource(R.string.player_play_cd)
                                },
                                tint = CrispWhite,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { seekRelativeMs(10_000L) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("basic_player_forward_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(NoirSurfaceGlass),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Forward10,
                                contentDescription = stringResource(R.string.player_forward_10_cd),
                                tint = CrispWhite
                            )
                        }
                    }
                }
            }

            // Right-Side Action Rail (My List Bookmark + Like with Firestore sync)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = 104.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(enabled = !isBookmarkSyncBusy, onClick = handleBookmarkClick)
                        .testTag("standalone_bookmark_button")
                ) {
                    Surface(
                        color = NoirSurfaceGlass,
                        shape = CircleShape,
                        border = BorderStroke(
                            1.dp,
                            if (effectiveIsBookmarked) VipGold.copy(alpha = 0.85f) else NoirBorder
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (effectiveIsBookmarked) {
                                    Icons.Filled.BookmarkAdded
                                } else {
                                    Icons.Filled.BookmarkAdd
                                },
                                contentDescription = if (effectiveIsBookmarked) {
                                    stringResource(R.string.player_in_mylist_cd)
                                } else {
                                    stringResource(R.string.player_save_mylist_cd)
                                },
                                tint = if (effectiveIsBookmarked) VipGold else CrispWhite,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Text(
                        text = if (effectiveIsBookmarked) {
                            stringResource(R.string.player_saved_label)
                        } else {
                            stringResource(R.string.player_mylist_label)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (effectiveIsBookmarked) VipGold else CrispWhite,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("standalone_bookmark_label")
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(enabled = !isLikeSyncBusy, onClick = handleLikeClick)
                        .testTag("standalone_like_button")
                ) {
                    Surface(
                        color = NoirSurfaceGlass,
                        shape = CircleShape,
                        border = BorderStroke(
                            1.dp,
                            if (effectiveIsLiked) ChispaRed.copy(alpha = 0.85f) else NoirBorder
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (effectiveIsLiked) {
                                    Icons.Filled.Favorite
                                } else {
                                    Icons.Filled.FavoriteBorder
                                },
                                contentDescription = if (effectiveIsLiked) {
                                    stringResource(R.string.player_unlike_cd)
                                } else {
                                    stringResource(R.string.player_like_cd)
                                },
                                tint = if (effectiveIsLiked) ChispaRed else CrispWhite,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Text(
                        text = formatStandaloneLikesCount(effectiveLikesCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = CrispWhite,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("standalone_likes_count_text")
                    )
                }
            }

            if (authPromptVisible || likeErrorMessage != null) {
                Surface(
                    color = NoirSurfaceGlass,
                    border = BorderStroke(
                        1.dp,
                        if (authPromptVisible) VipGold.copy(alpha = 0.7f) else CrimsonError.copy(alpha = 0.7f)
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 88.dp, bottom = 108.dp)
                        .testTag(if (authPromptVisible) "standalone_auth_prompt" else "standalone_like_error")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (authPromptVisible) {
                                authPromptMessage
                            } else {
                                likeErrorMessage.orEmpty()
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = CrispWhite,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                authPromptVisible = false
                                likeErrorMessage = null
                            }
                        ) {
                            Text(stringResource(R.string.action_ok), color = VipGold, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Bottom Timeline Scrubber & Durations
            AnimatedVisibility(
                visible = controlsVisible && hasPlayableSource,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val maxRangeMs = durationMs.coerceAtLeast(1_000L)
                    Slider(
                        value = currentPositionMs.coerceIn(0L, maxRangeMs).toFloat(),
                        onValueChange = { newPos ->
                            val target = newPos.toLong()
                            currentPositionMs = target
                            exoPlayer?.seekTo(target)
                            if (isEnded && target < maxRangeMs) isEnded = false
                        },
                        valueRange = 0f..maxRangeMs.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = ChispaRed,
                            activeTrackColor = ChispaRed,
                            inactiveTrackColor = NoirBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("basic_player_seek_slider")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatDuration((currentPositionMs / 1000L).toInt()),
                            style = MaterialTheme.typography.labelSmall,
                            color = CrispWhite,
                            modifier = Modifier.testTag("basic_player_elapsed_time")
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = formatDuration((durationMs / 1000L).toInt()),
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted,
                            modifier = Modifier.testTag("basic_player_duration_time")
                        )
                    }
                }
            }
        }
    }
}

private fun formatStandaloneLikesCount(count: Long): String {
    val safe = count.coerceAtLeast(0L)
    return when {
        safe >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM", safe / 1_000_000.0)
        safe >= 10_000L -> String.format(java.util.Locale.US, "%.1fK", safe / 1_000.0)
        else -> safe.toString()
    }
}
