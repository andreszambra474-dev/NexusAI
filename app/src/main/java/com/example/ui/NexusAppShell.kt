package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.attemptAutoSignIn
import com.example.data.onGoogleSignInClicked
import com.example.data.signOutGoogle
import com.example.domain.AiTool
import com.example.ui.screens.AgentChatScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DocumentDesignerScreen
import com.example.ui.screens.HomeWelcomeScreen
import com.example.ui.screens.ImageStudioScreen
import com.example.ui.screens.PlansScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.viewmodel.NexusViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

enum class NexusTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Inicio", Icons.Filled.Home, Icons.Outlined.Home),
    CHAT("chat", "Agente", Icons.Filled.SmartToy, Icons.Outlined.SmartToy),
    TOOLS("tools", "Herramientas", Icons.Filled.Build, Icons.Outlined.Build),
    IMAGE("image", "Imagen IA", Icons.Filled.Image, Icons.Outlined.Image),
    PLANS("plans", "Planes", Icons.Filled.WorkspacePremium, Icons.Outlined.WorkspacePremium)
}

@Composable
fun NexusAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestSession by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isGuestSession = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null && !isGuestSession) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = { /* Stay on AuthScreen */ },
                scope = scope
            )
        }
    }

    val activeUser = currentUser
    if (activeUser == null && !isGuestSession) {
        AuthScreen(
            onGoogleAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onContinueAsGuest = { isGuestSession = true }
        )
    } else {
        val sessionKey = activeUser?.uid ?: "guest_session"
        androidx.compose.runtime.key(sessionKey) {
            val nexusViewModel: NexusViewModel = viewModel(
                key = sessionKey,
                factory = NexusViewModel.provideFactory(
                    context = context,
                    currentUserId = activeUser?.uid,
                    userEmail = activeUser?.email.orEmpty(),
                    userDisplayName = activeUser?.displayName.orEmpty()
                )
            )
            NexusMainShell(
                viewModel = nexusViewModel,
                onTriggerGoogleSignIn = {
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                        onAuthError = { msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        },
                        scope = scope
                    )
                },
                onSignOut = {
                    if (activeUser != null) {
                        signOutGoogle(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = {
                                currentUser = null
                                isGuestSession = false
                            }
                        )
                    } else {
                        isGuestSession = false
                    }
                }
            )
        }
    }
}

