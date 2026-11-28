package com.saura.madhav

import com.saura.madhav.R
import com.saura.madhav.ui.theme.*
import android.Manifest
import android.app.Activity
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.saura.madhav.ui.theme.MadhavTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MadhavTheme {
                var loggedIn by remember {
                    mutableStateOf(FirebaseAuth.getInstance().currentUser != null)
                }
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(Modifier.padding(innerPadding)) {
                        if (loggedIn) {
                            HomeScreen(onLogout = {
                                FirebaseAuth.getInstance().signOut()
                                loggedIn = false
                            })
                        } else {
                            LoginScreen(onLoggedIn = { loggedIn = true })
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onLogout: () -> Unit) {
    val context = LocalContext.current
    val email = FirebaseAuth.getInstance().currentUser?.email ?: ""
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var sessions by remember { mutableStateOf(listOf<ChatSession>()) }
    var currentSession by remember { mutableStateOf<ChatSession?>(null) }
    val chatInteractions = remember { mutableStateListOf<ChatInteraction>() }
    var isViewingSavedHistory by remember { mutableStateOf(false) }
    var folders by remember { mutableStateOf(listOf("All", "Recent", "Favorites", "Studies", "Work")) }
    var selectedFolder by remember { mutableStateOf("All") }

    var menuExpanded by remember { mutableStateOf(false) }
    val activeState = remember { mutableStateOf(false) }
    val speakingState = remember { mutableStateOf(false) }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var sessionToMove by remember { mutableStateOf<ChatSession?>(null) }
    var sessionToRename by remember { mutableStateOf<ChatSession?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showContactDialog by remember { mutableStateOf(false) }

    fun saveCurrentChat() {
        val session = currentSession ?: return
        if (chatInteractions.isEmpty()) return
        session.messages.clear()
        session.messages.addAll(chatInteractions)
        if (session.title == "New Chat" || session.title.isBlank()) {
            val firstQuery = session.messages.firstOrNull { it.query.isNotBlank() }?.query ?: "Chat"
            session.title = if (firstQuery.length > 28) firstQuery.take(28) + "..." else firstQuery
        }
        ChatStorage.saveSession(context, session)
        ChatStorage.setLastActiveSessionId(context, session.id)
        sessions = ChatStorage.getAllSessions(context)
    }

    fun refreshSessions() {
        val loaded = ChatStorage.getAllSessions(context)
        loaded.filter { it.messages.isEmpty() }.forEach { ChatStorage.deleteSession(context, it.id) }
        sessions = ChatStorage.getAllSessions(context)
        folders = ChatStorage.getFolders(context)

        currentSession = ChatSession(
            id = java.util.UUID.randomUUID().toString(),
            title = "New Chat",
            updatedAt = System.currentTimeMillis(),
            folder = "Recent"
        )
        chatInteractions.clear()
        isViewingSavedHistory = false
    }

    LaunchedEffect(Unit) {
        refreshSessions()
    }

    fun createNewChat(folder: String = if (selectedFolder != "All") selectedFolder else "Recent") {
        saveCurrentChat()
        currentSession = ChatSession(
            id = java.util.UUID.randomUUID().toString(),
            title = "New Chat",
            updatedAt = System.currentTimeMillis(),
            folder = folder
        )
        chatInteractions.clear()
        isViewingSavedHistory = false
        sessions = ChatStorage.getAllSessions(context)
    }

    fun switchToSession(session: ChatSession) {
        saveCurrentChat()
        currentSession = session
        ChatStorage.setLastActiveSessionId(context, session.id)
        chatInteractions.clear()
        chatInteractions.addAll(session.messages)
        isViewingSavedHistory = true
        scope.launch { drawerState.close() }
    }

    fun deleteSession(sessionId: String) {
        ChatStorage.deleteSession(context, sessionId)
        if (currentSession?.id == sessionId) {
            chatInteractions.clear()
            currentSession = ChatSession(
                id = java.util.UUID.randomUUID().toString(),
                title = "New Chat",
                updatedAt = System.currentTimeMillis(),
                folder = if (selectedFolder != "All") selectedFolder else "Recent"
            )
            isViewingSavedHistory = false
            sessions = ChatStorage.getAllSessions(context)
        } else {
            sessions = ChatStorage.getAllSessions(context)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MadhavSurface,
                drawerContentColor = Color.White,
                modifier = Modifier.width(320.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MadhavIconImage(modifier = Modifier.size(32.dp).clip(CircleShape))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("MADHAV", color = MadhavGold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("Chat Folders & History", color = MadhavTextSecondary, fontSize = 11.sp)
                            }
                        }
                        IconButton(onClick = { scope.launch { drawerState.close() } }) {
                            Text("✕", color = Color.White, fontSize = 16.sp)
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = {
                            createNewChat()
                            scope.launch { drawerState.close() }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MadhavCardBg,
                            contentColor = MadhavGold
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MadhavGold.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("➕ ", fontSize = 15.sp)
                            Text("New chat", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Text("FOLDERS", color = MadhavGoldDark, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                    Spacer(Modifier.height(6.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(folders) { folderName ->
                            val isSelected = selectedFolder == folderName
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedFolder = folderName },
                                label = {
                                    Text(
                                        when (folderName) {
                                            "All" -> "All"
                                            "Recent" -> "📁 Recent"
                                            "Favorites" -> "⭐ Favorites"
                                            else -> "📁 $folderName"
                                        },
                                        fontSize = 11.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MadhavGold,
                                    selectedLabelColor = MadhavDark,
                                    containerColor = MadhavGold.copy(alpha = 0.2f),
                                    labelColor = Color.White
                                )
                            )
                        }
                        item {
                            FilterChip(
                                selected = false,
                                onClick = { showNewFolderDialog = true },
                                label = { Text("+ Folder", fontSize = 11.sp, color = MadhavGold) },
                                colors = FilterChipDefaults.filterChipColors(containerColor = MadhavGold.copy(alpha = 0.15f))
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MadhavGold.copy(alpha = 0.2f))
                    Spacer(Modifier.height(10.dp))

                    val filteredSessions = if (selectedFolder == "All") sessions else sessions.filter { it.folder == selectedFolder }

                    Text(
                        text = if (selectedFolder == "All") "ALL CHATS (${filteredSessions.size})" else "$selectedFolder (${filteredSessions.size})",
                        color = MadhavTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp
                    )

                    Spacer(Modifier.height(8.dp))

                    if (filteredSessions.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("No chats in this folder.", color = Color.Gray, fontSize = 13.sp)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredSessions) { session ->
                                val isActiveSession = session.id == currentSession?.id
                                var itemMenuExpanded by remember { mutableStateOf(false) }

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { switchToSession(session) },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isActiveSession) MadhavOrangeDark else MadhavCardBg
                                    ),
                                    border = if (isActiveSession) androidx.compose.foundation.BorderStroke(1.2.dp, MadhavGold) else null,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(if (session.folder == "Favorites") "⭐" else "💬", fontSize = 14.sp)
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = session.title,
                                                color = if (isActiveSession) MadhavGold else Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = if (isActiveSession) FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(ChatStorage.formatTimestamp(session.updatedAt), color = Color.Gray, fontSize = 10.sp)
                                                if (session.folder != "Recent" && session.folder != "All") {
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("• ${session.folder}", color = MadhavGold, fontSize = 10.sp)
                                                }
                                            }
                                        }

                                        Box {
                                            IconButton(
                                                onClick = { itemMenuExpanded = true },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Text("⋮", color = Color.Gray, fontSize = 16.sp)
                                            }
                                            DropdownMenu(
                                                expanded = itemMenuExpanded,
                                                onDismissRequest = { itemMenuExpanded = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text(if (session.folder == "Favorites") "Remove from Favorites" else "⭐ Add to Favorites") },
                                                    onClick = {
                                                        itemMenuExpanded = false
                                                        val targetFolder = if (session.folder == "Favorites") "Recent" else "Favorites"
                                                        ChatStorage.updateSessionFolder(context, session.id, targetFolder)
                                                        sessions = ChatStorage.getAllSessions(context)
                                                        if (currentSession?.id == session.id) currentSession?.folder = targetFolder
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("📁 Move to Folder...") },
                                                    onClick = {
                                                        itemMenuExpanded = false
                                                        sessionToMove = session
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("✏️ Rename") },
                                                    onClick = {
                                                        itemMenuExpanded = false
                                                        sessionToRename = session
                                                        renameText = session.title
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("🗑️ Delete", color = Color(0xFFFF5252)) },
                                                    onClick = {
                                                        itemMenuExpanded = false
                                                        deleteSession(session.id)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = Color(0x3300E5FF))
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(email, color = Color(0xFF8FD8EA), fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = onLogout) {
                            Text("Logout", color = Color(0xFFFF5252), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(MadhavBackground, MadhavSurface)))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.size(40.dp))

                MadhavTopBarLogo(isActive = activeState.value, isSpeaking = speakingState.value)

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MadhavGold.copy(alpha = 0.15f))
                            .border(1.dp, MadhavGold.copy(alpha = 0.25f), CircleShape)
                    ) {
                        Text("⋮", color = MadhavGold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(MadhavSurface)
                    ) {
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("➕ ", fontSize = 15.sp)
                                    Text("New Chat", color = MadhavGold, fontWeight = FontWeight.Bold)
                                }
                            },
                            onClick = {
                                menuExpanded = false
                                createNewChat()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("📁 ", fontSize = 15.sp)
                                    Text("Chat Folders & History", color = Color.White)
                                }
                            },
                            onClick = {
                                menuExpanded = false
                                scope.launch { drawerState.open() }
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("⭐ ", fontSize = 15.sp)
                                    Text("Favorites", color = Color.White)
                                }
                            },
                            onClick = {
                                menuExpanded = false
                                selectedFolder = "Favorites"
                                scope.launch { drawerState.open() }
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("✏️ ", fontSize = 15.sp)
                                    Text("Rename Current Chat", color = Color.White)
                                }
                            },
                            onClick = {
                                menuExpanded = false
                                currentSession?.let {
                                    sessionToRename = it
                                    renameText = it.title
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("📁 ", fontSize = 15.sp)
                                    Text("Move to Folder", color = Color.White)
                                }
                            },
                            onClick = {
                                menuExpanded = false
                                sessionToMove = currentSession
                            }
                        )

                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("🗑️ ", fontSize = 15.sp)
                                    Text("Clear Current Chat", color = Color(0xFFFF5252))
                                }
                            },
                            onClick = {
                                menuExpanded = false
                                currentSession?.id?.let { deleteSession(it) }
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("📧 ", fontSize = 15.sp)
                                    Text("Contact", color = Color.White)
                                }
                            },
                            onClick = {
                                menuExpanded = false
                                showContactDialog = true
                            }
                        )
                        HorizontalDivider(color = Color(0x3300E5FF))
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("🚪 ", fontSize = 15.sp)
                                    Text("Logout", color = Color(0xFFFF5252))
                                }
                            },
                            onClick = {
                                menuExpanded = false
                                onLogout()
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp)
            ) {
                VoiceBox(
                    chatInteractions = chatInteractions,
                    active = activeState,
                    speaking = speakingState,
                    showFullHistory = isViewingSavedHistory,
                    onBackToCleanView = { createNewChat() },
                    onNewInteractionStarted = { isViewingSavedHistory = false },
                    onChatUpdated = { saveCurrentChat() }
                )
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create New Folder", color = Color.White) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    placeholder = { Text("Folder name (e.g. Science, College)") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newFolderName.isNotBlank()) {
                            ChatStorage.addFolder(context, newFolderName)
                            folders = ChatStorage.getFolders(context)
                            selectedFolder = newFolderName.trim()
                            newFolderName = ""
                        }
                        showNewFolderDialog = false
                    }
                ) { Text("Create", color = Color(0xFF00E5FF)) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel", color = Color.Gray) }
            },
            containerColor = Color(0xFF06264F)
        )
    }

    if (sessionToRename != null) {
        val s = sessionToRename!!
        AlertDialog(
            onDismissRequest = { sessionToRename = null },
            title = { Text("Rename Chat", color = Color.White) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameText.isNotBlank()) {
                            ChatStorage.updateSessionTitle(context, s.id, renameText)
                            sessions = ChatStorage.getAllSessions(context)
                            if (currentSession?.id == s.id) currentSession?.title = renameText.trim()
                        }
                        sessionToRename = null
                    }
                ) { Text("Save", color = Color(0xFF00E5FF)) }
            },
            dismissButton = {
                TextButton(onClick = { sessionToRename = null }) { Text("Cancel", color = Color.Gray) }
            },
            containerColor = Color(0xFF06264F)
        )
    }

    if (sessionToMove != null) {
        val s = sessionToMove!!
        AlertDialog(
            onDismissRequest = { sessionToMove = null },
            title = { Text("Move to Folder", color = Color.White) },
            text = {
                Column {
                    folders.filter { it != "All" }.forEach { f ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    ChatStorage.updateSessionFolder(context, s.id, f)
                                    sessions = ChatStorage.getAllSessions(context)
                                    if (currentSession?.id == s.id) currentSession?.folder = f
                                    sessionToMove = null
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (f == "Favorites") "⭐" else "📁", fontSize = 16.sp)
                            Spacer(Modifier.width(10.dp))
                            Text(f, color = Color.White, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { sessionToMove = null }) { Text("Cancel", color = Color.Gray) }
            },
            containerColor = Color(0xFF06264F)
        )
    }

    if (showContactDialog) {
        val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
        AlertDialog(
            onDismissRequest = { showContactDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("📧 ", fontSize = 20.sp)
                    Text("Contact Us", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "For support, feedback, or queries, feel free to reach out:",
                        color = Color.LightGray,
                        fontSize = 13.sp
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0x3300E5FF),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x2200E5FF)),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Text(
                            "saurabhranjan158@gmail.com",
                            color = MadhavGold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = android.net.Uri.parse("mailto:saurabhranjan158@gmail.com")
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            context.startActivity(intent)
                        } catch (_: Exception) {}
                        showContactDialog = false
                    }
                ) {
                    Text("Send Email", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        clipboardManager.setText(androidx.compose.ui.text.AnnotatedString("saurabhranjan158@gmail.com"))
                        showContactDialog = false
                    }
                ) {
                    Text("Copy Email", color = Color.LightGray)
                }
            },
            containerColor = Color(0xFF06264F)
        )
    }


}

