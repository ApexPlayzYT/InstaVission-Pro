package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.SocialRepository
import com.example.data.signOut
import com.example.firebase.UiState
import com.example.model.EngagementItemType
import com.example.model.PostItem
import com.example.model.ReelItem
import com.example.model.UserProfile
import com.example.service.MediaUtils
import com.example.service.ModerationService
import com.example.ui.components.FollowActionButton
import com.example.ui.components.MediaImage
import com.example.ui.components.PostFeedCard
import com.example.ui.components.UserAvatar
import com.example.ui.theme.DeepCardSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SubtleOutline
import com.example.viewmodel.SocialViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatInboxScreen(
    viewModel: SocialViewModel,
    onOpenChat: (peerId: String, peerUsername: String) -> Unit
) {
    val usersState by viewModel.publicUsers.collectAsStateWithLifecycle()
    val threadsState by viewModel.chatThreads.collectAsStateWithLifecycle()

    val threadByPeer = remember(threadsState, viewModel.currentUserId) {
        val threads = (threadsState as? UiState.Success)?.data ?: emptyList()
        threads.associateBy { t ->
            t.participantIds.firstOrNull { it != viewModel.currentUserId } ?: ""
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.chats_title)) })
        }
    ) { innerPadding ->
        when (val state = usersState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = ElectricCyan)
                }
            }
            is UiState.Error -> {
                Text(
                    text = state.message,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(innerPadding).padding(16.dp)
                )
            }
            is UiState.Success -> {
                val peers = state.data.filter { it.uid != viewModel.currentUserId }
                if (peers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No other creators available for chat yet.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        items(peers, key = { it.uid }) { peer ->
                            val lastMsg = threadByPeer[peer.uid]?.lastMessage
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { onOpenChat(peer.uid, peer.username) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .testTag("chat_peer_${peer.uid}")
                            ) {
                                UserAvatar(
                                    photoUrl = peer.photoUrl,
                                    username = peer.username,
                                    size = 46.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "@${peer.username}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = lastMsg?.takeIf { it.isNotBlank() } ?: "Tap to start chatting",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            HorizontalDivider(color = SubtleOutline.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    viewModel: SocialViewModel,
    peerUserId: String,
    peerUsername: String,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    val chatId = remember(viewModel.currentUserId, peerUserId) {
        SocialRepository.chatIdFor(viewModel.currentUserId, peerUserId)
    }
    val messagesState by remember(chatId) {
        viewModel.observeMessages(chatId)
    }.collectAsStateWithLifecycle(initialValue = UiState.Loading)

    var messageText by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("@$peerUsername") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (val state = messagesState) {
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
                                .padding(16.dp)
                        )
                    }
                    is UiState.Success -> {
                        val messages = state.data
                        if (messages.isEmpty()) {
                            Text(
                                text = "Say hello to @$peerUsername!",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(messages, key = { it.id }) { msg ->
                                    val isMine = msg.senderId == viewModel.currentUserId
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart
                                    ) {
                                        Surface(
                                            color = if (isMine) ElectricCyan else SlateSurfaceVariant,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.widthIn(max = 280.dp)
                                        ) {
                                            Text(
                                                text = msg.text,
                                                color = if (isMine) Color.Black else Color.White,
                                                style = MaterialTheme.typography.bodyLarge,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { if (it.length <= 500) messageText = it },
                    placeholder = { Text("Message...") },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    enabled = !sending && messageText.isNotBlank(),
                    onClick = {
                        sending = true
                        val draft = messageText
                        scope.launch {
                            val ok = viewModel.sendMessage(chatId, peerUserId, draft)
                            sending = false
                            if (ok) messageText = ""
                        }
                    },
                    modifier = Modifier.testTag("chat_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send message",
                        tint = if (messageText.isNotBlank()) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectedProfileScreen(
    viewModel: SocialViewModel,
    targetUserId: String? = null,
    onBack: (() -> Unit)? = null,
    onEditProfile: (UserProfile) -> Unit,
    onOpenFollowLists: (profileUserId: String, username: String, initialTab: Int) -> Unit,
    onOpenPostPager: (posts: List<PostItem>, initialIndex: Int) -> Unit,
    onOpenReelPager: (reels: List<ReelItem>, initialIndex: Int, title: String) -> Unit,
    onOpenChat: (peerId: String, peerUsername: String) -> Unit
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileUid = targetUserId ?: viewModel.currentUserId
    val isOwn = profileUid == viewModel.currentUserId

    val currentUserProfileState by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val followingIds = (currentUserProfileState as? UiState.Success)?.data?.following ?: emptyList()

    val targetProfileState by remember(profileUid) {
        viewModel.observeTargetProfile(profileUid)
    }.collectAsStateWithLifecycle(initialValue = UiState.Loading)

    val postsState by viewModel.posts.collectAsStateWithLifecycle()
    val reelsState by viewModel.reels.collectAsStateWithLifecycle()
    val repostsState by remember(profileUid) {
        viewModel.observeUserReposts(profileUid)
    }.collectAsStateWithLifecycle(initialValue = UiState.Loading)

    val userPosts = remember(postsState, profileUid) {
        ((postsState as? UiState.Success)?.data ?: emptyList()).filter { it.creatorId == profileUid }
    }
    val userReels = remember(reelsState, profileUid) {
        ((reelsState as? UiState.Success)?.data ?: emptyList()).filter { it.creatorId == profileUid }
    }
    val userReposts = remember(repostsState) {
        ((repostsState as? UiState.Success)?.data ?: emptyList()).map { r ->
            ReelItem(
                id = r.reelId,
                creatorId = r.creatorId,
                creatorUsername = r.creatorUsername,
                videoUrl = r.videoUrl,
                thumbnailUrl = r.thumbnailUrl,
                caption = r.caption,
                category = r.category
            )
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val profile = (targetProfileState as? UiState.Success)?.data

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(text = "@${profile?.username ?: "creator"}")
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (isOwn) {
                        IconButton(
                            onClick = {
                                signOut(credentialManager, scope)
                            },
                            modifier = Modifier.testTag("logout_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Sign out"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                UserAvatar(
                    photoUrl = profile?.photoUrl.orEmpty(),
                    username = profile?.username ?: "C",
                    size = 72.dp
                )
                ProfileStatColumn(
                    count = profile?.followersCount ?: 0L,
                    label = "Followers",
                    onClick = {
                        onOpenFollowLists(profileUid, profile?.username ?: "user", 0)
                    },
                    modifier = Modifier.testTag("followers_stat_button")
                )
                ProfileStatColumn(
                    count = profile?.followingCount ?: 0L,
                    label = "Following",
                    onClick = {
                        onOpenFollowLists(profileUid, profile?.username ?: "user", 1)
                    },
                    modifier = Modifier.testTag("following_stat_button")
                )
            }

            Text(
                text = profile?.bio?.takeIf { it.isNotBlank() } ?: "InstaVission Pro Creator",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                if (isOwn) {
                    OutlinedButton(
                        onClick = { if (profile != null) onEditProfile(profile) },
                        border = BorderStroke(1.dp, SubtleOutline),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.edit_profile_title))
                    }
                } else {
                    FollowActionButton(
                        targetUserId = profileUid,
                        currentUserId = viewModel.currentUserId,
                        followingIds = followingIds,
                        onToggleFollow = viewModel::toggleFollow,
                        compact = false,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onOpenChat(profileUid, profile?.username ?: "creator") },
                        border = BorderStroke(1.dp, SubtleOutline),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("message_creator_button")
                    ) {
                        Text("Message")
                    }
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = ElectricCyan,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = ElectricCyan
                    )
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Posts") },
                    icon = { Icon(Icons.Rounded.GridOn, contentDescription = null) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Reels") },
                    icon = { Icon(Icons.Outlined.Movie, contentDescription = null) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Reposts") },
                    icon = { Icon(Icons.Rounded.Repeat, contentDescription = null) }
                )
            }

            when (selectedTab) {
                0 -> {
                    if (userPosts.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No posts yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(userPosts, key = { _, p -> p.id }) { idx, post ->
                                MediaImage(
                                    source = post.imageUrl,
                                    contentDescription = post.caption,
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clickable { onOpenPostPager(userPosts, idx) }
                                )
                            }
                        }
                    }
                }
                1 -> {
                    if (userReels.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No reels yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        ReelThumbGrid(
                            reels = userReels,
                            onReelClick = { idx -> onOpenReelPager(userReels, idx, "Reels") }
                        )
                    }
                }
                else -> {
                    if (userReposts.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No reposts yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        ReelThumbGrid(
                            reels = userReposts,
                            onReelClick = { idx -> onOpenReelPager(userReposts, idx, "Reposted Reels") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReelThumbGrid(
    reels: List<ReelItem>,
    onReelClick: (Int) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(reels, key = { idx, r -> "${r.id}_$idx" }) { idx, reel ->
            Box(
                modifier = Modifier
                    .aspectRatio(0.72f)
                    .background(DeepCardSurface)
                    .clickable { onReelClick(idx) }
            ) {
                if (reel.thumbnailUrl.isNotBlank()) {
                    MediaImage(
                        source = reel.thumbnailUrl,
                        contentDescription = reel.caption,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                            )
                        )
                )
                Icon(
                    imageVector = Icons.Rounded.PlayCircleFilled,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(20.dp)
                )
                Text(
                    text = reel.caption.ifBlank { "@${reel.creatorUsername}" },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                )
            }
        }
    }
}

@Composable
private fun ProfileStatColumn(
    count: Long,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = "$count",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    viewModel: SocialViewModel,
    initialProfile: UserProfile,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var username by remember { mutableStateOf(initialProfile.username) }
    var bio by remember { mutableStateOf(initialProfile.bio) }
    var photoUrl by remember { mutableStateOf(initialProfile.photoUrl) }
    var checkingPhoto by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            checkingPhoto = true
            scope.launch {
                val loaded = MediaUtils.loadCompressedImage(context, uri, maxDimension = 480, quality = 75)
                if (loaded == null) {
                    checkingPhoto = false
                    viewModel.emitFeedback("Could not read selected image.", isError = true)
                    return@launch
                }
                val safety = ModerationService.checkImageSafetyWithAI(loaded.first)
                checkingPhoto = false
                safety.onSuccess { res ->
                    if (res.isSafe) {
                        photoUrl = loaded.second
                        viewModel.emitFeedback("Avatar checked by AI Safety.", isError = false)
                    } else {
                        viewModel.emitFeedback("AI Safety blocked explicit profile image.", isError = true)
                    }
                }.onFailure { err ->
                    viewModel.emitFeedback(err.localizedMessage ?: "AI Safety check failed.", isError = true)
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.edit_profile_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("edit_profile_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        enabled = !isBusy && !checkingPhoto,
                        onClick = {
                            scope.launch {
                                val ok = viewModel.updateProfile(username, bio, photoUrl)
                                if (ok) onBack()
                            }
                        },
                        modifier = Modifier.testTag("save_profile_button")
                    ) {
                        Text("Save", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            UserAvatar(photoUrl = photoUrl, username = username, size = 96.dp)
            Spacer(modifier = Modifier.height(10.dp))
            TextButton(
                enabled = !checkingPhoto && !isBusy,
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier.testTag("choose_avatar_button")
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = ElectricCyan)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (checkingPhoto) "Checking with AI Safety..." else "Choose from Gallery",
                    color = ElectricCyan
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = username,
                onValueChange = { if (it.length <= 14) username = it },
                label = { Text("Username (max 14 chars)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_username_field")
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = bio,
                onValueChange = { if (it.length <= 150) bio = it },
                label = { Text("Bio (max 150 chars)") },
                minLines = 3,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_bio_field")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowListsScreen(
    viewModel: SocialViewModel,
    profileUserId: String,
    profileUsername: String,
    initialTab: Int,
    onUserTap: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    val targetProfileState by remember(profileUserId) {
        viewModel.observeTargetProfile(profileUserId)
    }.collectAsStateWithLifecycle(initialValue = UiState.Loading)
    val usersState by viewModel.publicUsers.collectAsStateWithLifecycle()
    val currentProfileState by viewModel.currentUserProfile.collectAsStateWithLifecycle()

    val followingIds = (currentProfileState as? UiState.Success)?.data?.following ?: emptyList()
    val targetProfile = (targetProfileState as? UiState.Success)?.data
    val allUsersMap = remember(usersState) {
        ((usersState as? UiState.Success)?.data ?: emptyList()).associateBy { it.uid }
    }

    val ids = if (selectedTab == 0) {
        targetProfile?.followers ?: emptyList()
    } else {
        targetProfile?.following ?: emptyList()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("@$profileUsername") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("follow_list_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = ElectricCyan,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = ElectricCyan
                    )
                }
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Followers") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Following") })
            }

            if (ids.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (selectedTab == 0) "No followers yet." else "Not following anyone yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(ids, key = { it }) { uid ->
                        val creator = allUsersMap[uid] ?: UserProfile(uid = uid, username = uid.take(10))
                        CreatorRowItem(
                            creator = creator,
                            currentUserId = viewModel.currentUserId,
                            followingIds = followingIds,
                            onToggleFollow = viewModel::toggleFollow,
                            onClick = { onUserTap(uid) }
                        )
                        HorizontalDivider(color = SubtleOutline.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostDetailPagerScreen(
    viewModel: SocialViewModel,
    posts: List<PostItem>,
    initialIndex: Int,
    onOpenComments: (EngagementItemType, String) -> Unit,
    onCreatorClick: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val currentProfileState by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val followingIds = (currentProfileState as? UiState.Success)?.data?.following ?: emptyList()
    val pagerState = rememberPagerState(initialPage = initialIndex.coerceIn(0, (posts.size - 1).coerceAtLeast(0))) {
        posts.size
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Posts") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { page ->
            val post = posts[page]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                PostFeedCard(
                    post = post,
                    currentUserId = viewModel.currentUserId,
                    followingIds = followingIds,
                    onLikeClick = { viewModel.toggleLike(EngagementItemType.POST, post.id, post.likes) },
                    onCommentClick = { onOpenComments(EngagementItemType.POST, post.id) },
                    onFollowToggle = viewModel::toggleFollow,
                    onCreatorClick = onCreatorClick
                )
            }
        }
    }
}

@Composable
fun ProfileReelsPagerScreen(
    viewModel: SocialViewModel,
    reels: List<ReelItem>,
    initialIndex: Int,
    onOpenComments: (EngagementItemType, String) -> Unit,
    onCreatorClick: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val currentProfileState by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val followingIds = (currentProfileState as? UiState.Success)?.data?.following ?: emptyList()
    val pagerState = rememberPagerState(initialPage = initialIndex.coerceIn(0, (reels.size - 1).coerceAtLeast(0))) {
        reels.size
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val reel = reels[page]
            ReelPlayerPage(
                reel = reel,
                currentUserId = viewModel.currentUserId,
                followingIds = followingIds,
                isActive = page == pagerState.currentPage,
                onLikeClick = { viewModel.toggleLike(EngagementItemType.REEL, reel.id, reel.likes, reel.category) },
                onCommentClick = { onOpenComments(EngagementItemType.REEL, reel.id) },
                onRepostClick = { viewModel.toggleRepost(reel) },
                onToggleFollow = viewModel::toggleFollow,
                onCreatorClick = onCreatorClick
            )
        }

        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(8.dp)
                .testTag("profile_reels_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = Color.White
            )
        }
    }
}
