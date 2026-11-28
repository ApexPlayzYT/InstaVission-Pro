package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.SocialRepository
import com.example.firebase.unwrapFirestoreMessage
import com.example.model.CommentItem
import com.example.model.EngagementItemType
import com.example.model.PostItem
import com.example.model.UserProfile
import com.example.service.MediaUtils
import com.example.ui.theme.AvatarPlaceholderBg
import com.example.ui.theme.AzureAccent
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SubtleOutline
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

@Composable
fun MediaImage(
    source: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    if (source.startsWith("data:image")) {
        val imageBitmap = remember(source) {
            MediaUtils.decodeBase64DataUri(source)?.asImageBitmap()
        }
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = modifier
            )
        } else {
            EmptyMediaBox(modifier)
        }
    } else if (source.isNotBlank()) {
        AsyncImage(
            model = source,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        EmptyMediaBox(modifier)
    }
}

@Composable
private fun EmptyMediaBox(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(SlateSurfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Image,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(32.dp)
        )
    }
}

@Composable
fun UserAvatar(
    photoUrl: String,
    username: String,
    size: Dp = 40.dp,
    showStoryRing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ringModifier = if (showStoryRing) {
        Modifier
            .size(size + 6.dp)
            .clip(CircleShape)
            .border(
                width = 2.dp,
                brush = Brush.linearGradient(listOf(ElectricCyan, AzureAccent, NeonMagenta)),
                shape = CircleShape
            )
            .padding(3.dp)
    } else {
        Modifier.size(size)
    }

    Box(
        modifier = modifier.then(ringModifier),
        contentAlignment = Alignment.Center
    ) {
        if (photoUrl.isNotBlank()) {
            MediaImage(
                source = photoUrl,
                contentDescription = "$username avatar",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(AvatarPlaceholderBg),
                contentAlignment = Alignment.Center
            ) {
                val initial = username.firstOrNull()?.uppercaseChar()?.toString()
                if (initial != null) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricCyan
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "$username avatar",
                        tint = ElectricCyan
                    )
                }
            }
        }
    }
}

@Composable
fun FollowActionButton(
    targetUserId: String,
    currentUserId: String,
    followingIds: List<String>,
    onToggleFollow: (String, Boolean) -> Unit,
    compact: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (targetUserId.isBlank() || currentUserId.isBlank() || targetUserId == currentUserId) return
    val isFollowing = targetUserId in followingIds

    val pad = if (compact) {
        PaddingValues(horizontal = 14.dp, vertical = 6.dp)
    } else {
        PaddingValues(horizontal = 18.dp, vertical = 10.dp)
    }

    if (isFollowing) {
        OutlinedButton(
            onClick = { onToggleFollow(targetUserId, true) },
            contentPadding = pad,
            border = BorderStroke(1.dp, SubtleOutline),
            shape = RoundedCornerShape(50),
            modifier = modifier
                .minimumInteractiveComponentSize()
                .testTag("follow_button_$targetUserId")
        ) {
            Text(
                text = "Following",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        Button(
            onClick = { onToggleFollow(targetUserId, false) },
            contentPadding = pad,
            colors = ButtonDefaults.buttonColors(
                containerColor = ElectricCyan,
                contentColor = Color.Black
            ),
            shape = RoundedCornerShape(50),
            modifier = modifier
                .minimumInteractiveComponentSize()
                .testTag("follow_button_$targetUserId")
        ) {
            Text(
                text = "Follow",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun PostFeedCard(
    post: PostItem,
    currentUserId: String,
    followingIds: List<String>,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onFollowToggle: (String, Boolean) -> Unit,
    onCreatorClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isLiked = currentUserId in post.likes
    var showHeartBurst by remember { mutableStateOf(false) }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(650)
            showHeartBurst = false
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, SubtleOutline.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("post_card_${post.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clickable { onCreatorClick(post.creatorId) }
                ) {
                    UserAvatar(
                        photoUrl = post.creatorPhotoUrl,
                        username = post.creatorUsername,
                        size = 36.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "@${post.creatorUsername}",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FollowActionButton(
                    targetUserId = post.creatorId,
                    currentUserId = currentUserId,
                    followingIds = followingIds,
                    onToggleFollow = onFollowToggle,
                    compact = true
                )
            }

            if (post.imageUrl.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .pointerInput(post.id, isLiked) {
                            detectTapGestures(
                                onDoubleTap = {
                                    showHeartBurst = true
                                    if (!isLiked) onLikeClick()
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    MediaImage(
                        source = post.imageUrl,
                        contentDescription = post.caption.ifBlank { "Post by @${post.creatorUsername}" },
                        modifier = Modifier.fillMaxSize()
                    )
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showHeartBurst,
                        enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                        exit = scaleOut() + fadeOut()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = NeonMagenta.copy(alpha = 0.92f),
                            modifier = Modifier.size(84.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                IconButton(
                    onClick = onLikeClick,
                    modifier = Modifier.testTag("like_post_button_${post.id}")
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (isLiked) "Unlike post" else "Like post",
                        tint = if (isLiked) NeonMagenta else MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "${post.likes.size}",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(12.dp))
                IconButton(
                    onClick = onCommentClick,
                    modifier = Modifier.testTag("comment_post_button_${post.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "Comments",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "${post.commentsCount}",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            if (post.caption.isNotBlank()) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                            append("@${post.creatorUsername} ")
                        }
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                            append(post.caption)
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                )
            } else {
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    type: EngagementItemType,
    itemId: String,
    repository: SocialRepository,
    currentProfile: UserProfile?,
    onDismiss: () -> Unit,
    onFeedback: (String, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var comments by remember { mutableStateOf<List<CommentItem>>(emptyList()) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var commentText by remember { mutableStateOf("") }
    var posting by remember { mutableStateOf(false) }

    LaunchedEffect(type, itemId) {
        loadError = null
        repository.observeComments(type, itemId)
            .catch { err ->
                loadError = err.unwrapFirestoreMessage("Could not load comments.")
            }
            .collect { list ->
                comments = list
            }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 280.dp, max = 520.dp)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = if (type == EngagementItemType.REEL) "Reel Comments" else "Post Comments",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = SubtleOutline)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    loadError != null -> {
                        Text(
                            text = loadError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    comments.isEmpty() -> {
                        Text(
                            text = "No comments yet. Start the conversation!",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(comments, key = { it.id }) { comment ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    UserAvatar(
                                        photoUrl = comment.photoUrl,
                                        username = comment.username,
                                        size = 32.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "@${comment.username}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ElectricCyan
                                        )
                                        Text(
                                            text = comment.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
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
                    .padding(vertical = 8.dp)
            ) {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { if (it.length <= 300) commentText = it },
                    placeholder = { Text("Add a comment...") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input_field")
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    enabled = !posting && commentText.isNotBlank(),
                    onClick = {
                        posting = true
                        scope.launch {
                            val res = repository.addComment(type, itemId, commentText, currentProfile)
                            posting = false
                            res.onSuccess {
                                commentText = ""
                            }.onFailure { err ->
                                onFeedback(err.unwrapFirestoreMessage("Could not add comment."), true)
                            }
                        }
                    },
                    modifier = Modifier.testTag("send_comment_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Post comment",
                        tint = if (commentText.isNotBlank()) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