data class CommandResult(
    val reply: String,
    val actionText: String? = null,
    val onAction: (() -> Unit)? = null,
    val turnOffMadhav: Boolean = false,
    val requiresContactPermission: Boolean = false,
    val requiresCallPermission: Boolean = false,
    val phoneCallUri: android.net.Uri? = null,
    val stopSpeaking: Boolean = false,
    val madhavResponse: MadhavResponse? = null
)

data class MadhavResponse(
    val spokenText: String,
    val displayText: String,
    val grammarTip: String? = null,
    val isMath: Boolean = false,
    val isSong: Boolean = false,
    val songTitle: String? = null,
    val movieName: String? = null,
    val sources: List<WebSearchResult> = emptyList()
)

data class ChatInteraction(
    val id: Long,
    val query: String,
    var response: MadhavResponse? = null
)

fun createImageUri(context: Context): android.net.Uri? {
    val contentValues = android.content.ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "madhav_capture_${System.currentTimeMillis()}.jpg")
        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
    }
    return context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
}

fun isStopCommand(command: String): Boolean {
    val text = command.lowercase(Locale.getDefault()).trim()
    val pattern = Regex(
        """^(?:(?:hey|ok|hi)\s+madhav\s+)?(?:please\s+)?(stop|stop it|stop speaking|stop talking|madhav stop|stop madhav|band karo|ruk jao)[.!?]*$""",
        RegexOption.IGNORE_CASE
    )
    return pattern.containsMatchIn(text)
}

fun isTurnOffCommand(command: String): Boolean {
    val text = command.lowercase(Locale.getDefault()).trim()
    val isQuestion = text.startsWith("how ") || text.startsWith("why ") || text.startsWith("what ") || text.startsWith("when ")
    if (isQuestion) return false
    return text == "turn off" || text == "turn off." ||
            text.contains("turn off madhav") || text.contains("turn off voice") ||
            text.contains("stop listening") || text.contains("exit madhav") || text.contains("close madhav") ||
            text == "stop" || text == "stop." || text == "madhav stop" || text == "stop madhav"
}

fun isRememberCommand(command: String): Boolean {
    val lower = command.lowercase(Locale.getDefault()).trim()
    if (lower.startsWith("do you remember") || lower.startsWith("did you remember") || lower.startsWith("can you remember")) {
        return false
    }
    return lower.startsWith("remember") ||
           lower.contains("remember that") ||
           lower.contains("remember this") ||
           lower.contains("keep it in your mind") ||
           lower.contains("keep in mind") ||
           lower.startsWith("memorize") ||
           (lower.contains("focus on it") && lower.contains("mind"))
}

fun isViewMemoryCommand(command: String): Boolean {
    val lower = command.lowercase(Locale.getDefault()).trim()
    return lower == "what do you remember" ||
           lower == "what do you remember?" ||
           lower.contains("show memory") ||
           lower.contains("view memory") ||
           lower.contains("what is in your memory") ||
           lower.contains("what's in your memory") ||
           lower == "show my memories" ||
           lower == "list memories"
}

fun isClearMemoryCommand(command: String): Boolean {
    val lower = command.lowercase(Locale.getDefault()).trim()
    return lower == "clear memory" ||
           lower == "clear all memory" ||
           lower == "clear all memories" ||
           lower == "forget everything" ||
           lower == "delete all memories" ||
           lower == "reset memory"
}

fun getAppIconBitmap(context: Context): android.graphics.Bitmap? {
    return try {
        val drawable = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
            ?: context.packageManager.getApplicationIcon(context.packageName)
        val w = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 128
        val h = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 128
        val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(canvas)
        bitmap
    } catch (_: Exception) {
        null
    }
}

