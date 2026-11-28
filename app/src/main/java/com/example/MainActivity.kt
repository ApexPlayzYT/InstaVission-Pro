package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.SocialRepository
import com.example.data.authStateFlow
import com.example.firebase.UiState
import com.example.firebase.configureAppCheck
import com.example.model.CreateContentType
import com.example.model.EngagementItemType
import com.example.model.PostItem
import com.example.model.ReelItem
import com.example.model.StoryItem
import com.example.model.UserProfile
import com.example.ui.components.CommentsBottomSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatInboxScreen
import com.example.ui.screens.ChatRoomScreen
import com.example.ui.screens.ConnectedProfileScreen
import com.example.ui.screens.CreateContentScreen
import com.example.ui.screens.EditProfileScreen
import com.example.ui.screens.FollowListsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PostDetailPagerScreen
import com.example.ui.screens.ProfileReelsPagerScreen
import com.example.ui.screens.ReelsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StoryViewerScreen
import com.example.ui.screens.UserSearchScreen
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.InstaVissionTheme
import com.example.ui.theme.MidnightSurface
import com.example.viewmodel.SocialViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            InstaVissionTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation()
                }
            }
        }
    }
}

@Composable
fun AppNavigation() {
    var showSplash by remember { mutableStateOf(true) }
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    if (showSplash) {
        SplashScreen(onFinished = { showSplash = false })
    } else {
        val user = currentUser
        if (user == null) {
            AuthScreen(onAuthSuccess = {})
        } else {
            key(user.uid) {
                AuthenticatedAppShell(user = user)
            }
        }
    }
}

