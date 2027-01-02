package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.preferences.UserPreferences
import com.example.data.repository.KuzChatRepository
import com.example.data.repository.signOut
import com.example.data.util.UiState
import com.example.ui.components.PostAnnouncementDialog
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.CallsTabScreen
import com.example.ui.screens.ChannelDetailScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatInfoScreen
import com.example.ui.screens.ChatsTabScreen
import com.example.ui.screens.CommunitiesTabScreen
import com.example.ui.screens.GetVerifiedScreen
import com.example.ui.screens.GroupCallScreen
import com.example.ui.screens.IncomingCallOverlay
import com.example.ui.screens.IncomingGroupCallOverlay
import com.example.ui.screens.NewChatScreen
import com.example.ui.screens.PhoneSetupScreen
import com.example.ui.screens.SavedContactsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StarredMessagesScreen
import com.example.ui.screens.UpdatesTabScreen
import com.example.ui.theme.EnglishStrings
import com.example.ui.theme.KuzChatTheme
import com.example.ui.theme.LocalStrings
import com.example.ui.viewmodel.ChannelDetailViewModel
import com.example.ui.viewmodel.ChatDetailViewModel
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

sealed interface KuzScreen {
    data object Home : KuzScreen
    data class ChatDetail(val chatId: String) : KuzScreen
    data class ChatInfo(val chatId: String) : KuzScreen
    data class ChannelDetail(val channelId: String) : KuzScreen
    data object SavedContacts : KuzScreen
    data class NewChat(val startInGroupMode: Boolean = false) : KuzScreen
    data object Starred : KuzScreen
    data object Settings : KuzScreen
    data object BackupRestore : KuzScreen
    data object AdminDashboard : KuzScreen
    data object GetVerified : KuzScreen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefs = remember(context) { UserPreferences(context.applicationContext) }
            val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = "system")
            val wallpaperStyle by prefs.wallpaperStyle.collectAsStateWithLifecycle(initialValue = "classic")

            CompositionLocalProvider(LocalStrings provides EnglishStrings) {
                KuzChatTheme(themeMode = themeMode) {
                    AppContent(
                        preferences = prefs,
                        themeMode = themeMode,
                        wallpaperStyle = wallpaperStyle,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppContent(
    preferences: UserPreferences,
    themeMode: String,
    wallpaperStyle: String,
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedKuzApp(
                currentUserId = user.uid,
                preferences = preferences,
                themeMode = themeMode,
                wallpaperStyle = wallpaperStyle,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedKuzApp(
    currentUserId: String,
    preferences: UserPreferences,
    themeMode: String,
    wallpaperStyle: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalStrings.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val mainViewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                MainViewModel(KuzChatRepository(db), preferences, currentUserId)
            }
        },
    )

    val profilesState by mainViewModel.profilesState.collectAsStateWithLifecycle()
    val settingsState by mainViewModel.settingsState.collectAsStateWithLifecycle()
    val contactsState by mainViewModel.contactsState.collectAsStateWithLifecycle()
    val channelsState by mainViewModel.channelsState.collectAsStateWithLifecycle()
    val chatsState by mainViewModel.chatRowsState.collectAsStateWithLifecycle()
    val statusesState by mainViewModel.statusesState.collectAsStateWithLifecycle()
    val callsState by mainViewModel.callsState.collectAsStateWithLifecycle()
    val starredState by mainViewModel.starredState.collectAsStateWithLifecycle()
    val announcementsState by mainViewModel.announcementsState.collectAsStateWithLifecycle()
    val myVerificationRequestsState by mainViewModel.myVerificationRequestsState.collectAsStateWithLifecycle()
    val allVerificationRequestsState by mainViewModel.allVerificationRequestsState.collectAsStateWithLifecycle()
    val incomingCalls by mainViewModel.incomingCallsState.collectAsStateWithLifecycle()
    val incomingGroupCalls by mainViewModel.incomingGroupCallsState.collectAsStateWithLifecycle()
    val adminGroupsState by mainViewModel.adminGroupsState.collectAsStateWithLifecycle()
    val bannedNumbersState by mainViewModel.bannedNumbersState.collectAsStateWithLifecycle()
    val phoneSetupBusy by mainViewModel.phoneSetupBusy.collectAsStateWithLifecycle()
    val phoneSetupError by mainViewModel.phoneSetupError.collectAsStateWithLifecycle()
    val toastMsg by mainViewModel.toastMessage.collectAsStateWithLifecycle()
    val activeCall by mainViewModel.activeCall.collectAsStateWithLifecycle()
    val activeGroupCall by mainViewModel.activeGroupCall.collectAsStateWithLifecycle()
    val lastBackupAt by mainViewModel.lastBackupAt.collectAsStateWithLifecycle()
    val backupBusy by mainViewModel.backupBusy.collectAsStateWithLifecycle()
    val backupStatus by mainViewModel.backupStatus.collectAsStateWithLifecycle()

    LaunchedEffect(toastMsg) {
        toastMsg?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            mainViewModel.clearToast()
        }
    }

    var currentScreen by remember { mutableStateOf<KuzScreen>(KuzScreen.Home) }
    var desktopSelectedChatId by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var overflowExpanded by remember { mutableStateOf(false) }
    var showPostAnnouncementDialog by remember { mutableStateOf(false) }

    val allProfiles = (profilesState as? UiState.Success)?.data.orEmpty()
    val allSavedContacts = (contactsState as? UiState.Success)?.data.orEmpty()
    val allChatsCount = (chatsState as? UiState.Success)?.data?.size ?: 0
    val myProfile = allProfiles.firstOrNull { it.uid == currentUserId }
    val mySettings = (settingsState as? UiState.Success)?.data
    val allStarred = (starredState as? UiState.Success)?.data.orEmpty()
    val canPostAnnouncements = mainViewModel.isAdmin || myProfile?.verified == true

    // Mandatory Phone Number Registration right after Google Sign-In
    if (profilesState is UiState.Success && myProfile != null && myProfile.phoneNumber.isBlank()) {
        PhoneSetupScreen(
            displayName = myProfile.displayName,
            phoneWasBanned = myProfile.phoneBanned,
            isSubmitting = phoneSetupBusy,
            errorMessage = phoneSetupError,
            onSavePhone = { cc, local -> mainViewModel.registerPhoneNumber(cc, local) },
            onSignOut = {
                mainViewModel.setOfflineBeforeSignOut()
                signOut(credentialManager, scope)
            },
        )
        return
    }

    // Full-screen Active 1-to-1 WebRTC Call overlay
    activeCall?.let { session ->
        ActiveCallScreen(
            session = session,
            currentUserId = currentUserId,
            onEndCall = { duration -> mainViewModel.endCall(duration) },
        )
        return
    }

    // Full-screen Active Multi-Participant Group Call overlay
    activeGroupCall?.let { session ->
        GroupCallScreen(
            session = session,
            currentUserId = currentUserId,
            allProfiles = allProfiles,
            onLeaveCall = { duration -> mainViewModel.leaveGroupCall(duration) },
        )
        return
    }

    // Full-screen Incoming 1-to-1 Call ringing overlay
    incomingCalls.firstOrNull()?.let { incoming ->
        IncomingCallOverlay(
            call = incoming,
            onAccept = { mainViewModel.acceptIncomingCall(incoming) },
            onDecline = { mainViewModel.declineIncomingCall(incoming) },
        )
        return
    }

    // Full-screen Incoming Group Call ringing overlay
    incomingGroupCalls.firstOrNull()?.let { incomingGroup ->
        IncomingGroupCallOverlay(
            call = incomingGroup,
            onJoin = { mainViewModel.joinGroupCall(incomingGroup) },
            onDecline = { mainViewModel.declineGroupCall(incomingGroup) },
        )
        return
    }

    if (showPostAnnouncementDialog) {
        PostAnnouncementDialog(
            canPostFree = canPostAnnouncements,
            onDismiss = { showPostAnnouncementDialog = false },
            onPost = { title, body, priority ->
                mainViewModel.postAnnouncement(title, body, priority) {
                    showPostAnnouncementDialog = false
                }
            },
            onOpenGetVerified = {
                showPostAnnouncementDialog = false
                currentScreen = KuzScreen.GetVerified
            },
        )
    }

    when (val screen = currentScreen) {
        is KuzScreen.ChatDetail -> {
            val chatVm: ChatDetailViewModel = viewModel(
                key = "${currentUserId}_${screen.chatId}",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        ChatDetailViewModel(KuzChatRepository(db), currentUserId, screen.chatId)
                    }
                },
            )
            ChatDetailScreen(
                viewModel = chatVm,
                myProfile = myProfile,
                allProfiles = allProfiles,
                starredMessages = allStarred,
                wallpaperStyle = wallpaperStyle,
                onSetWallpaper = { mainViewModel.setWallpaperStyle(it) },
                onBack = { currentScreen = KuzScreen.Home },
                onOpenInfo = { chatId -> currentScreen = KuzScreen.ChatInfo(chatId) },
                onStartCall = { peerId, peerName, color, type ->
                    mainViewModel.startCall(peerId, peerName, color, type)
                },
            )
        }

        is KuzScreen.ChatInfo -> {
            val row = (chatsState as? UiState.Success)?.data?.firstOrNull { it.chat.id == screen.chatId }
            if (row == null) {
                currentScreen = KuzScreen.Home
            } else {
                ChatInfoScreen(
                    currentUserId = currentUserId,
                    row = row,
                    allProfiles = allProfiles,
                    onBack = { currentScreen = KuzScreen.ChatDetail(screen.chatId) },
                    onToggleMute = { mainViewModel.toggleMute(row.chat.id, row.pref) },
                    onTogglePin = { mainViewModel.togglePin(row.chat.id, row.pref) },
                    onToggleArchive = { mainViewModel.toggleArchive(row.chat.id, row.pref) },
                    onStartCall = { peerId, peerName, color, type ->
                        mainViewModel.startCall(peerId, peerName, color, type)
                    },
                    onUpdateGroup = { title, desc -> mainViewModel.updateGroupInfo(row.chat.id, title, desc) },
                    onLeaveGroup = {
                        mainViewModel.leaveGroup(row.chat) { currentScreen = KuzScreen.Home }
                    },
                    onDeleteChat = {
                        mainViewModel.deleteChat(row.chat.id) { currentScreen = KuzScreen.Home }
                    },
                )
            }
        }

        is KuzScreen.ChannelDetail -> {
            val channel = (channelsState as? UiState.Success)?.data?.firstOrNull { it.id == screen.channelId }
            if (channel == null) {
                currentScreen = KuzScreen.Home
            } else {
                val channelVm: ChannelDetailViewModel = viewModel(
                    key = "${currentUserId}_ch_${screen.channelId}",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                            ChannelDetailViewModel(KuzChatRepository(db), currentUserId, screen.channelId)
                        }
                    },
                )
                ChannelDetailScreen(
                    channel = channel,
                    viewModel = channelVm,
                    myProfile = myProfile,
                    onBack = { currentScreen = KuzScreen.Home },
                )
            }
        }

        KuzScreen.SavedContacts -> {
            SavedContactsScreen(
                currentUserId = currentUserId,
                allProfiles = allProfiles,
                contactsState = contactsState,
                onBack = { currentScreen = KuzScreen.Home },
                onSaveContact = { name, phone, notes -> mainViewModel.saveContact(name, phone, notes) },
                onUpdateContact = { id, name, phone, notes -> mainViewModel.updateContact(id, name, phone, notes) },
                onDeleteContact = { mainViewModel.deleteContact(it) },
                onChatWithPeer = { peer ->
                    mainViewModel.openDirectChat(peer) { chatId ->
                        currentScreen = KuzScreen.ChatDetail(chatId)
                    }
                },
                onStartCall = { peerId, peerName, color, type ->
                    mainViewModel.startCall(peerId, peerName, color, type)
                },
            )
        }

        is KuzScreen.NewChat -> {
            NewChatScreen(
                currentUserId = currentUserId,
                profilesState = profilesState,
                contactsState = contactsState,
                startInGroupMode = screen.startInGroupMode,
                isAdmin = mainViewModel.isAdmin,
                onBack = { currentScreen = KuzScreen.Home },
                onSelectSelfChat = {
                    mainViewModel.openSelfChat { chatId ->
                        currentScreen = KuzScreen.ChatDetail(chatId)
                    }
                },
                onOpenSavedContacts = { currentScreen = KuzScreen.SavedContacts },
                onSelectPeer = { peer ->
                    mainViewModel.openDirectChat(peer) { chatId ->
                        currentScreen = KuzScreen.ChatDetail(chatId)
                    }
                },
                onStartCall = { peerId, peerName, color, type ->
                    mainViewModel.startCall(peerId, peerName, color, type)
                },
                onCreateGroup = { title, desc, members ->
                    mainViewModel.createGroup(title, desc, members) { chatId ->
                        currentScreen = KuzScreen.ChatDetail(chatId)
                    }
                },
            )
        }

        KuzScreen.Starred -> {
            StarredMessagesScreen(
                starredState = starredState,
                onBack = { currentScreen = KuzScreen.Home },
                onOpenChat = { chatId -> currentScreen = KuzScreen.ChatDetail(chatId) },
            )
        }

        KuzScreen.Settings -> {
            SettingsScreen(
                myProfile = myProfile,
                settings = mySettings,
                currentThemeMode = themeMode,
                currentWallpaper = wallpaperStyle,
                isAdmin = mainViewModel.isAdmin,
                onBack = { currentScreen = KuzScreen.Home },
                onOpenSavedContacts = { currentScreen = KuzScreen.SavedContacts },
                onOpenBackupRestore = { currentScreen = KuzScreen.BackupRestore },
                onOpenGetVerified = { currentScreen = KuzScreen.GetVerified },
                onOpenAdminPanel = { currentScreen = KuzScreen.AdminDashboard },
                onUpdateProfile = { name, about, photoUrl -> mainViewModel.updateProfile(name, about, photoUrl) },
                onSetThemeMode = { mainViewModel.setThemeMode(it) },
                onSetWallpaper = { mainViewModel.setWallpaperStyle(it) },
                onToggleReadReceipts = { mainViewModel.updatePrivacyToggle(readReceipts = it) },
                onToggleLastSeen = { mainViewModel.updatePrivacyToggle(lastSeenVisible = it) },
                onToggleNotifications = { mainViewModel.updatePrivacyToggle(notifications = it) },
                onSignOut = {
                    mainViewModel.setOfflineBeforeSignOut()
                    signOut(credentialManager, scope)
                },
            )
        }

        KuzScreen.BackupRestore -> {
            BackupRestoreScreen(
                chatsCount = allChatsCount,
                savedContactsCount = allSavedContacts.size,
                lastBackupAt = lastBackupAt,
                isBusy = backupBusy,
                statusMessage = backupStatus,
                onBack = { currentScreen = KuzScreen.Settings },
                onPrepareBackupJson = { onReady -> mainViewModel.prepareBackupJson(onReady) },
                onRestoreBackupJson = { json -> mainViewModel.restoreBackupJson(json) },
                onReportError = { msg -> mainViewModel.showToast(msg) },
            )
        }

        KuzScreen.GetVerified -> {
            GetVerifiedScreen(
                myProfile = myProfile,
                myRequestsState = myVerificationRequestsState,
                onBack = { currentScreen = KuzScreen.Home },
                onSubmitRequest = { plan, ref, onSuccess ->
                    mainViewModel.submitVerificationRequest(plan, ref, onSuccess)
                },
                onCancelRequest = { id -> mainViewModel.cancelVerificationRequest(id) },
            )
        }

        KuzScreen.AdminDashboard -> {
            AdminDashboardScreen(
                profilesState = profilesState,
                channelsState = channelsState,
                statusesState = statusesState,
                announcementsState = announcementsState,
                verificationRequestsState = allVerificationRequestsState,
                groupsState = adminGroupsState,
                bannedNumbersState = bannedNumbersState,
                onBack = { currentScreen = KuzScreen.Home },
                onPostAnnouncement = { title, body, priority, onSuccess ->
                    mainViewModel.postAnnouncement(title, body, priority, onSuccess)
                },
                onDeleteAnnouncement = { id -> mainViewModel.deleteAnnouncement(id) },
                onApproveVerification = { req -> mainViewModel.approveVerificationRequest(req) },
                onRejectVerification = { id -> mainViewModel.rejectVerificationRequest(id) },
                onToggleUserVerified = { uid, currentlyVerified ->
                    mainViewModel.setUserVerifiedByAdmin(uid, !currentlyVerified)
                },
                onToggleGroupSuspended = { chatId, suspended, reason ->
                    mainViewModel.setGroupSuspended(chatId, suspended, reason)
                },
                onDeleteGroup = { chatId -> mainViewModel.deleteChat(chatId) },
                onBanPhoneNumber = { phone, reason, originalUserId ->
                    mainViewModel.banScamPhoneNumber(phone, reason, originalUserId)
                },
                onUnbanPhoneNumber = { digits -> mainViewModel.unbanPhoneNumber(digits) },
            )
        }

        KuzScreen.Home -> {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp
                val useSplitPane = maxWidth >= 840.dp
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = when (selectedTab) {
                                        1 -> strings.tabUpdates
                                        2 -> strings.tabCommunities
                                        3 -> strings.tabCalls
                                        else -> strings.appName
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedTab == 0) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            actions = {
                                if (mainViewModel.isAdmin) {
                                    IconButton(
                                        onClick = { currentScreen = KuzScreen.NewChat(startInGroupMode = selectedTab == 2) },
                                        modifier = Modifier.testTag("top_new_chat_button"),
                                    ) {
                                        Icon(Icons.Outlined.GroupAdd, contentDescription = strings.newGroup)
                                    }
                                } else {
                                    IconButton(
                                        onClick = { currentScreen = KuzScreen.NewChat(startInGroupMode = false) },
                                        modifier = Modifier.testTag("top_new_chat_button"),
                                    ) {
                                        Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = strings.newChat)
                                    }
                                }
                                Box {
                                    IconButton(
                                        onClick = { overflowExpanded = true },
                                        modifier = Modifier.testTag("overflow_menu_button"),
                                    ) {
                                        Icon(Icons.Filled.MoreVert, contentDescription = "More")
                                    }
                                    DropdownMenu(
                                        expanded = overflowExpanded,
                                        onDismissRequest = { overflowExpanded = false },
                                    ) {
                                        if (mainViewModel.isAdmin) {
                                            DropdownMenuItem(
                                                text = { Text(strings.newGroup) },
                                                leadingIcon = { Icon(Icons.Outlined.GroupAdd, null) },
                                                onClick = {
                                                    overflowExpanded = false
                                                    currentScreen = KuzScreen.NewChat(startInGroupMode = true)
                                                },
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text(strings.savedContacts) },
                                            leadingIcon = { Icon(Icons.Outlined.Contacts, null) },
                                            onClick = {
                                                overflowExpanded = false
                                                currentScreen = KuzScreen.SavedContacts
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.starredMessages) },
                                            leadingIcon = { Icon(Icons.Outlined.StarBorder, null) },
                                            onClick = {
                                                overflowExpanded = false
                                                currentScreen = KuzScreen.Starred
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    if (canPostAnnouncements) "Post Announcement (Free)"
                                                    else "Post Announcement (Verified)"
                                                )
                                            },
                                            leadingIcon = { Icon(Icons.Outlined.Campaign, null) },
                                            onClick = {
                                                overflowExpanded = false
                                                showPostAnnouncementDialog = true
                                            },
                                            modifier = Modifier.testTag("overflow_post_announcement_item"),
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.getVerified) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Filled.Verified,
                                                    null,
                                                    tint = androidx.compose.ui.graphics.Color(0xFF1D9BF0),
                                                )
                                            },
                                            onClick = {
                                                overflowExpanded = false
                                                currentScreen = KuzScreen.GetVerified
                                            },
                                            modifier = Modifier.testTag("overflow_get_verified_item"),
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.settings) },
                                            leadingIcon = { Icon(Icons.Outlined.Settings, null) },
                                            onClick = {
                                                overflowExpanded = false
                                                currentScreen = KuzScreen.Settings
                                            },
                                        )
                                        if (mainViewModel.isAdmin) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        strings.adminPanel,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Filled.AdminPanelSettings,
                                                        null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                    )
                                                },
                                                onClick = {
                                                    overflowExpanded = false
                                                    currentScreen = KuzScreen.AdminDashboard
                                                },
                                                modifier = Modifier.testTag("overflow_admin_panel_item"),
                                            )
                                        }
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                        )
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets.navigationBars,
                            ) {
                                val navItems = listOf(
                                    Triple(0, strings.tabChats, Icons.Filled.ChatBubble to Icons.Outlined.ChatBubbleOutline),
                                    Triple(1, strings.tabUpdates, Icons.Filled.RadioButtonChecked to Icons.Outlined.RadioButtonChecked),
                                    Triple(2, strings.tabCommunities, Icons.Filled.Groups to Icons.Outlined.Groups),
                                    Triple(3, strings.tabCalls, Icons.Filled.Call to Icons.Outlined.Call),
                                )
                                navItems.forEach { (idx, label, icons) ->
                                    NavigationBarItem(
                                        selected = selectedTab == idx,
                                        onClick = { selectedTab = idx },
                                        icon = {
                                            Icon(
                                                imageVector = if (selectedTab == idx) icons.first else icons.second,
                                                contentDescription = label,
                                            )
                                        },
                                        label = { Text(label, maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        ),
                                        modifier = Modifier.testTag("nav_tab_$idx"),
                                    )
                                }
                            }
                        }
                    },
                    floatingActionButton = {
                        FloatingActionButton(
                            onClick = {
                                currentScreen = KuzScreen.NewChat(startInGroupMode = selectedTab == 2 && mainViewModel.isAdmin)
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.testTag("main_fab"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddComment,
                                contentDescription = strings.newChat,
                            )
                        }
                    },
                ) { padding ->
                    Row(modifier = Modifier.fillMaxSize().padding(padding)) {
                        if (useNavRail) {
                            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                val navItems = listOf(
                                    Triple(0, strings.tabChats, Icons.Filled.ChatBubble to Icons.Outlined.ChatBubbleOutline),
                                    Triple(1, strings.tabUpdates, Icons.Filled.RadioButtonChecked to Icons.Outlined.RadioButtonChecked),
                                    Triple(2, strings.tabCommunities, Icons.Filled.Groups to Icons.Outlined.Groups),
                                    Triple(3, strings.tabCalls, Icons.Filled.Call to Icons.Outlined.Call),
                                )
                                navItems.forEach { (idx, label, icons) ->
                                    NavigationRailItem(
                                        selected = selectedTab == idx,
                                        onClick = { selectedTab = idx },
                                        icon = {
                                            Icon(
                                                imageVector = if (selectedTab == idx) icons.first else icons.second,
                                                contentDescription = label,
                                            )
                                        },
                                        label = { Text(label) },
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = if (useSplitPane && selectedTab == 0) {
                                Modifier.width(360.dp).fillMaxHeight()
                            } else {
                                Modifier.weight(1f).fillMaxSize()
                            },
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            when (selectedTab) {
                                0 -> ChatsTabScreen(
                                    currentUserId = currentUserId,
                                    chatsState = chatsState,
                                    allProfiles = allProfiles,
                                    savedContacts = allSavedContacts,
                                    announcementsState = announcementsState,
                                    canPostAnnouncements = canPostAnnouncements,
                                    isAdmin = mainViewModel.isAdmin,
                                    searchQuery = searchQuery,
                                    onSearchQueryChange = { searchQuery = it },
                                    onOpenChat = { chatId ->
                                        if (useSplitPane) {
                                            desktopSelectedChatId = chatId
                                        } else {
                                            currentScreen = KuzScreen.ChatDetail(chatId)
                                        }
                                    },
                                    onSelectPeer = { peer ->
                                        mainViewModel.openDirectChat(peer) { chatId ->
                                            if (useSplitPane) {
                                                desktopSelectedChatId = chatId
                                            } else {
                                                currentScreen = KuzScreen.ChatDetail(chatId)
                                            }
                                        }
                                    },
                                    onStartCall = { peerId, peerName, color, type ->
                                        mainViewModel.startCall(peerId, peerName, color, type)
                                    },
                                    onNewChatClick = { currentScreen = KuzScreen.NewChat(false) },
                                    onNewGroupClick = { currentScreen = KuzScreen.NewChat(true) },
                                    onOpenSelfChat = {
                                        mainViewModel.openSelfChat { chatId ->
                                            if (useSplitPane) {
                                                desktopSelectedChatId = chatId
                                            } else {
                                                currentScreen = KuzScreen.ChatDetail(chatId)
                                            }
                                        }
                                    },
                                    onOpenPostAnnouncement = { showPostAnnouncementDialog = true },
                                    onDeleteAnnouncement = { mainViewModel.deleteAnnouncement(it) },
                                    onTogglePin = { mainViewModel.togglePin(it.chat.id, it.pref) },
                                    onToggleArchive = { mainViewModel.toggleArchive(it.chat.id, it.pref) },
                                    onToggleMute = { mainViewModel.toggleMute(it.chat.id, it.pref) },
                                    onDeleteChat = {
                                        if (desktopSelectedChatId == it.chat.id) desktopSelectedChatId = null
                                        mainViewModel.deleteChat(it.chat.id)
                                    },
                                )
                                1 -> UpdatesTabScreen(
                                    currentUserId = currentUserId,
                                    myProfile = myProfile,
                                    isAdmin = mainViewModel.isAdmin,
                                    statusesState = statusesState,
                                    channelsState = channelsState,
                                    onPostStatus = { text, hex, type, uri ->
                                        mainViewModel.postStatus(text, hex, type, uri)
                                    },
                                    onMarkViewed = { mainViewModel.markStatusViewed(it) },
                                    onDeleteStatus = { mainViewModel.deleteStatus(it) },
                                    onOpenChannel = { channelId ->
                                        currentScreen = KuzScreen.ChannelDetail(channelId)
                                    },
                                    onCreateChannel = { name, desc ->
                                        mainViewModel.createChannel(name, desc) { channelId ->
                                            currentScreen = KuzScreen.ChannelDetail(channelId)
                                        }
                                    },
                                    onToggleFollowChannel = { mainViewModel.toggleFollowChannel(it) },
                                )
                                2 -> CommunitiesTabScreen(
                                    chatsState = chatsState,
                                    isAdmin = mainViewModel.isAdmin,
                                    onOpenChat = { chatId ->
                                        if (useSplitPane) {
                                            selectedTab = 0
                                            desktopSelectedChatId = chatId
                                        } else {
                                            currentScreen = KuzScreen.ChatDetail(chatId)
                                        }
                                    },
                                    onCreateGroup = { currentScreen = KuzScreen.NewChat(startInGroupMode = true) },
                                )
                                else -> CallsTabScreen(
                                    currentUserId = currentUserId,
                                    callsState = callsState,
                                    profilesState = profilesState,
                                    contactsState = contactsState,
                                    onOpenSavedContacts = { currentScreen = KuzScreen.SavedContacts },
                                    onStartCall = { peerId, peerName, color, type ->
                                        mainViewModel.startCall(peerId, peerName, color, type)
                                    },
                                    onStartGroupCall = { title, uids, type ->
                                        mainViewModel.startGroupCall(title, uids, type)
                                    },
                                    onDeleteCall = { mainViewModel.deleteCall(it) },
                                )
                            }
                        }

                        // WhatsApp Desktop style split-pane detail view for wide windows & Windows PC runtimes
                        if (useSplitPane && selectedTab == 0) {
                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                val selectedId = desktopSelectedChatId
                                if (selectedId != null) {
                                    val splitChatVm: ChatDetailViewModel = viewModel(
                                        key = "${currentUserId}_split_${selectedId}",
                                        factory = viewModelFactory {
                                            initializer {
                                                val app = checkNotNull(this[APPLICATION_KEY])
                                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                                ChatDetailViewModel(KuzChatRepository(db), currentUserId, selectedId)
                                            }
                                        },
                                    )
                                    ChatDetailScreen(
                                        viewModel = splitChatVm,
                                        myProfile = myProfile,
                                        allProfiles = allProfiles,
                                        starredMessages = allStarred,
                                        wallpaperStyle = wallpaperStyle,
                                        onSetWallpaper = { mainViewModel.setWallpaperStyle(it) },
                                        onBack = { desktopSelectedChatId = null },
                                        onOpenInfo = { chatId -> currentScreen = KuzScreen.ChatInfo(chatId) },
                                        onStartCall = { peerId, peerName, color, type ->
                                            mainViewModel.startCall(peerId, peerName, color, type)
                                        },
                                    )
                                } else {
                                    Surface(
                                        modifier = Modifier.fillMaxSize(),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize().padding(32.dp),
                                            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                                modifier = Modifier.size(64.dp),
                                            )
                                            Spacer(Modifier.height(16.dp))
                                            Text(
                                                text = strings.appName,
                                                style = MaterialTheme.typography.headlineMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                text = "Select a chat on the left to start messaging on your wide screen.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    }
}