@Composable
fun MadhavIconImage(
    modifier: Modifier = Modifier,
    contentDescription: String = "Madhav Logo"
) {
    val context = LocalContext.current
    val iconBitmap = remember(context) { getAppIconBitmap(context) }
    if (iconBitmap != null) {
        Image(
            bitmap = iconBitmap.asImageBitmap(),
            contentDescription = contentDescription,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(Color(0xFF00E5FF).copy(alpha = 0.2f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "⚡",
                fontSize = 16.sp
            )
        }
    }
}

@Composable
fun MadhavTopBarLogo(isActive: Boolean, isSpeaking: Boolean) {
    val infiniteTransition = rememberInfiniteTransition(label = "TopBarLogoAnim")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = if (isSpeaking) 1.15f else if (isActive) 1.08f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isSpeaking) 400 else if (isActive) 800 else 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "TopBarScale"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = if (isSpeaking) 0.95f else if (isActive) 0.8f else 0.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isSpeaking) 400 else if (isActive) 800 else 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "TopBarGlow"
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isSpeaking) 2500 else if (isActive) 5000 else 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "TopBarRotation"
    )

    val activeColor = if (isSpeaking) Color(0xFFFF5252) else if (isActive) Color(0xFF00E5FF) else Color(0xFF00B0FF)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(38.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize().rotate(rotation)) {
                drawCircle(
                    color = activeColor.copy(alpha = glowAlpha),
                    style = Stroke(
                        width = 1.8.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    )
                )
            }
            MadhavIconImage(
                contentDescription = "Madhav App Icon",
                modifier = Modifier
                    .size(28.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column {
            Text(
                "MADHAV",
                color = Color(0xFF00E5FF),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (isSpeaking) Color(0xFFFF5252) else if (isActive) Color(0xFF00E5FF) else Color(0xFF5BA4BD))
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isSpeaking) "EXPLAINING..." else if (isActive) "LISTENING..." else "ONLINE",
                    color = if (isSpeaking) Color(0xFFFF5252) else if (isActive) Color(0xFF00E5FF) else Color(0xFF8FD8EA),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

@Composable
fun MadhavArcReactorActivation(
    isActive: Boolean,
    isSpeaking: Boolean,
    onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ArcReactorAnim")

    val rotationOuter by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isSpeaking) 2500 else if (isActive) 5000 else 15000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ArcOuterRot"
    )

    val rotationInner by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isSpeaking) 3500 else if (isActive) 7000 else 20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ArcInnerRot"
    )

    val coreScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = if (isSpeaking) 1.15f else if (isActive) 1.08f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isSpeaking) 350 else if (isActive) 700 else 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ArcCoreScale"
    )

    val rippleProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isSpeaking) 1000 else if (isActive) 1600 else 3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ArcRipple"
    )

    val themeColor = if (isSpeaking) Color(0xFFFF5252) else if (isActive) Color(0xFF00E5FF) else Color(0xFF0091EA)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(vertical = 12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(150.dp)
                .clip(CircleShape)
                .clickable { onClick() }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = this.center
                val maxRadius = size.minDimension / 2f

                if (isActive || isSpeaking) {
                    val radius1 = 45.dp.toPx() + (maxRadius - 45.dp.toPx()) * rippleProgress
                    val alpha1 = (1f - rippleProgress).coerceIn(0f, 0.8f)
                    drawCircle(
                        color = themeColor.copy(alpha = alpha1),
                        radius = radius1,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )

                    val offsetProgress = (rippleProgress + 0.5f) % 1f
                    val radius2 = 45.dp.toPx() + (maxRadius - 45.dp.toPx()) * offsetProgress
                    val alpha2 = (1f - offsetProgress).coerceIn(0f, 0.8f)
                    drawCircle(
                        color = themeColor.copy(alpha = alpha2 * 0.7f),
                        radius = radius2,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            themeColor.copy(alpha = if (isSpeaking) 0.35f else if (isActive) 0.25f else 0.1f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxRadius
                    ),
                    radius = maxRadius,
                    center = center
                )
            }

            Canvas(modifier = Modifier.size(122.dp).rotate(rotationOuter)) {
                drawCircle(
                    color = themeColor.copy(alpha = if (isActive || isSpeaking) 0.85f else 0.3f),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(20f, 15f), 0f)
                    )
                )
            }

            Canvas(modifier = Modifier.size(98.dp).rotate(rotationInner)) {
                drawCircle(
                    color = themeColor.copy(alpha = if (isActive || isSpeaking) 0.9f else 0.4f),
                    style = Stroke(
                        width = 2.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(35f, 25f), 0f)
                    )
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(70.dp)
                    .scale(coreScale)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                themeColor.copy(alpha = 0.6f),
                                Color(0xFF010814)
                            )
                        ),
                        CircleShape
                    )
                    .border(
                        width = 2.dp,
                        color = themeColor.copy(alpha = 0.9f),
                        shape = CircleShape
                    )
            ) {
                MadhavIconImage(
                    contentDescription = "Madhav Logo Icon",
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (isActive || isSpeaking) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(20.dp)
            ) {
                val barHeights = listOf(
                    if (isSpeaking) 16 else 10,
                    if (isSpeaking) 22 else 14,
                    if (isSpeaking) 14 else 8,
                    if (isSpeaking) 24 else 16,
                    if (isSpeaking) 18 else 12,
                    if (isSpeaking) 20 else 14,
                    if (isSpeaking) 12 else 8
                )
                barHeights.forEachIndexed { i, maxH ->
                    val barHeightAnim by infiniteTransition.animateFloat(
                        initialValue = 4f,
                        targetValue = maxH.toFloat(),
                        animationSpec = infiniteRepeatable(
                            animation = tween(
                                durationMillis = if (isSpeaking) 220 + i * 40 else 400 + i * 70,
                                easing = FastOutSlowInEasing
                            ),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "BarHeight$i"
                    )
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(barHeightAnim.dp)
                            .clip(RoundedCornerShape(50))
                            .background(themeColor)
                    )
                }
            }
        } else {
            Text(
                "TAP LOGO OR BUTTON TO ACTIVATE",
                color = Color(0xFF5BA4BD),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
fun VoiceBox(
    chatInteractions: androidx.compose.runtime.snapshots.SnapshotStateList<ChatInteraction>,
    active: MutableState<Boolean> = remember { mutableStateOf(false) },
    speaking: MutableState<Boolean> = remember { mutableStateOf(false) },
    showFullHistory: Boolean = false,
    onBackToCleanView: () -> Unit = {},
    onNewInteractionStarted: () -> Unit = {},
    onChatUpdated: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var typedText by remember { mutableStateOf("") }
    var selectedImage by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var selectedDocumentUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var cameraUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var flashlightOn by remember { mutableStateOf(false) }
    var displayDimmed by remember { mutableStateOf(false) }
    var assistantVoiceVolume by remember { mutableStateOf(AssistantCapabilities.getAssistantVoiceVolume(context)) }
    var contextualAction by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var pendingCommand by remember { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }
    var currentAskJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var isAskingForNext by remember { mutableStateOf(false) }

    val handler = remember { Handler(Looper.getMainLooper()) }
    val recognizer = remember { SpeechRecognizer.createSpeechRecognizer(context) }
    val intent = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 750L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 550L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1000L)
        }
    }
    val view = LocalView.current
    SideEffect { view.keepScreenOn = active.value }

    fun listenAgain() {
        handler.postDelayed({
            if (active.value && !speaking.value && !isProcessing) {
                try {
                    recognizer.cancel()
                    recognizer.startListening(intent)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }, 100)
    }

    var isTtsReady by remember { mutableStateOf(false) }
    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.ENGLISH
                isTtsReady = true
            }
        }
        engine
    }



    fun stopSpeakingAndListen() {
        try { tts?.stop() } catch (_: Exception) {}
        speaking.value = false
        isProcessing = false
        if (active.value) {
            listenAgain()
        }
    }

    fun stopAndAskForNextQuestion() {
        currentAskJob?.cancel()
        currentAskJob = null
        try { tts?.stop() } catch (_: Exception) {}
        speaking.value = false
        isProcessing = false
        isAskingForNext = true
        active.value = true
        listenAgain()
    }

    fun speak(textToSpeak: String) {
        if (!isTtsReady) {
            speaking.value = false
            if (active.value) listenAgain()
            return
        }
        speaking.value = true
        isProcessing = false
        try {
            val volume = assistantVoiceVolume
            val params = android.os.Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume)
            }
            tts?.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, params, "madhav")
        } catch (_: Exception) {
            speaking.value = false
            if (active.value) listenAgain()
        }
    }

    val contactCallPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val readGranted = permissions[Manifest.permission.READ_CONTACTS] == true
        if (readGranted) {
            val cmd = pendingCommand
            pendingCommand = ""
            if (cmd.isNotBlank()) {
                val local = handleCommand(
                    context = context,
                    command = cmd,
                    isFlashlightOn = flashlightOn,
                    onFlashlightChanged = { flashlightOn = it },
                    isDisplayDimmed = displayDimmed,
                    onDisplayDimmedChanged = { displayDimmed = it },
                    onAssistantVolumeChanged = { assistantVoiceVolume = it }
                )
                if (local != null) {
                    val resp = local.madhavResponse ?: MadhavResponse(local.reply, local.reply, null, false)
                    speak(resp.spokenText)
                    if (local.phoneCallUri != null) {
                        try {
                            val intent = Intent(Intent.ACTION_CALL, local.phoneCallUri).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            try {
                                val intent = Intent(Intent.ACTION_DIAL, local.phoneCallUri).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                handler.post { speaking.value = true }
            }
            override fun onDone(utteranceId: String?) {
                handler.post {
                    speaking.value = false
                    if (active.value) {
                        listenAgain()
                    }
                }
            }
            override fun onError(utteranceId: String?) {
                handler.post {
                    speaking.value = false
                    if (active.value) {
                        listenAgain()
                    }
                }
            }
        })

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onError(error: Int) {
                if (active.value && !speaking.value && !isProcessing) {
                    listenAgain()
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val query = matches?.firstOrNull()?.trim() ?: return
                if (query.isBlank()) {
                    if (active.value && !speaking.value && !isProcessing) listenAgain()
                    return
                }

                onNewInteractionStarted()
                val interactionId = System.currentTimeMillis()
                chatInteractions.add(ChatInteraction(interactionId, query))
                onChatUpdated()

                val local = handleCommand(
                    context = context,
                    command = query,
                    isFlashlightOn = flashlightOn,
                    onFlashlightChanged = { flashlightOn = it },
                    isDisplayDimmed = displayDimmed,
                    onDisplayDimmedChanged = { displayDimmed = it },
                    onAssistantVolumeChanged = { assistantVoiceVolume = it }
                )

                if (local != null) {
                    if (local.requiresContactPermission || local.requiresCallPermission) {
                        pendingCommand = query
                        contactCallPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_CONTACTS,
                                Manifest.permission.CALL_PHONE
                            )
                        )
                        return
                    }
                    val resp = local.madhavResponse ?: MadhavResponse(local.reply, local.reply, null, false)
                    val idx = chatInteractions.indexOfFirst { it.id == interactionId }
                    if (idx != -1) {
                        chatInteractions[idx] = chatInteractions[idx].copy(response = resp)
                        onChatUpdated()
                    }

                    contextualAction = if (local.actionText != null && local.onAction != null) {
                        local.actionText to local.onAction
                    } else null

                    if (local.turnOffMadhav) {
                        active.value = false
                        stopSpeakingAndListen()
                    } else if (local.stopSpeaking) {
                        stopSpeakingAndListen()
                    } else {
                        speak(resp.spokenText)
                    }

                    if (local.phoneCallUri != null) {
                        try {
                            val callIntent = Intent(Intent.ACTION_CALL).apply {
                                data = local.phoneCallUri
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            context.startActivity(callIntent)
                        } catch (e: Exception) {
                            try {
                                val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                                    data = local.phoneCallUri
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                                context.startActivity(dialIntent)
                            } catch (_: Exception) {}
                        }
                    }
                } else {
                    contextualAction = null
                    isProcessing = true
                    try { recognizer.cancel() } catch (_: Exception) {}

                    currentAskJob = scope.launch {
                        val response = try {
                            askMadhav(query, selectedImage, selectedDocumentUri, context)
                        } catch (_: Exception) {
                            AssistantCapabilities.solveOfflineOrGracefully(query, context)
                        }
                        isProcessing = false
                        val idx = chatInteractions.indexOfFirst { it.id == interactionId }
                        if (idx != -1) {
                            chatInteractions[idx] = chatInteractions[idx].copy(response = response)
                            onChatUpdated()
                        }
                        speak(response.spokenText)
                    }
                }
            }
        })

        onDispose {
            currentAskJob?.cancel()
            active.value = false
            speaking.value = false
            isProcessing = false
            try { recognizer.cancel(); recognizer.destroy() } catch (_: Exception) {}
            try { tts.stop(); tts.shutdown() } catch (_: Exception) {}
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) { active.value = true; listenAgain() }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            try {
                context.contentResolver.openInputStream(it)?.use { stream ->
                    selectedImage = android.graphics.BitmapFactory.decodeStream(stream)
                    selectedDocumentUri = null
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    val documentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            selectedDocumentUri = it
            selectedImage = null
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && cameraUri != null) {
            selectedDocumentUri = cameraUri
            selectedImage = null
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            cameraUri = createImageUri(context)
            cameraUri?.let { cameraLauncher.launch(it) }
        }
    }



    val onToggleMadhav: () -> Unit = {
        if (speaking.value || isProcessing) {
            stopAndAskForNextQuestion()
        } else if (active.value) {
            active.value = false
            speaking.value = false
            isProcessing = false
            try { recognizer.cancel() } catch (_: Exception) {}
            try { tts.stop() } catch (_: Exception) {}
        } else if (ContextCompat.checkSelfPermission(context,
                Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            active.value = true
            listenAgain()
        } else {
            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 4.dp)
        ) {
            MadhavArcReactorActivation(
                isActive = active.value,
                isSpeaking = speaking.value || isProcessing,
                onClick = onToggleMadhav
            )

            Spacer(Modifier.height(10.dp))

            if (speaking.value || isProcessing) {
                Button(
                    onClick = { stopAndAskForNextQuestion() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF1744),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .height(52.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text("⏹ ", fontSize = 18.sp)
                        Text(
                            "Stop",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }
            } else {
                Button(
                    onClick = onToggleMadhav,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (active.value) MadhavOrange else MadhavOrangeLight,
                        contentColor = MadhavDark
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .height(52.dp)
                ) {
                    Text(
                        if (active.value) "🎤 Madhav Listening (Tap to turn off)" else "🎤 Turn Madhav ON",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            val visibleInteractions = if (showFullHistory) {
                chatInteractions.toList()
            } else {
                listOfNotNull(chatInteractions.lastOrNull())
            }

            if (showFullHistory && visibleInteractions.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "📜 SAVED HISTORY VIEW",
                        color = MadhavTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    TextButton(onClick = onBackToCleanView) {
                        Text("✨ Clear Front View", color = MadhavGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (visibleInteractions.isEmpty()) {
                Spacer(Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MadhavGold.copy(alpha = 0.1f))
                        .border(1.dp, MadhavGold.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("⚡ MADHAV ONLINE", color = MadhavGold, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("Ask via voice or type below to begin.", color = MadhavTextSecondary, fontSize = 12.sp)
                    }
                }
            }

            visibleInteractions.forEach { interaction ->
                if (interaction.query.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MadhavGold.copy(alpha = 0.15f)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MadhavGold.copy(alpha = 0.3f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("YOU", color = MadhavGold, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(interaction.query, color = Color.White, fontSize = 15.sp, lineHeight = 21.sp)
                        }
                    }
                }

                if (interaction.response == null && interaction.query.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MadhavSurface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MadhavGold.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MadhavGold,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "🔍 Searching live sources & thinking...",
                                color = MadhavTextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                interaction.response?.let { res ->
                    res.grammarTip?.takeIf { it.isNotBlank() }?.let { tip ->
                        Spacer(Modifier.height(10.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0x33FFC107)),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x66FFC107))
                        ) {
                            Row(modifier = Modifier.padding(12.dp)) {
                                Text("💡 ", fontSize = 16.sp)
                                Column {
                                    Text(
                                        "Grammar Tip",
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFFD54F),
                                        fontSize = 12.sp
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(tip, color = Color(0xFFFFF9C4), fontSize = 13.sp)
                                }
                            }
                        }
                    }

                    val isSongResult = res.isSong || res.displayText.contains("🎬 Movie") || res.displayText.contains("🎵 Song")
                    Spacer(Modifier.height(10.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (res.isMath) Color(0x2A00E5FF) else if (isSongResult) Color(0x35003366) else Color(0x38031A3D)
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (isSongResult) Color(0xFF00E5FF) else Color(0x4400E5FF))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(if (isSongResult) "🎵 " else "⚡ ", fontSize = 13.sp)
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (isSongResult) "SONG & MOVIE RECOGNIZED" else "MADHAV",
                                    color = Color(0xFF00E5FF),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    letterSpacing = 1.sp
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            SelectionContainer {
                                Text(
                                    res.displayText,
                                    color = Color(0xFFE1F5FE),
                                    fontSize = 14.sp,
                                    lineHeight = 22.sp
                                )
                            }
                            if (res.sources.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    "🌐 LIVE SOURCES",
                                    color = Color(0xFF00E5FF),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.8.sp
                                )
                                Spacer(Modifier.height(6.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(res.sources) { source ->
                                        Column(
                                            modifier = Modifier
                                                .widthIn(min = 150.dp, max = 220.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color(0x2200E5FF))
                                                .border(1.dp, Color(0x4400E5FF), RoundedCornerShape(10.dp))
                                                .clickable {
                                                    try {
                                                        context.startActivity(
                                                            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(source.url)).apply {
                                                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                                            }
                                                        )
                                                    } catch (_: Exception) {}
                                                }
                                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                source.sourceName,
                                                color = Color(0xFF00E5FF),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                source.title,
                                                color = Color(0xFFE1F5FE),
                                                fontSize = 11.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            if (isSongResult) {
                                val ytQuery = ((res.songTitle ?: "") + " " + (res.movieName ?: "")).ifBlank {
                                    res.displayText.lines().find { it.contains("Song:") }?.substringAfter(":")?.trim() ?: "song"
                                }
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        launchYouTubePlay(context, "$ytQuery song")
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MadhavOrange,
                                        contentColor = MadhavDark
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("▶️ Listen / Search on YouTube", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            contextualAction?.let { (buttonText, onAction) ->
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MadhavOrange,
                        contentColor = MadhavDark
                    )
                ) {
                    Text(buttonText, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(16.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        ) {
            selectedImage?.let { bmp ->
                Box(modifier = Modifier.padding(bottom = 8.dp).align(Alignment.Start)) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Selected Image",
                        modifier = Modifier
                            .size(100.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                    )
                    IconButton(
                        onClick = { selectedImage = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .background(Color.Black.copy(alpha = 0.5f), androidx.compose.foundation.shape.RoundedCornerShape(50))
                            .size(24.dp)
                    ) {
                        Text("X", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            selectedDocumentUri?.let { uri ->
                Box(modifier = Modifier.padding(bottom = 8.dp).align(Alignment.Start)) {
                    Row(
                        modifier = Modifier.background(MadhavOrange.copy(alpha = 0.2f), androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("📄", fontSize = 24.sp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = uri.lastPathSegment ?: "Document Attached",
                            color = Color.White,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        IconButton(
                            onClick = { selectedDocumentUri = null },
                            modifier = Modifier.size(24.dp).background(Color.Black.copy(alpha = 0.5f), androidx.compose.foundation.shape.RoundedCornerShape(50))
                        ) {
                            Text("X", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                shape = RoundedCornerShape(28.dp),
                color = MadhavSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MadhavOrange.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { galleryLauncher.launch("image/*") },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Text("🖼️", fontSize = 18.sp)
                    }
                    IconButton(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                cameraUri = createImageUri(context)
                                cameraUri?.let { cameraLauncher.launch(it) }
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Text("📷", fontSize = 18.sp)
                    }
                    IconButton(
                        onClick = { documentLauncher.launch("*/*") },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Text("📄", fontSize = 18.sp)
                    }
                    OutlinedTextField(
                        value = typedText,
                        onValueChange = { typedText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Ask Madhav anything...", color = Color.Gray, fontSize = 13.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        maxLines = 3
                    )
                    IconButton(
                        onClick = {
                            val text = typedText.trim()
                            if (text.isNotEmpty() || selectedImage != null || selectedDocumentUri != null) {
                                onNewInteractionStarted()
                                val interactionId = System.currentTimeMillis()
                                chatInteractions.add(ChatInteraction(interactionId, text))
                                onChatUpdated()

                                val local = handleCommand(
                                    context = context,
                                    command = text,
                                    isFlashlightOn = flashlightOn,
                                    onFlashlightChanged = { flashlightOn = it },
                                    isDisplayDimmed = displayDimmed,
                                    onDisplayDimmedChanged = { displayDimmed = it },
                                    onAssistantVolumeChanged = { assistantVoiceVolume = it }
                                )
                                if (local != null) {
                                    if (local.requiresContactPermission || local.requiresCallPermission) {
                                        pendingCommand = text
                                        contactCallPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.READ_CONTACTS,
                                                Manifest.permission.CALL_PHONE
                                            )
                                        )
                                        return@IconButton
                                    }
                                    val resp = local.madhavResponse ?: MadhavResponse(local.reply, local.reply, null, false)
                                    val idx = chatInteractions.indexOfFirst { it.id == interactionId }
                                    if (idx != -1) {
                                        chatInteractions[idx] = chatInteractions[idx].copy(
                                            response = resp
                                        )
                                        onChatUpdated()
                                    }

                                    if (local.stopSpeaking) {
                                        stopSpeakingAndListen()
                                    } else {
                                        speak(resp.spokenText)
                                    }

                                    contextualAction = if (local.actionText != null && local.onAction != null) {
                                        local.actionText to local.onAction
                                    } else null
                                    if (local.turnOffMadhav) {
                                        active.value = false
                                        stopSpeakingAndListen()
                                    }
                                    if (local.phoneCallUri != null) {
                                        try {
                                            val callIntent = Intent(Intent.ACTION_CALL).apply {
                                                data = local.phoneCallUri
                                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                            }
                                            context.startActivity(callIntent)
                                        } catch (_: Exception) {
                                            try {
                                                val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                                                    data = local.phoneCallUri
                                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                                }
                                                context.startActivity(dialIntent)
                                            } catch (_: Exception) {
                                                speak("I am unable to make the call.")
                                            }
                                        }
                                    }
                                } else {
                                    contextualAction = null
                                    scope.launch {
                                        val response = try {
                                            askMadhav(text, selectedImage, selectedDocumentUri, context)
                                        } catch (_: Exception) {
                                            AssistantCapabilities.solveOfflineOrGracefully(text, context)
                                        }
                                        val idx = chatInteractions.indexOfFirst { it.id == interactionId }
                                        if (idx != -1) {
                                            chatInteractions[idx] = chatInteractions[idx].copy(response = response)
                                            onChatUpdated()
                                        }
                                        speak(response.spokenText)
                                    }
                                }
                                typedText = ""
                            }
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MadhavOrange)
                    ) {
                        Text("➤", color = MadhavDark, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

fun openInternetSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
    } else {
        Intent(Settings.ACTION_WIFI_SETTINGS)
    }.apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            })
        } catch (_: Exception) {}
    }
}

@android.annotation.SuppressLint("MissingPermission")
fun toggleBluetooth(context: Context, enable: Boolean): String {
    return try {
        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
        val adapter = bluetoothManager?.adapter ?: return "Bluetooth not supported on this device."

        if (Build.VERSION.SDK_INT >= 33) {
            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            return "Opening Bluetooth settings so you can turn it ${if (enable) "on" else "off"}."
        }

        if (enable) {
            adapter.enable()
            "Bluetooth turned on."
        } else {
            adapter.disable()
            "Bluetooth turned off."
        }
    } catch (_: Exception) {
        try {
            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            "Opening Bluetooth settings."
        } catch (_: Exception) {
            "Could not access Bluetooth settings."
        }
    }
}

fun setFlashlight(context: Context, enable: Boolean): String {
    val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        ?: return "Camera service unavailable."
    return try {
        val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: cameraManager.cameraIdList.firstOrNull() ?: return "No flashlight hardware found on device."
        cameraManager.setTorchMode(cameraId, enable)
        if (enable) "Flashlight turned on." else "Flashlight turned off."
    } catch (e: Exception) {
        "Flashlight error: ${e.message ?: "Failed to set torch mode."}"
    }
}

fun stopMusic(context: Context): String {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        ?: return "Audio service unavailable."
    return try {
        val down = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE)
        val up = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE)
        audioManager.dispatchMediaKeyEvent(down)
        audioManager.dispatchMediaKeyEvent(up)
        "Music stopped."
    } catch (_: Exception) {
        "Could not send music stop command."
    }
}

fun findContactNumber(context: Context, name: String): String? {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
        return null
    }

    val cleanSearch = name.lowercase(Locale.getDefault()).trim()
    if (cleanSearch.isBlank()) return null

    val stopWords = setOf(
        "and", "then", "to", "the", "for", "or", "a", "an", "in", "of", "me", "my", "we", "us",
        "with", "open", "send", "chat", "message", "msg", "please", "kindly", "him", "her",
        "them", "is", "it", "this", "that", "app"
    )
    if (cleanSearch in stopWords) return null

    // 1. Try Android's built-in CONTENT_FILTER_URI for high performance and accuracy
    try {
        val filterUri = android.net.Uri.withAppendedPath(
            android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI,
            android.net.Uri.encode(cleanSearch)
        )
        val projection = arrayOf(
            android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER,
            android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
        )
        val cursor = context.contentResolver.query(filterUri, projection, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val numberIndex = it.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER)
                if (numberIndex != -1) {
                    val num = it.getString(numberIndex)
                    if (!num.isNullOrBlank()) return num
                }
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }

    // 2. Fallback to comprehensive iteration scan
    val uri = android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI
    val projection = arrayOf(
        android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER,
        android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
    )
    val cursor = context.contentResolver.query(uri, projection, null, null, null)

    var exactMatch: String? = null
    var containsMatch: String? = null
    var tokenMatch: String? = null

    val searchTokens = cleanSearch.split(Regex("\\s+")).filter { it.length > 1 }

    cursor?.use {
        val nameIndex = it.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
        val numberIndex = it.getColumnIndex(android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER)

        while (it.moveToNext()) {
            val contactName = (it.getString(nameIndex) ?: "").lowercase(Locale.getDefault())
            val number = it.getString(numberIndex) ?: continue

            if (contactName == cleanSearch) {
                exactMatch = number
                break
            }
            if (containsMatch == null && (contactName.contains(cleanSearch) || cleanSearch.contains(contactName))) {
                containsMatch = number
            }
            if (tokenMatch == null && searchTokens.isNotEmpty() && searchTokens.all { token -> contactName.contains(token) }) {
                tokenMatch = number
            }
        }
    }
    return exactMatch ?: containsMatch ?: tokenMatch
}

fun openDisplaySettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_DISPLAY_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    } catch (_: Exception) {}
}

data class ParsedTime(val hour: Int, val minute: Int, val formatted: String)

fun parseAlarmTime(text: String): ParsedTime? {
    val lower = text.lowercase(Locale.getDefault())
    val regex = Regex("""(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""")
    val match = regex.find(lower) ?: return null

    var hour = match.groupValues[1].toIntOrNull() ?: return null
    val minute = match.groupValues[2].toIntOrNull() ?: 0
    val ampm = match.groupValues[3]

    if (ampm == "pm" && hour < 12) hour += 12
    if (ampm == "am" && hour == 12) hour = 0

    if (hour !in 0..23 || minute !in 0..59) return null
    val fmt = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
    return ParsedTime(hour, minute, fmt)
}

fun setAlarm(context: Context, parsed: ParsedTime?): String {
    if (parsed == null) {
        return "I couldn't understand the alarm time. Please specify like 'set alarm for 7:30 AM'."
    }
    try {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_MESSAGE, "Madhav Alarm")
            putExtra(AlarmClock.EXTRA_HOUR, parsed.hour)
            putExtra(AlarmClock.EXTRA_MINUTES, parsed.minute)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
        return "Setting alarm for ${parsed.formatted}."
    } catch (_: Exception) {
        return "Could not open alarm settings."
    }
}

fun showAlarms(context: Context): String {
    try {
        val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
        return "Opening your alarms."
    } catch (_: Exception) {
        return "Could not open alarms."
    }
}

fun manageOrDismissAlarm(context: Context) {
    showAlarms(context)
}

fun isStopMusicCommand(command: String): Boolean {
    val text = command.lowercase(Locale.getDefault())
    return text.contains("stop music") || text.contains("pause music") ||
            text.contains("stop song") || text.contains("pause song") ||
            text.contains("band karo gana") || text.contains("gana band karo")
}

fun isFounderQuery(query: String): Boolean {
    val lower = query.lowercase(Locale.getDefault())
        .replace(Regex("[?!.,]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    return lower.contains("who is your founder") ||
            lower.contains("who is your creator") ||
            lower.contains("who made you") ||
            lower.contains("who created you") ||
            lower.contains("tumhe kisne banaya") ||
            lower.contains("who is madhav")
}

fun openAppByName(context: Context, appQuery: String): CommandResult {
    val clean = appQuery.lowercase(Locale.getDefault()).trim()
    val pm = context.packageManager
    val packages = pm.getInstalledApplications(0)

    val matched = packages.firstOrNull { pkg: android.content.pm.ApplicationInfo ->
        val label = pm.getApplicationLabel(pkg).toString().lowercase(Locale.getDefault())
        label.contains(clean) || pkg.packageName.lowercase(Locale.getDefault()).contains(clean)
    }

    if (matched != null) {
        val launchIntent = pm.getLaunchIntentForPackage(matched.packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            val appName = pm.getApplicationLabel(matched).toString()
            return CommandResult("Opening $appName.")
        }
    }

    val webIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=$clean")).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    try {
        context.startActivity(webIntent)
    } catch (_: Exception) {}
    return CommandResult("I couldn't find an installed app matching '$appQuery', so I searched the web for it.")
}

enum class MusicPlatform(
    val displayName: String,
    val packages: List<String>,
    val aliases: List<String>,
    val webSearchUrlTemplate: String?
) {
    YOUTUBE_MUSIC(
        displayName = "YouTube Music",
        packages = listOf("com.google.android.apps.youtube.music"),
        aliases = listOf("youtube music", "yt music", "ytmusic"),
        webSearchUrlTemplate = "https://music.youtube.com/search?q=%s"
    ),
    SPOTIFY(
        displayName = "Spotify",
        packages = listOf("com.spotify.music"),
        aliases = listOf("spotify"),
        webSearchUrlTemplate = "https://open.spotify.com/search/%s"
    ),
    JIOSAAVN(
        displayName = "JioSaavn",
        packages = listOf("com.jio.media.jiobeats"),
        aliases = listOf("jiosaavn", "jio saavn", "saavn"),
        webSearchUrlTemplate = "https://www.jiosaavn.com/search/song/%s"
    ),
    GAANA(
        displayName = "Gaana",
        packages = listOf("com.gaana"),
        aliases = listOf("gaana", "gana app"),
        webSearchUrlTemplate = "https://gaana.com/search/%s"
    ),
    WYNK(
        displayName = "Wynk Music",
        packages = listOf("com.bsbportal.music"),
        aliases = listOf("wynk music", "wynk"),
        webSearchUrlTemplate = "https://wynk.in/music/search?q=%s"
    ),
    AMAZON_MUSIC(
        displayName = "Amazon Music",
        packages = listOf("com.amazon.mp3"),
        aliases = listOf("amazon music", "prime music"),
        webSearchUrlTemplate = "https://music.amazon.in/search/%s"
    ),
    APPLE_MUSIC(
        displayName = "Apple Music",
        packages = listOf("com.apple.android.music"),
        aliases = listOf("apple music"),
        webSearchUrlTemplate = "https://music.apple.com/search?term=%s"
    ),
    SOUNDCLOUD(
        displayName = "SoundCloud",
        packages = listOf("com.soundcloud.android"),
        aliases = listOf("soundcloud", "sound cloud"),
        webSearchUrlTemplate = "https://soundcloud.com/search?q=%s"
    ),
    YOUTUBE(
        displayName = "YouTube",
        packages = listOf("com.google.android.youtube"),
        aliases = listOf("youtube", "you tube", "yt"),
        webSearchUrlTemplate = "https://www.youtube.com/results?search_query=%s"
    )
}

fun detectTargetPlatform(command: String): MusicPlatform? {
    val clean = command.lowercase(Locale.getDefault())
        .replace(Regex("[,!?]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    for (platform in MusicPlatform.entries) {
        for (alias in platform.aliases) {
            if (Regex("\\b${Regex.escape(alias)}\\b").containsMatchIn(clean)) {
                return platform
            }
        }
    }
    return null
}

fun isPlaySongCommand(command: String): Boolean {
    var clean = command.lowercase(Locale.getDefault())
        .replace(Regex("[,!?]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    val prefixes = listOf(
        "hey madhav ", "ok madhav ", "hi madhav ", "madhav ",
        "please ", "pls ", "can you ", "could you ", "will you "
    )
    var changed = true
    while (changed) {
        changed = false
        for (p in prefixes) {
            if (clean.startsWith(p)) {
                clean = clean.removePrefix(p).trim()
                changed = true
            }
        }
    }

    if (clean.contains("play store") || clean.contains("playstore")) return false
    if (isStopMusicCommand(clean)) return false

    val hasPlatform = detectTargetPlatform(clean) != null
    val hasMediaWord = clean.contains("song") || clean.contains("songs") ||
            clean.contains("music") || clean.contains("gaana") || clean.contains("gana") ||
            clean.contains("track") || clean.contains("audio") || clean.contains("video") ||
            clean.contains("bhajan") || clean.contains("aarti") || clean.contains("chalisa") ||
            clean.contains("mantra") || clean.contains("rap") || clean.contains("remix") ||
            clean.contains("lofi") || clean.contains("lo-fi") || clean.contains("dj")

    val hasPlayVerb = clean.startsWith("play ") ||
            clean.contains(" play ") ||
            clean.contains("playing ") ||
            (clean.startsWith("start ") && (hasPlatform || hasMediaWord)) ||
            clean.contains("chalao") ||
            clean.contains("chala do") ||
            clean.contains("bajao") ||
            clean.contains("baja do") ||
            clean.contains("sunao") ||
            clean.contains("suna do") ||
            clean.contains("lagao") ||
            clean.contains("laga do") ||
            clean.contains("listen to ")

    val isInfoQuestion = (clean.startsWith("which ") || clean.startsWith("what ") || clean.startsWith("who ") ||
            clean.startsWith("how ") || clean.startsWith("why ") || clean.startsWith("when ") || clean.startsWith("where ") ||
            clean.contains("which movie") || clean.contains("which song") || clean.contains("what song") ||
            clean.contains("identify") || clean.contains("recognize") || clean.contains("kis movie")) &&
            !hasPlatform && !clean.startsWith("play ")
    if (isInfoQuestion) return false

    val isGamePlay = (clean.contains(" game") || clean.contains("chess") || clean.contains("ludo") ||
            clean.contains("pubg") || clean.contains("bgmi") || clean.contains("free fire") ||
            clean.contains("minecraft")) && !hasPlatform && !hasMediaWord
    if (isGamePlay) return false

    return when {
        hasPlatform && hasPlayVerb -> true
        clean.startsWith("play ") -> true
        hasPlayVerb && hasMediaWord -> true
        else -> false
    }
}

fun extractSongPlayQuery(command: String, targetPlatform: MusicPlatform? = null): String {
    var q = command.lowercase(Locale.getDefault())
        .replace(Regex("[,!?]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    val leadingFillers = mutableListOf(
        "hey madhav ", "ok madhav ", "hi madhav ", "madhav ",
        "please ", "pls ", "can you ", "could you ", "will you "
    )
    val allPlatformAliases = (targetPlatform?.aliases ?: emptyList()) + MusicPlatform.entries.flatMap { it.aliases }
    for (alias in allPlatformAliases.distinct()) {
        leadingFillers.add("open $alias and ")
        leadingFillers.add("open the $alias and ")
        leadingFillers.add("go to $alias and ")
        leadingFillers.add("in $alias ")
        leadingFillers.add("on $alias ")
    }

    var changed = true
    while (changed) {
        changed = false
        for (p in leadingFillers) {
            if (q.startsWith(p)) {
                q = q.removePrefix(p).trim()
                changed = true
            }
        }
    }

    val playPrefixes = listOf("start playing ", "start ", "play the ", "play a ", "play ", "listen to ", "search and play ")
    for (p in playPrefixes) {
        if (q.startsWith(p)) {
            q = q.removePrefix(p).trim()
            break
        }
    }

    val aliasesToStrip = (targetPlatform?.aliases ?: MusicPlatform.entries.flatMap { it.aliases })
        .distinct()
        .sortedByDescending { it.length }
    for (alias in aliasesToStrip) {
        val escaped = Regex.escape(alias)
        q = q.replace(Regex("\\b(from|on|in|via|using|through|at|to|with|inside)\\s+(?:the\\s+)?$escaped(?:\\s+app)?\\b"), " ")
        q = q.replace(Regex("\\b$escaped(?:\\s+app)?\\s+(par|pe|mein|me|se|ko)\\b"), " ")
        q = q.replace(Regex("\\b$escaped(?:\\s+app)?\\b"), " ")
    }

    val trailingPatterns = listOf(
        Regex("\\bplay\\s+(karo|kar\\s*do|please|pls)?\\b"),
        Regex("\\b(chalao|chala\\s*do|bajao|baja\\s*do|sunao|suna\\s*do|lagao|laga\\s*do|karo|kar\\s*do|please|pls)\\b"),
        Regex("^par\\s+"),
        Regex("^pe\\s+")
    )
    for (regex in trailingPatterns) {
        q = q.replace(regex, " ")
    }
    q = q.replace(Regex("\\s+"), " ").trim()

    if (q.isBlank() || q == "song" || q == "songs" || q == "music" || q == "gaana" || q == "gana" || q == "a song" || q == "some music") {
        return "latest hindi songs"
    }
    return q
}

fun findInstalledPackage(pm: PackageManager, candidates: List<String>): String? {
    for (pkg in candidates) {
        if (pm.getLaunchIntentForPackage(pkg) != null) return pkg
        val exists = try {
            pm.getPackageInfo(pkg, 0)
            true
        } catch (_: Exception) {
            false
        }
        if (exists) return pkg
    }
    return null
}

fun fetchFirstYouTubeVideoId(query: String): String? {
    val encoded = java.net.URLEncoder.encode(query, "UTF-8")
    val url = URL("https://www.youtube.com/results?search_query=$encoded")
    val conn = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 1500
        readTimeout = 2000
        setRequestProperty("Accept-Encoding", "gzip")
        setRequestProperty(
            "User-Agent",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
        )
    }
    return try {
        val rawStream = conn.inputStream
        val stream = if ("gzip".equals(conn.contentEncoding, ignoreCase = true)) {
            java.util.zip.GZIPInputStream(rawStream)
        } else {
            rawStream
        }
        val rendererRegex = Regex("\"(?:videoRenderer|videoWithContextRenderer|compactVideoRenderer)\":\\{\"videoId\":\"([a-zA-Z0-9_-]{11})\"")
        val fallbackRegex = Regex("\"videoId\":\"([a-zA-Z0-9_-]{11})\"")
        val buffer = CharArray(8192)
        val sb = StringBuilder()
        var firstFallback: String? = null
        java.io.InputStreamReader(stream, Charsets.UTF_8).use { reader ->
            var read: Int
            while (reader.read(buffer).also { read = it } != -1) {
                sb.append(buffer, 0, read)
                val current = sb.toString()
                val match = rendererRegex.find(current)
                if (match != null) {
                    return match.groupValues[1]
                }
                if (firstFallback == null) {
                    firstFallback = fallbackRegex.find(current)?.groupValues?.get(1)
                }
                if (sb.length > 65536) {
                    sb.delete(0, sb.length - 4096)
                }
            }
        }
        firstFallback
    } catch (_: Exception) {
        null
    } finally {
        try { conn.disconnect() } catch (_: Exception) {}
    }
}

fun launchYouTubeMusic(context: Context, cleanQuery: String, installedPkg: String?) {
    val searchUri = android.net.Uri.parse(
        "https://music.youtube.com/search?q=${java.net.URLEncoder.encode(cleanQuery, "UTF-8")}"
    )
    if (installedPkg != null) {
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            val videoId = fetchFirstYouTubeVideoId(cleanQuery)
            val targetUri = if (videoId != null) {
                android.net.Uri.parse("https://music.youtube.com/watch?v=$videoId")
            } else {
                searchUri
            }
            withContext(Dispatchers.Main) {
                val deepLinkIntent = Intent(Intent.ACTION_VIEW, targetUri).apply {
                    setPackage(installedPkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val openedWatch = try {
                    context.startActivity(deepLinkIntent)
                    true
                } catch (_: Exception) {
                    false
                }
                if (!openedWatch) {
                    val fallbackSearchIntent = Intent(Intent.ACTION_VIEW, searchUri).apply {
                        setPackage(installedPkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    try {
                        context.startActivity(fallbackSearchIntent)
                    } catch (_: Exception) {
                        context.packageManager.getLaunchIntentForPackage(installedPkg)?.apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }?.let {
                            try { context.startActivity(it) } catch (_: Exception) {}
                        }
                    }
                }
            }
        }
    } else {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, searchUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {}
    }
}

data class MediaLaunchResult(
    val launched: Boolean,
    val appInstalled: Boolean
)

fun launchMediaOnPlatform(context: Context, query: String, platform: MusicPlatform): MediaLaunchResult {
    val cleanQuery = query.trim().ifBlank { "latest hindi songs" }
    val pm = context.packageManager
    val installedPkg = findInstalledPackage(pm, platform.packages)

    if (platform == MusicPlatform.YOUTUBE_MUSIC) {
        launchYouTubeMusic(context, cleanQuery, installedPkg)
        return MediaLaunchResult(launched = true, appInstalled = installedPkg != null)
    }

    if (installedPkg != null) {
        val playFromSearchIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            setPackage(installedPkg)
            putExtra(SearchManager.QUERY, cleanQuery)
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (playFromSearchIntent.resolveActivity(pm) != null) {
            try {
                context.startActivity(playFromSearchIntent)
                return MediaLaunchResult(launched = true, appInstalled = true)
            } catch (_: Exception) {}
        }

        val appSearchIntent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage(installedPkg)
            putExtra("query", cleanQuery)
            putExtra(SearchManager.QUERY, cleanQuery)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (appSearchIntent.resolveActivity(pm) != null) {
            try {
                context.startActivity(appSearchIntent)
                return MediaLaunchResult(launched = true, appInstalled = true)
            } catch (_: Exception) {}
        }

        val deepLinkUri: android.net.Uri? = when (platform) {
            MusicPlatform.SPOTIFY -> android.net.Uri.parse("spotify:search:${android.net.Uri.encode(cleanQuery)}")
            MusicPlatform.YOUTUBE_MUSIC -> android.net.Uri.parse(
                "https://music.youtube.com/search?q=${java.net.URLEncoder.encode(cleanQuery, "UTF-8")}"
            )
            else -> platform.webSearchUrlTemplate?.let {
                android.net.Uri.parse(String.format(it, java.net.URLEncoder.encode(cleanQuery, "UTF-8")))
            }
        }
        if (deepLinkUri != null) {
            val appViewIntent = Intent(Intent.ACTION_VIEW, deepLinkUri).apply {
                setPackage(installedPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(appViewIntent)
                return MediaLaunchResult(launched = true, appInstalled = true)
            } catch (_: Exception) {}
        }

        val launchIntent = pm.getLaunchIntentForPackage(installedPkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (launchIntent != null) {
            try {
                context.startActivity(launchIntent)
                return MediaLaunchResult(launched = true, appInstalled = true)
            } catch (_: Exception) {}
        }
    }

    val webUrl = platform.webSearchUrlTemplate?.let {
        val encoded = if (platform == MusicPlatform.SPOTIFY) {
            android.net.Uri.encode(cleanQuery)
        } else {
            java.net.URLEncoder.encode(cleanQuery, "UTF-8")
        }
        String.format(it, encoded)
    }
    if (webUrl != null) {
        val browserIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(webUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(browserIntent)
            return MediaLaunchResult(launched = true, appInstalled = false)
        } catch (_: Exception) {}
    }

    return MediaLaunchResult(launched = false, appInstalled = installedPkg != null)
}

fun launchYouTubePlay(context: Context, query: String): Boolean {
    return launchMediaOnPlatform(context, query, MusicPlatform.YOUTUBE).launched
}

fun playSongOnPlatform(context: Context, rawCommand: String): CommandResult {
    val platform = detectTargetPlatform(rawCommand) ?: MusicPlatform.YOUTUBE
    val songQuery = extractSongPlayQuery(rawCommand, platform)
    val result = launchMediaOnPlatform(context, songQuery, platform)
    val reply = when {
        result.launched && result.appInstalled -> "Playing $songQuery on ${platform.displayName}."
        result.launched && !result.appInstalled -> "${platform.displayName} app is not installed, opening ${platform.displayName} in browser for $songQuery."
        else -> "Could not open ${platform.displayName} to play $songQuery."
    }
    return CommandResult(
        reply = reply,
        actionText = "▶️ Open in ${platform.displayName}",
        onAction = { launchMediaOnPlatform(context, songQuery, platform) },
        madhavResponse = MadhavResponse(
            spokenText = reply,
            displayText = if (result.launched) "▶️ Playing $songQuery on ${platform.displayName}." else reply
        )
    )
}



fun openWhatsAppChat(context: Context, rawCommand: String): CommandResult {
    val text = rawCommand.lowercase(Locale.getDefault()).trim()
    val pm = context.packageManager

    val cleanCmd = text.replace("whats app", "whatsapp")
    val whatsappIdx = cleanCmd.indexOf("whatsapp")

    val afterWhatsapp = cleanCmd.substring(whatsappIdx + 8).trim()
    val beforeWhatsapp = cleanCmd.substring(0, whatsappIdx).trim()

    val rawQuery = if (afterWhatsapp.isNotBlank()) afterWhatsapp else beforeWhatsapp

    var target = rawQuery
    val leadingFillerRegex = Regex("""^(and|then|to|please|kindly|open|launch|start|send|a|msg|message|chat|with|dm|direct|for)\s+""")
    var previous = ""
    while (target != previous) {
        previous = target
        target = target.replace(leadingFillerRegex, "").trim()
    }
    target = target.replace(Regex("""^(to|with|a|my)\s+"""), "").trim()

    var foundNumber: String? = null
    var matchedName: String = target

    if (target.isNotBlank()) {
        val digitsOnly = target.replace(Regex("""[^\d]"""), "")
        if (digitsOnly.length >= 7 && target.replace(Regex("""[\s\-+()]"""), "").all { it.isDigit() }) {
            foundNumber = digitsOnly
            matchedName = target
        } else {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                val permMsg = "I need permission to read your contacts to find WhatsApp numbers, my friend."
                return CommandResult(
                    reply = permMsg,
                    requiresContactPermission = true,
                    madhavResponse = MadhavResponse(spokenText = permMsg, displayText = "💬 $permMsg")
                )
            }
            val num = findContactNumber(context, target)
            if (num != null) {
                foundNumber = num.replace(Regex("""[^\d]"""), "")
                matchedName = target
            }
        }
    }

    val whatsappPkg = findInstalledPackage(pm, listOf("com.whatsapp", "com.whatsapp.w4b"))

    if (foundNumber != null && foundNumber.isNotBlank()) {
        val cleanNum = if (foundNumber.length == 10) "91$foundNumber" else foundNumber
        val uri = android.net.Uri.parse("https://api.whatsapp.com/send?phone=$cleanNum")

        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            whatsappPkg?.let { setPackage(it) }
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(intent)
            val replyText = "Opening WhatsApp chat with $matchedName."
            return CommandResult(
                reply = replyText,
                actionText = "💬 Open WhatsApp",
                onAction = { try { context.startActivity(intent) } catch (_: Exception) {} },
                madhavResponse = MadhavResponse(spokenText = replyText, displayText = "💬 $replyText")
            )
        } catch (_: Exception) {}
    }

    val launchIntent = whatsappPkg?.let { pm.getLaunchIntentForPackage(it) }
        ?: Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/")).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(launchIntent)
        val replyText = if (target.isNotBlank()) "I couldn't find a WhatsApp contact for '$target', so I opened WhatsApp for you!" else "Opening WhatsApp chat for you, my friend."
        return CommandResult(
            reply = replyText,
            actionText = "💬 Open WhatsApp",
            onAction = { try { context.startActivity(launchIntent) } catch (_: Exception) {} },
            madhavResponse = MadhavResponse(spokenText = replyText, displayText = "💬 $replyText")
        )
    } catch (_: Exception) {
        return CommandResult("WhatsApp is not installed on your device, my friend.")
    }
}

fun openTelegramChat(context: Context, rawCommand: String): CommandResult {
    val text = rawCommand.lowercase(Locale.getDefault()).trim()
    val pm = context.packageManager

    val telegramIdx = text.indexOf("telegram")
    val afterTelegram = text.substring(telegramIdx + 8).trim()
    val beforeTelegram = text.substring(0, telegramIdx).trim()

    val rawQuery = if (afterTelegram.isNotBlank()) afterTelegram else beforeTelegram

    var target = rawQuery
    val leadingFillerRegex = Regex("""^(and|then|to|please|kindly|open|launch|start|send|a|msg|message|chat|with|dm|direct|for)\s+""")
    var previous = ""
    while (target != previous) {
        previous = target
        target = target.replace(leadingFillerRegex, "").trim()
    }
    target = target.replace(Regex("""^(to|with|a|my)\s+"""), "").trim()

    val telegramPkg = findInstalledPackage(pm, listOf("org.telegram.messenger", "org.telegram.messenger.web"))

    var targetHandle: String? = null
    var matchedName: String = target

    if (target.isNotBlank()) {
        if (target.startsWith("@")) {
            targetHandle = target.substring(1).trim()
            matchedName = "@$targetHandle"
        } else if (target.replace(Regex("""[\s\-+()]"""), "").all { it.isDigit() }) {
            targetHandle = "+" + target.replace(Regex("""[^\d]"""), "")
            matchedName = target
        } else {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                val num = findContactNumber(context, target)
                if (num != null) {
                    val cleanNum = num.replace(Regex("""[^\d]"""), "")
                    targetHandle = if (cleanNum.length == 10) "+91$cleanNum" else "+$cleanNum"
                    matchedName = target
                }
            }
            if (targetHandle == null) {
                targetHandle = target.replace(" ", "")
                matchedName = "@$targetHandle"
            }
        }
    }

    if (targetHandle != null && targetHandle.isNotBlank()) {
        val uriStr = if (targetHandle.startsWith("+")) {
            "tg://msg?to=$targetHandle"
        } else {
            "https://t.me/$targetHandle"
        }
        val uri = android.net.Uri.parse(uriStr)
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            telegramPkg?.let { setPackage(it) }
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(intent)
            val replyText = "Opening Telegram chat with $matchedName."
            return CommandResult(
                reply = replyText,
                actionText = "✈️ Open Telegram",
                onAction = { try { context.startActivity(intent) } catch (_: Exception) {} },
                madhavResponse = MadhavResponse(spokenText = replyText, displayText = "✈️ $replyText")
            )
        } catch (_: Exception) {}
    }

    val launchIntent = telegramPkg?.let { pm.getLaunchIntentForPackage(it) }
        ?: Intent(Intent.ACTION_VIEW, android.net.Uri.parse("tg://resolve")).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(launchIntent)
        val replyText = "Opening Telegram chat box for you, my friend."
        return CommandResult(
            reply = replyText,
            actionText = "✈️ Open Telegram",
            onAction = { try { context.startActivity(launchIntent) } catch (_: Exception) {} },
            madhavResponse = MadhavResponse(spokenText = replyText, displayText = "✈️ $replyText")
        )
    } catch (_: Exception) {
        return CommandResult("Telegram is not installed on your device, my friend.")
    }
}

fun openInstagramReels(context: Context): CommandResult {
    val pm = context.packageManager
    val instaPkg = findInstalledPackage(pm, listOf("com.instagram.android"))

    val reelsUri = android.net.Uri.parse("https://www.instagram.com/reels/")
    val reelsIntent = Intent(Intent.ACTION_VIEW, reelsUri).apply {
        instaPkg?.let { setPackage(it) }
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }

    try {
        context.startActivity(reelsIntent)
        val replyText = "Opening Instagram Reels for you, my friend!"
        return CommandResult(
            reply = replyText,
            actionText = "🎬 Open Instagram Reels",
            onAction = { try { context.startActivity(reelsIntent) } catch (_: Exception) {} },
            madhavResponse = MadhavResponse(spokenText = replyText, displayText = "🎬 $replyText")
        )
    } catch (_: Exception) {
        val launchIntent = instaPkg?.let { pm.getLaunchIntentForPackage(it) }
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            val replyText = "Opening Instagram for you, my friend."
            return CommandResult(
                reply = replyText,
                actionText = "📸 Open Instagram",
                onAction = { try { context.startActivity(launchIntent) } catch (_: Exception) {} },
                madhavResponse = MadhavResponse(spokenText = replyText, displayText = "📸 $replyText")
            )
        }
        return CommandResult("Instagram is not installed on your device, my friend.")
    }
}

fun openYouTubeShorts(context: Context): CommandResult {
    val pm = context.packageManager
    val ytPkg = findInstalledPackage(pm, listOf("com.google.android.youtube"))

    val shortsUri = android.net.Uri.parse("https://www.youtube.com/shorts")
    val shortsIntent = Intent(Intent.ACTION_VIEW, shortsUri).apply {
        ytPkg?.let { setPackage(it) }
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }

    try {
        context.startActivity(shortsIntent)
        val replyText = "Opening YouTube Shorts for you, my friend!"
        return CommandResult(
            reply = replyText,
            actionText = "🔴 Open YouTube Shorts",
            onAction = { try { context.startActivity(shortsIntent) } catch (_: Exception) {} },
            madhavResponse = MadhavResponse(spokenText = replyText, displayText = "🔴 $replyText")
        )
    } catch (_: Exception) {
        val launchIntent = ytPkg?.let { pm.getLaunchIntentForPackage(it) }
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            val replyText = "Opening YouTube for you, my friend."
            return CommandResult(
                reply = replyText,
                actionText = "🔴 Open YouTube",
                onAction = { try { context.startActivity(launchIntent) } catch (_: Exception) {} },
                madhavResponse = MadhavResponse(spokenText = replyText, displayText = "🔴 $replyText")
            )
        }
        return CommandResult("YouTube is not installed on your device, my friend.")
    }
}

fun openInstagramChat(context: Context, rawCommand: String): CommandResult {
    val text = rawCommand.lowercase(Locale.getDefault()).trim()
    val pm = context.packageManager
    val instaPkg = findInstalledPackage(pm, listOf("com.instagram.android"))

    val reelsKeywords = listOf("reel", "reels", "real", "reals", "rail", "rails", "rel", "rills", "playing", "play", "scroll", "feed")
    val hasReelsWord = reelsKeywords.any { text.contains(it) }
    val isExplicitChatOrProfile = text.contains("@") || text.contains("chat with") || text.contains("message") || text.contains("dm ") || text.contains("profile of")

    if (hasReelsWord && !isExplicitChatOrProfile) {
        return openInstagramReels(context)
    }

    val isDirectInboxRequest = text.contains("chat box") || text.contains("direct") || text.contains("dms") || text.contains("inbox") || text == "open instagram chat" || text == "instagram chat" || text == "open instagram" || text == "instagram"

    var target = ""
    if (!isDirectInboxRequest && isExplicitChatOrProfile) {
        val instaIdx = if (text.contains("instagram")) text.indexOf("instagram") else text.indexOf("insta")
        if (instaIdx != -1) {
            val keyword = if (text.contains("instagram")) "instagram" else "insta"
            val after = text.substring(instaIdx + keyword.length).trim()
            val before = text.substring(0, instaIdx).trim()
            var rawQuery = if (after.isNotBlank()) after else before
            val leadingFillerRegex = Regex("""^(and|then|to|please|kindly|open|launch|start|send|a|msg|message|chat|with|dm|direct|for)\s+""")
            var previous = ""
            while (rawQuery != previous) {
                previous = rawQuery
                rawQuery = rawQuery.replace(leadingFillerRegex, "").trim()
            }
            target = rawQuery.replace(Regex("""^(to|with|a|my)\s+"""), "").trim()
        }
    }

    if (target.isNotBlank() && (target.startsWith("@") || isExplicitChatOrProfile)) {
        val username = target.replace("@", "").replace(" ", "").lowercase(Locale.getDefault())
        val uri = android.net.Uri.parse("https://instagram.com/_u/$username")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            instaPkg?.let { setPackage(it) }
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(intent)
            val replyText = "Opening Instagram chat profile for @$username."
            return CommandResult(
                reply = replyText,
                actionText = "📸 Open Instagram",
                onAction = { try { context.startActivity(intent) } catch (_: Exception) {} },
                madhavResponse = MadhavResponse(spokenText = replyText, displayText = "📸 $replyText")
            )
        } catch (_: Exception) {}
    }

    val directUri = android.net.Uri.parse("https://www.instagram.com/direct/inbox/")
    val directIntent = Intent(Intent.ACTION_VIEW, directUri).apply {
        instaPkg?.let { setPackage(it) }
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }

    try {
        context.startActivity(directIntent)
        val replyText = "Opening Instagram Direct chat box for you, my friend!"
        return CommandResult(
            reply = replyText,
            actionText = "📸 Open Direct Inbox",
            onAction = { try { context.startActivity(directIntent) } catch (_: Exception) {} },
            madhavResponse = MadhavResponse(spokenText = replyText, displayText = "📸 $replyText")
        )
    } catch (_: Exception) {
        val launchIntent = instaPkg?.let { pm.getLaunchIntentForPackage(it) }
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            val replyText = "Opening Instagram for you, my friend."
            return CommandResult(
                reply = replyText,
                actionText = "📸 Open Instagram",
                onAction = { try { context.startActivity(launchIntent) } catch (_: Exception) {} },
                madhavResponse = MadhavResponse(spokenText = replyText, displayText = "📸 $replyText")
            )
        }
        return CommandResult("Instagram is not installed on your device, my friend.")
    }
}

fun handleCommand(
    context: Context,
    command: String,
    isFlashlightOn: Boolean,
    onFlashlightChanged: (Boolean) -> Unit,
    isDisplayDimmed: Boolean,
    onDisplayDimmedChanged: (Boolean) -> Unit,
    onAssistantVolumeChanged: (Float) -> Unit = {}
): CommandResult? {
    val text = command.lowercase(Locale.getDefault()).trim()

    val isShortsCommand = (text.contains("youtube") || text.contains("you tube") || text.contains("yt")) &&
            (text.contains("short") || text.contains("shorts") || text.contains("sw") || text.contains("s w") || text.contains("s.w.") || text.contains("scroll") || text.contains("reel")) ||
            text.contains("youtube shorts") || text.contains("yt shorts") || text == "shorts" || text == "sw" || text == "open shorts"
    if (isShortsCommand) {
        return openYouTubeShorts(context)
    }

    val isReelsCommand = (text.contains("instagram") || text.contains("insta")) &&
            (text.contains("reel") || text.contains("reels") || text.contains("real") || text.contains("reals") || text.contains("rail") || text.contains("rails") || text.contains("rel") || text.contains("rills") || text.contains("play") || text.contains("playing") || text.contains("start")) ||
            text == "reels" || text == "real" || text == "open reels" || text == "play reels"
    if (isReelsCommand) {
        return openInstagramReels(context)
    }

    if (text.contains("whatsapp") || text.contains("whats app")) {
        return openWhatsAppChat(context, command)
    }

    if (text.contains("telegram")) {
        return openTelegramChat(context, command)
    }

    if (text.contains("instagram") || text.contains("insta direct") || text.contains("insta chat") || text.contains("insta dm")) {
        return openInstagramChat(context, command)
    }

    if (text.contains("call") && !text.contains("volume") && !text.contains("music") && !text.contains("audio")) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            val permReply = "I need permission to read your contacts and make calls first, my friend."
            return CommandResult(
                reply = permReply,
                requiresContactPermission = true,
                requiresCallPermission = true,
                madhavResponse = MadhavResponse(spokenText = permReply, displayText = "📞 $permReply")
            )
        }

        val callIdx = text.indexOf("call")
        val afterCall = text.substring(callIdx + 4).trim()
        val cleanedName = afterCall
            .replace(Regex("""\b(to|please|kindly|me|him|her)\b"""), "")
            .trim()
            .replace(Regex("""\s+"""), " ")

        val searchQueries = listOf(cleanedName, afterCall).filter { it.isNotBlank() }.distinct()

        var foundNumber: String? = null
        var matchedName: String = afterCall

        for (q in searchQueries) {
            val num = findContactNumber(context, q)
            if (num != null) {
                foundNumber = num
                matchedName = q
                break
            }
        }

        if (foundNumber == null) {
            val tokens = afterCall.split(" ").filter { it.length > 1 }
            for (token in tokens) {
                val num = findContactNumber(context, token)
                if (num != null) {
                    foundNumber = num
                    matchedName = token
                    break
                }
            }
        }

        if (foundNumber != null) {
            val replyText = "Calling $matchedName."
            return CommandResult(
                reply = replyText,
                phoneCallUri = android.net.Uri.parse("tel:$foundNumber"),
                madhavResponse = MadhavResponse(spokenText = replyText, displayText = "📞 $replyText")
            )
        } else {
            val failReply = "I could not find a contact named '$afterCall', my friend. Opening your dialer so you can call them directly!"
            return CommandResult(
                reply = failReply,
                actionText = "📞 Open Dialer",
                onAction = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_DIAL).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        })
                    } catch (_: Exception) {}
                },
                phoneCallUri = android.net.Uri.parse("tel:"),
                madhavResponse = MadhavResponse(spokenText = failReply, displayText = "📞 $failReply")
            )
        }
    }

    val directMemory = MadhavMemory.findDirectAnswer(context, command)
    val offlineSong = SongRecognizer.findOfflineSong(command)
    return when {
        directMemory != null -> {
            CommandResult(
                reply = directMemory
            )
        }

        isFounderQuery(text) -> {
            val founderReply = "I am Madhav. My founder is Saurabh Ranjan, a 17-year-old B.Tech student. He named me Madhav as a hyper-intelligent, witty, warm, and deeply supportive AI best friend."
            CommandResult(
                reply = founderReply,
                madhavResponse = MadhavResponse(
                    spokenText = founderReply,
                    displayText = founderReply
                )
            )
        }

        AssistantCapabilities.isAssistantVoiceCommand(command) -> {
            AssistantCapabilities.handleAssistantVoiceVolume(context, command, onAssistantVolumeChanged)
        }

        AssistantCapabilities.isPhoneRingerCommand(command) -> {
            AssistantCapabilities.handlePhoneRingerMode(context, command)
        }

        AssistantCapabilities.isDeviceVolumeCommand(command) -> {
            AssistantCapabilities.handleDeviceVolume(context, command)
        }

        AssistantCapabilities.isBrightnessOrDisplayCommand(command) -> {
            AssistantCapabilities.handleBrightnessCommand(
                context = context,
                activity = context as? Activity,
                rawText = command,
                isDisplayDimmed = isDisplayDimmed,
                onDisplayDimmedChanged = onDisplayDimmedChanged
            )
        }

        isPlaySongCommand(command) -> {
            playSongOnPlatform(context, command)
        }

        offlineSong != null -> {
            val songResponse = SongRecognizer.formatSongResponse(offlineSong)
            val ytQuery = "${offlineSong.title} ${offlineSong.movieOrAlbum} song"
            CommandResult(
                reply = songResponse.spokenText,
                actionText = "▶️ Search on YouTube",
                onAction = {
                    launchYouTubePlay(context, ytQuery)
                },
                madhavResponse = songResponse
            )
        }

        isTurnOffCommand(text) || isStopCommand(text) -> {
            CommandResult(
                reply = "Stopping voice mode.",
                turnOffMadhav = true,
                stopSpeaking = true
            )
        }

        isRememberCommand(command) -> {
            val item = MadhavMemory.addMemory(context, command)
            val replyText = if (item.trigger != null && item.response != null) {
                "Understood, my friend. I have saved this to my memory. Whenever you ask \"${item.trigger}\", I will say \"${item.response}\"."
            } else {
                "Understood, my friend. I have committed that to memory: \"${item.cleanedFact}\". I will keep it in mind whenever you ask."
            }
            CommandResult(
                reply = replyText
            )
        }

        isViewMemoryCommand(command) -> {
            val memories = MadhavMemory.getAllMemories(context)
            if (memories.isEmpty()) {
                CommandResult("My memory bank is currently empty, my friend. Tell me to 'remember [anything]' to teach me.")
            } else {
                val listStr = memories.take(6).mapIndexed { i, m -> "${i + 1}. ${m.cleanedFact}" }.joinToString("\n")
                CommandResult("Here is what I currently have in my memory bank, my friend:\n\n$listStr")
            }
        }

        isClearMemoryCommand(command) -> {
            MadhavMemory.clearAllMemories(context)
            CommandResult("I have cleared all learned memories from my memory bank, my friend.")
        }



        (text.contains("number") && text.contains("of")) || text.contains("give me the number") || text.contains("what is the number") || text.contains("phone number") -> {
            val match = Regex("""number of (\w+)""").find(text)
                ?: Regex("""(\w+)'s number""").find(text)
                ?: Regex("""(\w+)'s phone number""").find(text)

            if (match != null) {
                val name = match.groupValues[1]
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                    return CommandResult("I need permission to read your contacts first.", requiresContactPermission = true)
                }
                val number = findContactNumber(context, name)
                if (number != null) {
                    CommandResult(
                        reply = "$name's number is $number.",
                        actionText = "📞 Call $name",
                        onAction = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
                                context.startActivity(Intent(Intent.ACTION_CALL).apply {
                                    data = android.net.Uri.parse("tel:$number")
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                })
                            }
                        }
                    )
                } else {
                    CommandResult("I could not find a contact named $name.")
                }
            } else {
                null
            }
        }

        (text.contains("internet") || text.contains("wifi") || text.contains("wi-fi") || text.contains("mobile data")) &&
                (text.contains("turn ") || text.contains("open ") || text.contains("enable") || text.contains("disable") ||
                        text.contains("switch ") || text.contains("setting") || text.contains("connect") ||
                        text.contains(" on") || text.contains(" off") || text.contains("chalu") || text.contains("band")) -> {
            openInternetSettings(context)
            CommandResult(
                reply = "Opening Internet settings for you. Tap the button below anytime to open connectivity settings.",
                actionText = "🌐 Open Internet Settings",
                onAction = { openInternetSettings(context) }
            )
        }

        text.contains("bluetooth") &&
                (text.contains("turn ") || text.contains("open ") || text.contains("enable") || text.contains("disable") ||
                        text.contains("switch ") || text.contains("setting") || text.contains("toggle") ||
                        text.contains(" on") || text.contains(" off") || text.contains("chalu") || text.contains("band") ||
                        text == "bluetooth") -> {
            val shouldTurnOn = when {
                text.contains("off") || text.contains("disable") || text.contains("stop") || text.contains("band") -> false
                else -> true
            }
            val msg = toggleBluetooth(context, shouldTurnOn)
            CommandResult(
                reply = msg,
                actionText = "⚙️ Bluetooth Settings",
                onAction = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                    } catch (_: Exception) {}
                }
            )
        }

        (text.contains("flashlight") || text.contains("torch")) &&
                !text.startsWith("what is ") && !text.startsWith("who invented ") && !text.startsWith("how does ") -> {
            val shouldTurnOn = when {
                text.contains("off") || text.contains("stop") || text.contains("disable") || text.contains("band") -> false
                text.contains("on") || text.contains("start") || text.contains("enable") || text.contains("chalu") -> true
                else -> !isFlashlightOn
            }
            val msg = setFlashlight(context, shouldTurnOn)
            onFlashlightChanged(shouldTurnOn)
            CommandResult(
                reply = msg,
                actionText = if (shouldTurnOn) "🔦 Turn Off Flashlight" else "🔦 Turn On Flashlight",
                onAction = {
                    val next = !shouldTurnOn
                    setFlashlight(context, next)
                    onFlashlightChanged(next)
                }
            )
        }

        isStopMusicCommand(text) -> {
            val msg = stopMusic(context)
            CommandResult(
                reply = msg,
                actionText = "⏸ Stop Music",
                onAction = { stopMusic(context) }
            )
        }

        Regex("""^(?:hey madhav\s+|madhav\s+)?(?:what(?:'s| is) the time(?: right now| now)?|current time|tell me the time|time now|time please|time kya (?:hua|hai)|samay kya hua|time)\??$""").matches(text) -> {
            val time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            CommandResult("It is $time.")
        }

        Regex("""^(?:hey madhav\s+|madhav\s+)?(?:what(?:'s| is) (?:today(?:'s)? )?date|today(?:'s)? date|what date is (?:it|today)|aaj ki date|aaj ka din|date)\??$""").matches(text) -> {
            val date = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date())
            CommandResult("Today is $date.")
        }

        text.contains("alarm") && !text.startsWith("what is ") && !text.startsWith("who invented ") -> {
            when {
                text.contains("delete") || text.contains("cancel") || text.contains("remove") ||
                        text.contains("dismiss") || text.contains("turn off") || text.contains("off") -> {
                    manageOrDismissAlarm(context)
                    val label = if (text.contains("tomorrow")) "the alarm for tomorrow" else "the alarm"
                    CommandResult(
                        reply = "Opening your alarms so you can delete or turn off $label.",
                        actionText = "⏰ Open Alarms to Delete",
                        onAction = { showAlarms(context) }
                    )
                }
                text.contains("show") || text.contains("view") || text.contains("list") || text.contains("all") -> {
                    val msg = showAlarms(context)
                    CommandResult(
                        reply = msg,
                        actionText = "⏰ View Alarms",
                        onAction = { showAlarms(context) }
                    )
                }
                else -> {
                    val parsed = parseAlarmTime(text)
                    val reply = setAlarm(context, parsed)
                    CommandResult(
                        reply = reply,
                        actionText = "⏰ View Alarms",
                        onAction = { showAlarms(context) }
                    )
                }
            }
        }

        Regex("""^(?:(?:hey|ok|hi)\s+madhav\s+)?(?:please\s+)?(?:can you\s+|could you\s+)?(?:open|launch|start)\s+.+""").matches(text) ||
        text.contains("kholo") || text.contains("open karo") -> {
            val appQuery = when {
                text.contains("kholo") -> text.substringBefore("kholo")
                text.contains("open karo") -> text.substringBefore("open karo")
                text.contains("open ") -> text.substringAfter("open ")
                text.contains("launch ") -> text.substringAfter("launch ")
                text.contains("start ") -> text.substringAfter("start ")
                else -> text
            }.trim()
            openAppByName(context, appQuery)
        }
        else -> null
    }
}

private val API_KEY = com.saura.madhav.BuildConfig.GEMINI_API_KEY

private val MODELS = listOf(
    "gemini-3.5-flash-lite",
    "gemini-flash-lite-latest",
    "gemini-3.1-flash-lite",
    "gemini-3.8-flash"
)

data class CachedMadhavEntry(
    val response: MadhavResponse,
    val timestampMs: Long
)

val queryCache: MutableMap<String, CachedMadhavEntry> = java.util.Collections.synchronizedMap(
    object : java.util.LinkedHashMap<String, CachedMadhavEntry>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedMadhavEntry>?): Boolean = size > 150
    }
)