@Composable
private fun NexusMainShell(
    viewModel: NexusViewModel,
    onTriggerGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var currentTab by rememberSaveable { mutableStateOf(NexusTab.HOME) }
    var selectedTool by remember { mutableStateOf<AiTool?>(null) }
    var openImageEditorMode by rememberSaveable { mutableStateOf(false) }
    var showDocumentDesigner by rememberSaveable { mutableStateOf(false) }

    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val selectedPlan by viewModel.selectedPlan.collectAsStateWithLifecycle()
    val welcomeImageState by viewModel.welcomeImageState.collectAsStateWithLifecycle()
    val chatSessions by viewModel.chatSessions.collectAsStateWithLifecycle()
    val activeChatId by viewModel.activeChatId.collectAsStateWithLifecycle()
    val activeAgentRole by viewModel.activeAgentRole.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isAgentTyping by viewModel.isAgentTyping.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val toolGenState by viewModel.toolGenState.collectAsStateWithLifecycle()
    val savedCreations by viewModel.savedCreations.collectAsStateWithLifecycle()
    val imageStudioState by viewModel.imageStudioState.collectAsStateWithLifecycle()
    val editorSourceBitmap by viewModel.editorSourceBitmap.collectAsStateWithLifecycle()
    val statusToast by viewModel.statusToast.collectAsStateWithLifecycle()
    val liveCallState by viewModel.liveCallState.collectAsStateWithLifecycle()
    val selectedLiveVoice by viewModel.selectedLiveVoice.collectAsStateWithLifecycle()
    val documentDesignerState by viewModel.documentDesignerState.collectAsStateWithLifecycle()
    val selectedDocStyle by viewModel.selectedDocStyle.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusToast) {
        val msg = statusToast
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusToast()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        NexusTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    currentTab = tab
                                    showDocumentDesigner = false
                                    if (tab != NexusTab.TOOLS) {
                                        selectedTool = null
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ElectricCyan.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        NexusTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    currentTab = tab
                                    showDocumentDesigner = false
                                    if (tab != NexusTab.TOOLS) {
                                        selectedTool = null
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (showDocumentDesigner) {
                        DocumentDesignerScreen(
                            state = documentDesignerState,
                            selectedStyle = selectedDocStyle,
                            onSelectStyle = viewModel::selectDocumentStyle,
                            onGenerateDocument = viewModel::generateDesignedDocument,
                            onUpdateDocument = viewModel::updateDesignedDocument,
                            onExportPdf = { uri -> viewModel.exportDocumentPdf(context, uri) },
                            onSharePdf = { viewModel.shareDocumentPdf(context) },
                            onExportWord = { uri -> viewModel.exportDocumentWord(context, uri) },
                            onBack = { showDocumentDesigner = false }
                        )
                    } else when (currentTab) {
                        NexusTab.HOME -> HomeWelcomeScreen(
                            isGuest = viewModel.isGuest,
                            userProfile = userProfile,
                            selectedPlan = selectedPlan,
                            welcomeImageState = welcomeImageState,
                            recentCreations = savedCreations,
                            onRegenerateWelcomeImage = {
                                viewModel.generateOrLoadWelcomeImage(forceRegenerate = true)
                            },
                            onSignInWithGoogleRequested = onTriggerGoogleSignIn,
                            onSignOutRequested = onSignOut,
                            onOpenAgentChat = { currentTab = NexusTab.CHAT },
                            onOpenTool = { tool ->
                                viewModel.resetToolState()
                                selectedTool = tool
                                currentTab = NexusTab.TOOLS
                            },
                            onOpenImageStudio = { editMode ->
                                openImageEditorMode = editMode
                                currentTab = NexusTab.IMAGE
                            },
                            onOpenDocumentDesigner = { showDocumentDesigner = true },
                            onOpenPlans = { currentTab = NexusTab.PLANS }
                        )

                        NexusTab.CHAT -> AgentChatScreen(
                            activeAgentRole = activeAgentRole,
                            sessions = chatSessions,
                            activeChatId = activeChatId,
                            messages = messages,
                            streamingReply = streamingReply,
                            isAgentTyping = isAgentTyping,
                            chatError = chatError,
                            liveCallState = liveCallState,
                            selectedLiveVoice = selectedLiveVoice,
                            onSelectLiveVoice = viewModel::selectLiveVoice,
                            onStartLiveCall = viewModel::startLiveCall,
                            onStopLiveCall = viewModel::stopLiveCall,
                            onDismissLiveError = viewModel::dismissLiveCallError,
                            onSelectAgentRole = viewModel::selectAgentRole,
                            onNewChat = viewModel::startNewChat,
                            onSelectSession = viewModel::selectChatSession,
                            onDeleteSession = viewModel::deleteChatSession,
                            onSendMessage = viewModel::sendMessageToAgent,
                            onNotifyCopied = {
                                Toast.makeText(context, "Copiado al portapapeles", Toast.LENGTH_SHORT).show()
                            }
                        )

                        NexusTab.TOOLS -> ToolsHubScreen(
                            selectedTool = selectedTool,
                            toolGenState = toolGenState,
                            savedCreations = savedCreations,
                            onSelectTool = { tool ->
                                viewModel.resetToolState()
                                selectedTool = tool
                            },
                            onCloseTool = {
                                viewModel.resetToolState()
                                selectedTool = null
                            },
                            onOpenDocumentDesigner = { showDocumentDesigner = true },
                            onRunTool = viewModel::runAiTool,
                            onSaveCreation = viewModel::saveToolOutput,
                            onToggleFavorite = viewModel::toggleCreationFavorite,
                            onDeleteCreation = viewModel::deleteCreation,
                            onNotifyCopied = {
                                Toast.makeText(context, "Texto copiado", Toast.LENGTH_SHORT).show()
                            }
                        )

                        NexusTab.IMAGE -> ImageStudioScreen(
                            initialEditMode = openImageEditorMode,
                            imageStudioState = imageStudioState,
                            editorSourceBitmap = editorSourceBitmap,
                            onEnhancePrompt = viewModel::enhancePrompt,
                            onGenerateImage = viewModel::generateStudioImage,
                            onImagePickedUri = { uri ->
                                viewModel.loadEditorImageFromUri(context, uri)
                            },
                            onSendToEditor = { bmp ->
                                viewModel.setEditorSourceBitmap(bmp)
                                openImageEditorMode = true
                            },
                            onEditImage = viewModel::editStudioImage,
                            onSaveToGallery = viewModel::saveCurrentStudioImageToGallery
                        )

                        NexusTab.PLANS -> PlansScreen(
                            currentPlan = selectedPlan,
                            isGuest = viewModel.isGuest,
                            onSelectPlan = viewModel::selectPlan,
                            onRequestGoogleSignIn = onTriggerGoogleSignIn
                        )
                    }
                }
            }
        }
    }
}