private enum class MainTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    REELS(R.string.nav_reels, Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_reels"),
    CREATE(R.string.nav_create, Icons.Rounded.AddBox, Icons.Outlined.AddBox, "nav_create"),
    CHAT(R.string.nav_chat, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_chat"),
    PROFILE(R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
}

private sealed interface OverlayDestination {
    data object UserSearch : OverlayDestination
    data class StoryViewer(val stories: List<StoryItem>) : OverlayDestination
    data class CreatorProfile(val userId: String) : OverlayDestination
    data class ChatRoom(val peerUserId: String, val peerUsername: String) : OverlayDestination
    data class EditProfile(val profile: UserProfile) : OverlayDestination
    data class FollowLists(val userId: String, val username: String, val initialTab: Int) : OverlayDestination
    data class PostPager(val posts: List<PostItem>, val initialIndex: Int) : OverlayDestination
    data class ReelPager(val reels: List<ReelItem>, val initialIndex: Int, val title: String) : OverlayDestination
}

@Composable
private fun AuthenticatedAppShell(user: FirebaseUser) {
    val context = LocalContext.current
    val repository = remember(context) {
        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
        SocialRepository(FirebaseFirestore.getInstance(dbId))
    }
    val viewModel: SocialViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                SocialViewModel(
                    repository = SocialRepository(FirebaseFirestore.getInstance(dbId)),
                    currentUserId = user.uid
                )
            }
        }
    )

    LaunchedEffect(user.uid) {
        viewModel.ensureProfile(user)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    var lastErrorSnackbar by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.feedback.collect { event ->
            lastErrorSnackbar = event.isError
            snackbarHostState.showSnackbar(event.message)
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var createInitialType by remember { mutableStateOf(CreateContentType.POST) }
    var focusedReelId by remember { mutableStateOf<String?>(null) }
    val overlayStack = remember { mutableStateListOf<OverlayDestination>() }
    var activeCommentSheet by remember { mutableStateOf<Pair<EngagementItemType, String>?>(null) }

    val currentProfileState by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val currentProfile = (currentProfileState as? UiState.Success)?.data
    val followingIds = currentProfile?.following ?: emptyList()

    fun pushOverlay(dest: OverlayDestination) {
        overlayStack.add(dest)
    }

    fun popOverlay() {
        if (overlayStack.isNotEmpty()) {
            overlayStack.removeAt(overlayStack.lastIndex)
        }
    }

    val topOverlay = overlayStack.lastOrNull()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = if (lastErrorSnackbar) CoralError else MidnightSurface,
                    contentColor = if (lastErrorSnackbar) Color.Black else Color.White
                )
            }
        },
        bottomBar = {
            if (topOverlay == null) {
                BoxWithConstraints {
                    if (maxWidth < 600.dp) {
                        NavigationBar(
                            containerColor = MidnightSurface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            MainTab.entries.forEachIndexed { index, tab ->
                                val selected = selectedTab == index
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (index == 2) createInitialType = CreateContentType.POST
                                        if (index != 1) focusedReelId = null
                                        selectedTab = index
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.titleRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.titleRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ElectricCyan,
                                        selectedTextColor = ElectricCyan,
                                        indicatorColor = ElectricCyan.copy(alpha = 0.14f)
                                    ),
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val useRail = maxWidth >= 600.dp && topOverlay == null

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MidnightSurface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        MainTab.entries.forEachIndexed { index, tab ->
                            val selected = selectedTab == index
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (index == 2) createInitialType = CreateContentType.POST
                                    if (index != 1) focusedReelId = null
                                    selectedTab = index
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ElectricCyan.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (topOverlay) {
                        null -> {
                            when (MainTab.entries[selectedTab]) {
                                MainTab.HOME -> HomeScreen(
                                    viewModel = viewModel,
                                    onAddStoryTap = {
                                        createInitialType = CreateContentType.STORY
                                        selectedTab = 2
                                    },
                                    onOpenFullReel = { reelId ->
                                        focusedReelId = reelId
                                        selectedTab = 1
                                    },
                                    onOpenSearch = { pushOverlay(OverlayDestination.UserSearch) },
                                    onOpenStoryGroup = { stories ->
                                        pushOverlay(OverlayDestination.StoryViewer(stories))
                                    },
                                    onOpenComments = { type, id -> activeCommentSheet = type to id },
                                    onOpenCreatorProfile = { uid ->
                                        pushOverlay(OverlayDestination.CreatorProfile(uid))
                                    }
                                )
                                MainTab.REELS -> ReelsScreen(
                                    viewModel = viewModel,
                                    initialReelId = focusedReelId,
                                    onOpenComments = { type, id -> activeCommentSheet = type to id },
                                    onCreatorClick = { uid ->
                                        pushOverlay(OverlayDestination.CreatorProfile(uid))
                                    }
                                )
                                MainTab.CREATE -> CreateContentScreen(
                                    viewModel = viewModel,
                                    initialType = createInitialType,
                                    onPublished = { publishedType ->
                                        selectedTab = if (publishedType == CreateContentType.REEL) 1 else 0
                                    }
                                )
                                MainTab.CHAT -> ChatInboxScreen(
                                    viewModel = viewModel,
                                    onOpenChat = { peerId, peerName ->
                                        pushOverlay(OverlayDestination.ChatRoom(peerId, peerName))
                                    }
                                )
                                MainTab.PROFILE -> ConnectedProfileScreen(
                                    viewModel = viewModel,
                                    targetUserId = null,
                                    onBack = null,
                                    onEditProfile = { prof ->
                                        pushOverlay(OverlayDestination.EditProfile(prof))
                                    },
                                    onOpenFollowLists = { uid, name, tab ->
                                        pushOverlay(OverlayDestination.FollowLists(uid, name, tab))
                                    },
                                    onOpenPostPager = { posts, idx ->
                                        pushOverlay(OverlayDestination.PostPager(posts, idx))
                                    },
                                    onOpenReelPager = { reels, idx, title ->
                                        pushOverlay(OverlayDestination.ReelPager(reels, idx, title))
                                    },
                                    onOpenChat = { peerId, peerName ->
                                        pushOverlay(OverlayDestination.ChatRoom(peerId, peerName))
                                    }
                                )
                            }
                        }

                        is OverlayDestination.UserSearch -> UserSearchScreen(
                            viewModel = viewModel,
                            onCreatorTap = { uid -> pushOverlay(OverlayDestination.CreatorProfile(uid)) },
                            onBack = ::popOverlay
                        )

                        is OverlayDestination.StoryViewer -> StoryViewerScreen(
                            stories = topOverlay.stories,
                            currentUserId = viewModel.currentUserId,
                            followingIds = followingIds,
                            onToggleFollow = viewModel::toggleFollow,
                            onClose = ::popOverlay
                        )

                        is OverlayDestination.CreatorProfile -> ConnectedProfileScreen(
                            viewModel = viewModel,
                            targetUserId = topOverlay.userId,
                            onBack = ::popOverlay,
                            onEditProfile = { prof -> pushOverlay(OverlayDestination.EditProfile(prof)) },
                            onOpenFollowLists = { uid, name, tab ->
                                pushOverlay(OverlayDestination.FollowLists(uid, name, tab))
                            },
                            onOpenPostPager = { posts, idx ->
                                pushOverlay(OverlayDestination.PostPager(posts, idx))
                            },
                            onOpenReelPager = { reels, idx, title ->
                                pushOverlay(OverlayDestination.ReelPager(reels, idx, title))
                            },
                            onOpenChat = { peerId, peerName ->
                                pushOverlay(OverlayDestination.ChatRoom(peerId, peerName))
                            }
                        )

                        is OverlayDestination.ChatRoom -> ChatRoomScreen(
                            viewModel = viewModel,
                            peerUserId = topOverlay.peerUserId,
                            peerUsername = topOverlay.peerUsername,
                            onBack = ::popOverlay
                        )

                        is OverlayDestination.EditProfile -> EditProfileScreen(
                            viewModel = viewModel,
                            initialProfile = topOverlay.profile,
                            onBack = ::popOverlay
                        )

                        is OverlayDestination.FollowLists -> FollowListsScreen(
                            viewModel = viewModel,
                            profileUserId = topOverlay.userId,
                            profileUsername = topOverlay.username,
                            initialTab = topOverlay.initialTab,
                            onUserTap = { uid -> pushOverlay(OverlayDestination.CreatorProfile(uid)) },
                            onBack = ::popOverlay
                        )

                        is OverlayDestination.PostPager -> PostDetailPagerScreen(
                            viewModel = viewModel,
                            posts = topOverlay.posts,
                            initialIndex = topOverlay.initialIndex,
                            onOpenComments = { type, id -> activeCommentSheet = type to id },
                            onCreatorClick = { uid -> pushOverlay(OverlayDestination.CreatorProfile(uid)) },
                            onBack = ::popOverlay
                        )

                        is OverlayDestination.ReelPager -> ProfileReelsPagerScreen(
                            viewModel = viewModel,
                            reels = topOverlay.reels,
                            initialIndex = topOverlay.initialIndex,
                            onOpenComments = { type, id -> activeCommentSheet = type to id },
                            onCreatorClick = { uid -> pushOverlay(OverlayDestination.CreatorProfile(uid)) },
                            onBack = ::popOverlay
                        )
                    }
                }
            }
        }
    }

    activeCommentSheet?.let { (type, itemId) ->
        CommentsBottomSheet(
            type = type,
            itemId = itemId,
            repository = repository,
            currentProfile = currentProfile,
            onDismiss = { activeCommentSheet = null },
            onFeedback = { msg, err -> viewModel.emitFeedback(msg, err) }
        )
    }
}
