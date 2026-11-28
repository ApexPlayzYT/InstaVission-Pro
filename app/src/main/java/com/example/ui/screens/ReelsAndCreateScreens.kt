package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.firebase.UiState
import com.example.model.CreateContentType
import com.example.model.EngagementItemType
import com.example.model.ReelItem
import com.example.service.MediaUtils
import com.example.service.ModerationService
import com.example.ui.components.FollowActionButton
import com.example.ui.components.MediaImage
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SubtleOutline
import com.example.viewmodel.SocialViewModel
import kotlinx.coroutines.launch

@Composable
fun ReelsScreen(
    viewModel: SocialViewModel,
    initialReelId: String? = null,
    onOpenComments: (EngagementItemType, String) -> Unit,
    onCreatorClick: (String) -> Unit
) {
    val reelsState by viewModel.reels.collectAsStateWithLifecycle()
    val currentProfileState by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val followingIds = (currentProfileState as? UiState.Success)?.data?.following ?: emptyList()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when (val state = reelsState) {
            is UiState.Loading -> {
                CircularProgressIndicator(
                    color = ElectricCyan,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            is UiState.Error -> {
                Text(
                    text = state.message,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                )
            }
            is UiState.Success -> {
                val reels = state.data
                if (reels.isEmpty()) {
                    Text(
                        text = "No reels available yet. Tap Create to share one!",
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    )
                } else {
                    val startPage = remember(initialReelId, reels) {
                        val idx = reels.indexOfFirst { it.id == initialReelId }
                        if (idx >= 0) idx else 0
                    }
                    val pagerState = rememberPagerState(initialPage = startPage) { reels.size }

                    LaunchedEffect(initialReelId, reels.size) {
                        val target = reels.indexOfFirst { it.id == initialReelId }
                        if (target >= 0 && target != pagerState.currentPage) {
                            pagerState.scrollToPage(target)
                        }
                    }

                    VerticalPager(
                        state = pagerState,
                        key = { reels[it].id },
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val reel = reels[page]
                        ReelPlayerPage(
                            reel = reel,
                            currentUserId = viewModel.currentUserId,
                            followingIds = followingIds,
                            isActive = page == pagerState.currentPage,
                            onLikeClick = {
                                viewModel.toggleLike(
                                    EngagementItemType.REEL,
                                    reel.id,
                                    reel.likes,
                                    reel.category
                                )
                            },
                            onCommentClick = {
                                onOpenComments(EngagementItemType.REEL, reel.id)
                            },
                            onRepostClick = {
                                viewModel.toggleRepost(reel)
                            },
                            onToggleFollow = viewModel::toggleFollow,
                            onCreatorClick = onCreatorClick
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReelPlayerPage(
    reel: ReelItem,
    currentUserId: String,
    followingIds: List<String>,
    isActive: Boolean,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onRepostClick: () -> Unit,
    onToggleFollow: (String, Boolean) -> Unit,
    onCreatorClick: (String) -> Unit
) {
    val isLiked = currentUserId in reel.likes
    val isReposted = currentUserId in reel.reposts
    var isPaused by remember { mutableStateOf(false) }
    var videoReady by remember { mutableStateOf(false) }
    var videoError by remember { mutableStateOf(false) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    LaunchedEffect(isActive, isPaused, videoReady) {
        val vv = videoViewRef ?: return@LaunchedEffect
        if (isActive && !isPaused && videoReady) {
            if (!vv.isPlaying) vv.start()
        } else {
            if (vv.isPlaying) vv.pause()
        }
    }

    DisposableEffect(reel.id) {
        onDispose {
            try {
                videoViewRef?.stopPlayback()
            } catch (_: Exception) {}
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable {
                isPaused = !isPaused
            }
    ) {
        if (reel.videoUrl.isNotBlank() && !videoError) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        videoViewRef = this
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            videoReady = true
                            if (isActive && !isPaused) start()
                        }
                        setOnErrorListener { _, _, _ ->
                            videoError = true
                            true
                        }
                        setVideoURI(Uri.parse(reel.videoUrl))
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (!videoReady || videoError || reel.videoUrl.isBlank()) {
            if (reel.thumbnailUrl.isNotBlank()) {
                MediaImage(
                    source = reel.thumbnailUrl,
                    contentDescription = reel.caption.ifBlank { "Reel cover" },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(SlateSurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }
        }

        if (isPaused && videoReady) {
            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = RoundedCornerShape(50),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Pause,
                    contentDescription = "Paused",
                    tint = Color.White,
                    modifier = Modifier
                        .padding(16.dp)
                        .size(38.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                        startY = 600f
                    )
                )
        )

        // Right-hand engagement rail
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(end = 12.dp, bottom = 72.dp)
        ) {
            IconButton(
                onClick = onLikeClick,
                modifier = Modifier.testTag("reel_like_button_${reel.id}")
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Like reel",
                    tint = if (isLiked) NeonMagenta else Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(text = "${reel.likes.size}", color = Color.White, style = MaterialTheme.typography.labelLarge)

            IconButton(
                onClick = onCommentClick,
                modifier = Modifier.testTag("reel_comment_button_${reel.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "Comment on reel",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(text = "${reel.commentsCount}", color = Color.White, style = MaterialTheme.typography.labelLarge)

            IconButton(
                onClick = onRepostClick,
                modifier = Modifier.testTag("reel_repost_button_${reel.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Repeat,
                    contentDescription = "Repost reel",
                    tint = if (isReposted) ElectricCyan else Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(text = "${reel.reposts.size}", color = Color.White, style = MaterialTheme.typography.labelLarge)
        }

        // Bottom-left creator metadata
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 16.dp, end = 84.dp, bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "@${reel.creatorUsername}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onCreatorClick(reel.creatorId) }
                )
                Spacer(modifier = Modifier.width(10.dp))
                FollowActionButton(
                    targetUserId = reel.creatorId,
                    currentUserId = currentUserId,
                    followingIds = followingIds,
                    onToggleFollow = onToggleFollow,
                    compact = true
                )
            }
            if (reel.category.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = ElectricCyan.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = reel.category,
                        color = ElectricCyan,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            if (reel.caption.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = reel.caption,
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateContentScreen(
    viewModel: SocialViewModel,
    initialType: CreateContentType,
    onPublished: (CreateContentType) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var selectedType by remember(initialType) { mutableStateOf(initialType) }
    var caption by remember { mutableStateOf("") }
    var reelCategory by remember { mutableStateOf("Creative") }
    var reelVideoUrlInput by remember { mutableStateOf("") }
    var selectedImageDataUri by remember { mutableStateOf("") }
    var selectedVideoLocalUri by remember { mutableStateOf("") }
    var isModerating by remember { mutableStateOf(false) }
    var moderationBanner by remember { mutableStateOf<String?>(null) }
    var moderationPassed by remember { mutableStateOf(false) }

    val categories = listOf("Creative", "Music", "Travel", "Tech", "Comedy", "General")

    fun runAiSafetyCheck(bitmap: Bitmap, dataUri: String) {
        isModerating = true
        moderationBanner = "Checking media with Gemini AI Safety..."
        moderationPassed = false
        scope.launch {
            val result = ModerationService.checkImageSafetyWithAI(bitmap)
            isModerating = false
            result.onSuccess { safety ->
                if (safety.isSafe) {
                    selectedImageDataUri = dataUri
                    moderationPassed = true
                    moderationBanner = "AI Safety verified: family-friendly"
                } else {
                    selectedImageDataUri = ""
                    moderationPassed = false
                    moderationBanner = "AI Safety blocked media: ${safety.reason}"
                    viewModel.emitFeedback("AI Safety blocked explicit media.", isError = true)
                }
            }.onFailure { err ->
                selectedImageDataUri = ""
                moderationPassed = false
                moderationBanner = "AI Safety check failed: ${err.localizedMessage ?: "Retry"}"
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val loaded = MediaUtils.loadCompressedImage(context, uri)
                if (loaded == null) {
                    viewModel.emitFeedback("Could not read selected image.", isError = true)
                } else {
                    runAiSafetyCheck(loaded.first, loaded.second)
                }
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val localVideo = MediaUtils.copyVideoToAppStorage(context, uri)
                if (localVideo != null) {
                    selectedVideoLocalUri = localVideo
                }
                val thumb = MediaUtils.extractVideoThumbnailDataUri(context, uri)
                if (thumb != null) {
                    runAiSafetyCheck(thumb.first, thumb.second)
                } else {
                    moderationPassed = true
                    moderationBanner = "Video selected"
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.create_content_title)) })
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                CreateContentType.entries.forEachIndexed { index, item ->
                    SegmentedButton(
                        selected = selectedType == item,
                        onClick = {
                            selectedType = item
                            selectedImageDataUri = ""
                            selectedVideoLocalUri = ""
                            moderationBanner = null
                            moderationPassed = false
                        },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = CreateContentType.entries.size
                        ),
                        modifier = Modifier.testTag("create_type_${item.name.lowercase()}")
                    ) {
                        Text(item.label)
                    }
                }
            }

            OutlinedButton(
                enabled = !isBusy && !isModerating,
                onClick = {
                    if (selectedType == CreateContentType.REEL) {
                        videoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    } else {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("pick_media_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.UploadFile,
                    contentDescription = null,
                    tint = ElectricCyan
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (selectedType == CreateContentType.REEL) {
                        if (selectedVideoLocalUri.isNotBlank()) "Video Selected (Tap to Replace)"
                        else "Pick Reel Video from Gallery"
                    } else {
                        if (selectedImageDataUri.isNotBlank()) "Photo Selected (Tap to Replace)"
                        else "Pick ${selectedType.label} Photo from Gallery"
                    }
                )
            }

            if (selectedType == CreateContentType.REEL) {
                OutlinedTextField(
                    value = reelVideoUrlInput,
                    onValueChange = { if (it.length <= 500) reelVideoUrlInput = it },
                    label = { Text("Or paste HTTPS Reel Video URL (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (selectedImageDataUri.isNotBlank()) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, SubtleOutline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(if (selectedType == CreateContentType.POST) 1.2f else 1.5f)
                ) {
                    MediaImage(
                        source = selectedImageDataUri,
                        contentDescription = "Selected preview",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (isModerating || moderationBanner != null) {
                Surface(
                    color = if (moderationPassed) ElectricCyan.copy(alpha = 0.12f) else CoralError.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        if (isModerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = ElectricCyan
                            )
                        } else {
                            Icon(
                                imageVector = if (moderationPassed) Icons.Rounded.CheckCircle else Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = if (moderationPassed) ElectricCyan else CoralError,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = moderationBanner.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (moderationPassed || isModerating) MaterialTheme.colorScheme.onSurface else CoralError
                        )
                    }
                }
            }

            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= 220) caption = it },
                label = { Text("Caption (max 220 chars, family-friendly)") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_caption_field")
            )

            if (selectedType == CreateContentType.REEL) {
                Text("Category", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = reelCategory == cat,
                            onClick = { reelCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            val resolvedVideoUrl = selectedVideoLocalUri.ifBlank { reelVideoUrlInput.trim() }
            val readyToPublish = when (selectedType) {
                CreateContentType.REEL -> !isBusy && !isModerating && (resolvedVideoUrl.isNotBlank() || selectedImageDataUri.isNotBlank())
                CreateContentType.POST, CreateContentType.STORY -> !isBusy && !isModerating && selectedImageDataUri.isNotBlank() && moderationPassed
            }

            Button(
                enabled = readyToPublish,
                onClick = {
                    scope.launch {
                        val ok = when (selectedType) {
                            CreateContentType.POST -> viewModel.publishPost(selectedImageDataUri, caption)
                            CreateContentType.REEL -> viewModel.publishReel(
                                videoUrl = resolvedVideoUrl,
                                thumbnailDataUri = selectedImageDataUri,
                                caption = caption,
                                category = reelCategory
                            )
                            CreateContentType.STORY -> viewModel.publishStory(selectedImageDataUri, caption)
                        }
                        if (ok) {
                            caption = ""
                            reelVideoUrlInput = ""
                            selectedImageDataUri = ""
                            selectedVideoLocalUri = ""
                            moderationBanner = null
                            moderationPassed = false
                            onPublished(selectedType)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("publish_content_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.Black,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Publish ${selectedType.label}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