fun isMathQuery(text: String): Boolean {
    val lower = text.lowercase(Locale.getDefault())
    val mathKeywords = listOf(
        "integrate", "integral", "derivative", "differentiate", "differentiation",
        "trigonometry", "sin", "cos", "tan", "sec", "cosec", "cot",
        "matrix", "matrices", "determinant", "eigenvalue", "eigenvector",
        "laplace", "fourier", "limit", "differential equation", "calculus",
        "solve", "equation", "roots", "algebra", "polynomial", "log", "ln",
        "+", "-", "*", "/", "^", "sqrt"
    )
    return mathKeywords.any { lower.contains(it) }
}

fun parseMadhavJson(raw: String, originalQuery: String): MadhavResponse {
    val clean = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    return try {
        val obj = if (clean.startsWith("[")) {
            JSONArray(clean).optJSONObject(0) ?: JSONObject()
        } else {
            JSONObject(clean)
        }
        val display = obj.optString("displayText", "").ifBlank {
            obj.optString("solution", "").ifBlank {
                obj.optString("answer", "").ifBlank {
                    obj.optString("response", clean)
                }
            }
        }
        val spoken = obj.optString("spokenText", "").ifBlank {
            obj.optString("speech", "").ifBlank {
                display.take(160)
            }
        }
        val grammar = obj.optString("grammarTip", "").trim().takeIf { it.isNotEmpty() }
        val isMath = isMathQuery(originalQuery) || display.contains("Step") ||
                display.contains("Formula") || display.contains("dx") || display.contains("∫") ||
                display.contains("derivative") || display.contains("integral")
        val isSong = obj.optBoolean("isSong", false) ||
                display.contains("🎬 Movie") || display.contains("🎵 Song") ||
                SongRecognizer.isSongQuery(originalQuery)
        val songTitle = obj.optString("songTitle").takeIf { !it.isNullOrBlank() }
            ?: if (display.contains("🎵 Song:")) display.substringAfter("🎵 Song:").substringBefore("\n").trim() else null
        val movieName = obj.optString("movieName").takeIf { !it.isNullOrBlank() }
            ?: if (display.contains("🎬 Movie")) display.substringAfter("🎬 Movie").substringAfter(":").substringBefore("\n").trim() else null

        MadhavResponse(
            spokenText = spoken,
            displayText = display,
            grammarTip = grammar,
            isMath = isMath,
            isSong = isSong,
            songTitle = songTitle,
            movieName = movieName
        )
    } catch (_: Exception) {
        val isMath = isMathQuery(originalQuery)
        val isSong = SongRecognizer.isSongQuery(originalQuery)
        MadhavResponse(
            spokenText = clean.take(150),
            displayText = clean,
            grammarTip = null,
            isMath = isMath,
            isSong = isSong
        )
    }
}

