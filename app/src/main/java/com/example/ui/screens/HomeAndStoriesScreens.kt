package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraEnhance
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.firebase.UiState
import com.example.model.EngagementItemType
import com.example.model.PostItem
import com.example.model.ReelItem
import com.example.model.StoryItem
import com.example.model.UserProfile
import com.example.ui.components.FollowActionButton
import com.example.ui.components.MediaImage
import com.example.ui.components.PostFeedCard
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AvatarPlaceholderBg
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SubtleOutline
import com.example.viewmodel.SocialViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: SocialViewModel,
    onAddStoryTap: () -> Unit,
    onOpenFullReel: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenStoryGroup: (List<StoryItem>) -> Unit,
    onOpenComments: (EngagementItemType, String) -> Unit,
    onOpenCreatorProfile: (String) -> Unit
) {
    val currentProfileState by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val storiesState by viewModel.stories.collectAsStateWithLifecycle()
    val reelsState by viewModel.reels.collectAsStateWithLifecycle()
    val postsState by viewModel.posts.collectAsStateWithLifecycle()

    val currentProfile = (currentProfileState as? UiState.Success)?.data
    val followingIds = currentProfile?.following ?: emptyList()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CameraEnhance,
                            contentDescription = null,
                            tint = ElectricCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.loadMorePosts() },
                        modifier = Modifier.testTag("refresh_feed_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Load more posts",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("search_creators_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.search_creators_title),
                            tint = ElectricCyan
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "stories_bar") {
                StoriesBarSection(
                    storiesState = storiesState,
                    onAddStoryTap = onAddStoryTap,
                    onStoryOwnerTap = onOpenStoryGroup
                )
                HorizontalDivider(color = SubtleOutline.copy(alpha = 0.6f))
            }

            item(key = "minimized_reels_header") {
                Text(
                    text = stringResource(R.string.section_minimized_reels),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(fromStart = 16.dp, top = 16.dp, bottom = 10.dp)
                )
            }

            item(key = "minimized_reels_row") {
                MinimizedReelsRow(
                    reelsState = reelsState,
                    onOpenReel = onOpenFullReel
                )
            }

            item(key = "recent_posts_header") {
                Text(
                    text = stringResource(R.string.section_recent_posts),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(fromStart = 16.dp, top = 20.dp, bottom = 6.dp)
                )
            }

            when (val state = postsState) {
                is UiState.Loading -> {
                    item(key = "posts_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = ElectricCyan)
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "posts_error") {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    val list = state.data
                    if (list.isEmpty()) {
                        item(key = "posts_empty") {
                            EmptySectionCard(
                                title = "No posts yet",
                                subtitle = "Tap Create below to share the first photo with the community."
                            )
                        }
                    } else {
                        items(list, key = { it.id }) { post ->
                            PostFeedCard(
                                post = post,
                                currentUserId = viewModel.currentUserId,
                                followingIds = followingIds,
                                onLikeClick = {
                                    viewModel.toggleLike(EngagementItemType.POST, post.id, post.likes)
                                },
                                onCommentClick = {
                                    onOpenComments(EngagementItemType.POST, post.id)
                                },
                                onFollowToggle = viewModel::toggleFollow,
                                onCreatorClick = onOpenCreatorProfile
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.padding(fromStart: androidx.compose.ui.unit.Dp, top: androidx.compose.ui.unit.Dp, bottom: androidx.compose.ui.unit.Dp) =
    padding(start = fromStart, end = fromStart, top = top, bottom = bottom)

@Composable
private fun StoriesBarSection(
    storiesState: UiState<List<StoryItem>>,
    onAddStoryTap: () -> Unit,
    onStoryOwnerTap: (List<StoryItem>) -> Unit
) {
    val groupedStories = remember(storiesState) {
        val list = (storiesState as? UiState.Success)?.data ?: emptyList()
        list.groupBy { it.userId }.values.toList()
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "your_story") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(68.dp)
                    .clickable(onClick = onAddStoryTap)
                    .testTag("add_story_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(AvatarPlaceholderBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add your story",
                        tint = ElectricCyan,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Your Story",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        items(groupedStories, key = { it.first().userId }) { ownerStories ->
            val first = ownerStories.first()
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(68.dp)
                    .clickable { onStoryOwnerTap(ownerStories) }
                    .testTag("story_ring_${first.userId}")
            ) {
                UserAvatar(
                    photoUrl = first.userPhotoUrl,
                    username = first.username,
                    size = 58.dp,
                    showStoryRing = true
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = first.username,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun MinimizedReelsRow(
    reelsState: UiState<List<ReelItem>>,
    onOpenReel: (String) -> Unit
) {
    when (reelsState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = ElectricCyan, modifier = Modifier.size(28.dp))
            }
        }
        is UiState.Error -> {
            Text(
                text = reelsState.message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        is UiState.Success -> {
            val reels = reelsState.data
            if (reels.isEmpty()) {
                EmptySectionCard(
                    title = "No reels yet",
                    subtitle = "Create a vertical reel to showcase it here."
                )
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(reels, key = { it.id }) { reel ->
                        Card(
                            onClick = { onOpenReel(reel.id) },
                            colors = CardDefaults.cardColors(containerColor = SlateSurfaceVariant),
                            border = BorderStroke(1.dp, SubtleOutline),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .width(146.dp)
                                .height(216.dp)
                                .testTag("minimized_reel_${reel.id}")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (reel.thumbnailUrl.isNotBlank()) {
                                    MediaImage(
                                        source = reel.thumbnailUrl,
                                        contentDescription = reel.caption.ifBlank { "Reel by @${reel.creatorUsername}" },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Black.copy(alpha = 0.25f),
                                                    Color.Black.copy(alpha = 0.78f)
                                                )
                                            )
                                        )
                                )
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp)
                                        .align(Alignment.TopCenter)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayCircleFilled,
                                        contentDescription = "Play reel",
                                        tint = ElectricCyan,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInFull,
                                        contentDescription = "Expand reel",
                                        tint = Color.White.copy(alpha = 0.8f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = "@${reel.creatorUsername}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (reel.caption.isNotBlank()) {
                                        Text(
                                            text = reel.caption,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.78f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${reel.likes.size} likes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySectionCard(title: String, subtitle: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, SubtleOutline),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun StoryViewerScreen(
    stories: List<StoryItem>,
    currentUserId: String,
    followingIds: List<String>,
    onToggleFollow: (String, Boolean) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    var index by remember { mutableIntStateOf(0) }
    val current = stories.getOrNull(index) ?: run {
        onClose()
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable {
                if (index + 1 < stories.size) index++ else onClose()
            }
    ) {
        MediaImage(
            source = current.imageUrl,
            contentDescription = current.caption.ifBlank { "Story by @${current.username}" },
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                stories.forEachIndexed { idx, _ ->
                    LinearProgressIndicator(
                        progress = { if (idx <= index) 1f else 0f },
                        color = ElectricCyan,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                UserAvatar(
                    photoUrl = current.userPhotoUrl,
                    username = current.username,
                    size = 36.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "@${current.username}",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                FollowActionButton(
                    targetUserId = current.userId,
                    currentUserId = currentUserId,
                    followingIds = followingIds,
                    onToggleFollow = onToggleFollow,
                    compact = true
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_story_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close story",
                        tint = Color.White
                    )
                }
            }
        }

        if (current.caption.isNotBlank()) {
            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(18.dp)
            ) {
                Text(
                    text = current.caption,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserSearchScreen(
    viewModel: SocialViewModel,
    onCreatorTap: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val usersState by viewModel.publicUsers.collectAsStateWithLifecycle()
    val currentProfileState by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val followingIds = (currentProfileState as? UiState.Success)?.data?.following ?: emptyList()

    var query by remember { mutableStateOf("") }
    val cleanQuery = query.trim().lowercase().removePrefix("@")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.search_creators_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("search_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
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
            OutlinedTextField(
                value = query,
                onValueChange = { if (it.length <= 20) query = it },
                placeholder = { Text("Search username (max 14 chars)...") },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = ElectricCyan)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("search_creators_input")
            )

            when (val state = usersState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }
                is UiState.Error -> {
                    Text(
                        text = state.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                is UiState.Success -> {
                    val filtered = remember(state.data, cleanQuery) {
                        if (cleanQuery.isBlank()) state.data
                        else state.data.filter { it.usernameLower.contains(cleanQuery) }
                    }
                    if (filtered.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "No creators found.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(filtered, key = { it.uid }) { creator ->
                                CreatorRowItem(
                                    creator = creator,
                                    currentUserId = viewModel.currentUserId,
                                    followingIds = followingIds,
                                    onToggleFollow = viewModel::toggleFollow,
                                    onClick = { onCreatorTap(creator.uid) }
                                )
                                HorizontalDivider(color = SubtleOutline.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreatorRowItem(
    creator: UserProfile,
    currentUserId: String,
    followingIds: List<String>,
    onToggleFollow: (String, Boolean) -> Unit,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("creator_row_${creator.uid}")
    ) {
        UserAvatar(photoUrl = creator.photoUrl, username = creator.username, size = 44.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "@${creator.username}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (creator.bio.isNotBlank()) {
                Text(
                    text = creator.bio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        FollowActionButton(
            targetUserId = creator.uid,
            currentUserId = currentUserId,
            followingIds = followingIds,
            onToggleFollow = onToggleFollow,
            compact = true
        )
    }
}