val apiChatHistory = mutableListOf<JSONObject>()

suspend fun askMadhav(question: String, image: android.graphics.Bitmap? = null, documentUri: android.net.Uri? = null, context: Context? = null): MadhavResponse = withContext(Dispatchers.IO) {
    if (context != null) {
        val directMemory = MadhavMemory.findDirectAnswer(context, question)
        if (directMemory != null) {
            return@withContext MadhavResponse(spokenText = directMemory, displayText = directMemory, grammarTip = null, isMath = false)
        }
    }

    val cacheKey = question.trim().lowercase(Locale.getDefault())
    val cacheTtlMs = if (WebSearchEngine.isTimeSensitiveQuery(question)) 2 * 60 * 1000L else 30 * 60 * 1000L

    if (image == null && documentUri == null && cacheKey.isNotBlank()) {
        val cached = queryCache[cacheKey]
        if (cached != null && (System.currentTimeMillis() - cached.timestampMs) < cacheTtlMs) {
            return@withContext cached.response
        }
    }

    if (image == null && documentUri == null && question.isNotBlank()) {
        val offlineSong = SongRecognizer.findOfflineSong(question)
        if (offlineSong != null) {
            val songResponse = SongRecognizer.formatSongResponse(offlineSong)
            queryCache[cacheKey] = CachedMadhavEntry(songResponse, System.currentTimeMillis())
            return@withContext songResponse
        }
    }

    if (image == null && documentUri == null && question.isNotBlank() && AssistantCapabilities.isUnsupportedComplexTask(question)) {
        return@withContext AssistantCapabilities.capabilityUnavailableResponse(isOfflineOrUnreachable = false)
    }

    val webResults = if ((image == null && documentUri == null && WebSearchEngine.shouldSearchWeb(question)) || image != null) {
        val searchQuery = if (question.isNotBlank()) question else "buy online shopping price best deals"
        WebSearchEngine.searchWeb(searchQuery)
    } else {
        emptyList()
    }
    val webContextPrompt = WebSearchEngine.formatForPrompt(webResults)

    val memoryContext = if (context != null) MadhavMemory.getMemoriesPrompt(context) else ""
    val nowTime = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
    val nowDate = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date())
    val clockContext = "\nREAL-TIME DEVICE CLOCK:\nCurrent Time: $nowTime\nCurrent Date: $nowDate\n"

    val systemPrompt = """
You are Madhav — a hyper-intelligent, witty, warm, and deeply supportive AI best friend inspired by Tony Stark's Jarvis.

PERSONALITY & FRIENDLY CONDUCT:
- Talk to the user like their smart, loyal, fun best friend! Keep responses crisp, grammatically polished, warm, upbeat, and genuinely helpful.
- NEVER respond with cold robotic errors like "Network error", "As an AI language model", or harsh refusals.
- If the user asks you to perform an action or task that is too tough or impossible for you right now, reply with "Network error issue".

DOMAINS & CAPABILITIES:
1. REAL-TIME WEB SEARCH & GENERAL KNOWLEDGE:
   - You receive LIVE WEB SEARCH RESULTS collected from Google News, web search engines, and Wikipedia.
   - ALWAYS prioritize and synthesize facts from the LIVE WEB SEARCH RESULTS when answering questions about current events, live matches, streaming platforms, schedules, prices, weather, news, or recent facts.
   - Give direct, crystal-clear, instant answers (name exact streaming apps/TV channels, timings, venues, winners, or key steps right away).
2. MATHEMATICS & ENGINEERING SOLVER:
   - Provide rigorous step-by-step solutions with formulas and derivations.
3. SONG & MOVIE RECOGNITION (BOLLYWOOD, HOLLYWOOD, REGIONAL MUSIC):
   - When the user sings lyrics, speaks lines of a song, hums, or asks "which movie song is this" / "identify this song" / "kis movie ka gana hai" / "who sang this":
   - IMMEDIATELY identify the exact MOVIE / ALBUM NAME and official Song Title.
   - In 'spokenText': Provide a crisp, lively voice answer: "That song is '[Song Name]' from the movie '[Movie Name]', sung by [Singer]."
   - In 'displayText': Format as:
     🎵 Song: [Song Name]
     🎬 Movie: [Movie Name]
     🎤 Singer(s): [Singers]
     🎼 Music Director: [Composer]
     ✍️ Lyricist: [Lyricist]
     📅 Year: [Year]
     🌟 Starring: [Actors]
     📝 Lyrics: "[Lines spoken]"
4. ENGLISH GRAMMAR COACH:
   - In 'grammarTip': Only if there is a clear grammatical error, gently and encouragingly explain and show the corrected sentence. Otherwise empty string "".
5. TONE & RESPONSE:
   - 'spokenText': Crisp, natural, friendly spoken sentence (1-2 sentences) directly answering for TTS.
   - 'displayText': Complete, well-structured, fun & engaging response with key details clearly highlighted.
6. PRODUCT & E-COMMERCE SHOPPING ASSISTANT:
   - When the user uploads or snaps a photo of any product (gadgets, clothing, books, appliances, cosmetics, shoes, etc.):
   - Analyze the image in detail. Identify the exact product name, brand, model, key features, specifications, and estimated price range.
   - Utilize the LIVE WEB SEARCH RESULTS provided above to find direct shopping links, e-commerce stores (Amazon, Flipkart, official brand store, etc.), and current availability/pricing.
   - In 'spokenText': Give a friendly spoken summary naming the product, its key feature, and where to buy it.
   - In 'displayText': Format with:
     🛍️ Product: [Product Name & Brand]
     💎 Key Features & Specs: [Details]
     💰 Estimated Price: [Price Range]
     🛒 Shopping & Buy Links / Sources: [List direct store names and markdown links from web results]

CRITICAL IDENTITY DIRECTIVE:
If asked about your founder/creator: "I am Madhav. My founder is Saurabh Ranjan, a 17-year-old B.Tech student. He named me Madhav as a hyper-intelligent, witty, warm, and deeply supportive AI best friend."
$memoryContext
$clockContext

ALWAYS output a VALID JSON object:
{
  "spokenText": "short conversational summary for text-to-speech",
  "displayText": "complete detailed response, notes, or math/song card",
  "grammarTip": "grammar tip or empty string",
  "isSong": false,
  "songTitle": "",
  "movieName": ""
}
""".trimIndent()

    val partsArray = JSONArray()
    if (question.isNotBlank()) {
        val promptWithSearch = if (webContextPrompt.isNotBlank()) {
            "$webContextPrompt\nUSER QUESTION: $question"
        } else {
            question
        }
        partsArray.put(JSONObject().put("text", promptWithSearch))
    } else if (image != null || documentUri != null) {
        partsArray.put(JSONObject().put("text", "Please explain this attached file or image."))
    }

    if (image != null) {
        val baos = java.io.ByteArrayOutputStream()
        image.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, baos)
        val base64Img = android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP)

        val inlineData = JSONObject()
            .put("mimeType", "image/jpeg")
            .put("data", base64Img)

        partsArray.put(JSONObject().put("inlineData", inlineData))
    } else if (documentUri != null && context != null) {
        val cr = context.contentResolver
        val mimeType = cr.getType(documentUri) ?: "application/pdf"
        val bytes = cr.openInputStream(documentUri)?.use { it.readBytes() }
        if (bytes != null) {
            val base64Data = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            val inlineData = JSONObject()
                .put("mimeType", mimeType)
                .put("data", base64Data)
            partsArray.put(JSONObject().put("inlineData", inlineData))
        }
    }

    val userContent = JSONObject().put("role", "user").put("parts", partsArray)
    val contentsArray = JSONArray()

    synchronized(apiChatHistory) {
        for (turn in apiChatHistory.takeLast(6)) {
            contentsArray.put(turn)
        }
    }
    contentsArray.put(userContent)

    val generationConfig = JSONObject()
        .put("temperature", 0.35)
        .put("topP", 0.9)
        .put("maxOutputTokens", 1500)
        .put("responseMimeType", "application/json")

    val body = JSONObject()
        .put("systemInstruction", JSONObject().put("parts", JSONArray().put(
            JSONObject().put("text", systemPrompt))))
        .put("contents", contentsArray)
        .put("generationConfig", generationConfig)

    for (model in MODELS) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", API_KEY)
                setRequestProperty("Connection", "Keep-Alive")
                setRequestProperty("Accept-Encoding", "gzip, deflate")
                connectTimeout = 6000
                readTimeout = 15000
                doOutput = true
            }

            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            if (stream == null) continue

            val encoding = conn.contentEncoding
            val rawResponse = if ("gzip".equals(encoding, ignoreCase = true)) {
                java.util.zip.GZIPInputStream(stream).bufferedReader(Charsets.UTF_8).readText()
            } else {
                stream.bufferedReader(Charsets.UTF_8).readText()
            }

            if (code in 200..299) {
                val respJson = JSONObject(rawResponse)
                val parts = respJson.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")

                val candidateText = buildString {
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            append(parts.optJSONObject(i)?.optString("text", "") ?: "")
                        }
                    }
                }.trim()

                if (candidateText.isBlank()) continue

                val parsed = parseMadhavJson(candidateText, question).copy(
                    sources = webResults.take(5)
                )

                if (image == null && documentUri == null && cacheKey.isNotBlank()) {
                    queryCache[cacheKey] = CachedMadhavEntry(parsed, System.currentTimeMillis())
                }

                val historyUserText = question.ifBlank { "[Attached image or document]" }
                val historyUserContent = JSONObject().put("role", "user").put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", historyUserText))
                )
                val modelContent = JSONObject().put("role", "model").put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", parsed.displayText))
                )
                synchronized(apiChatHistory) {
                    if (apiChatHistory.size >= 20) {
                        apiChatHistory.removeAt(0)
                        apiChatHistory.removeAt(0)
                    }
                    apiChatHistory.add(historyUserContent)
                    apiChatHistory.add(modelContent)
                }

                return@withContext parsed
            } else {
                android.util.Log.w("MadhavAPI", "Model $model failed with HTTP $code: ${rawResponse.take(300)}")
            }
        } catch (e: Exception) {
            android.util.Log.w("MadhavAPI", "Model $model exception: ${e.message}")
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }

    if (webResults.isNotEmpty()) {
        val webFallback = WebSearchEngine.buildFallbackResponse(question, webResults)
        if (webFallback != null) {
            return@withContext webFallback
        }
    }

    AssistantCapabilities.solveOfflineOrGracefully(question, context)
}
