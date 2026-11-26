package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.FeedTimeFormatter
import com.example.data.ActiveUserSession
import com.example.data.local.AppNotificationEntity
import com.example.data.local.FeedPostEntity
import com.example.ui.components.PumpaktabCard
import com.example.ui.components.UserAvatarBadge
import com.example.ui.theme.LocalPumpaktabColors
import kotlinx.coroutines.delay
import org.json.JSONArray
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FeedAndNotificationsScreen(
    session: ActiveUserSession,
    currentUserPhotoPath: String = "",
    userPhotosMap: Map<String, String> = emptyMap(),
    feedPosts: List<FeedPostEntity>,
    notifications: List<AppNotificationEntity>,
    unreadCount: Int,
    onPostFeed: (text: String, imageUri: String?) -> Unit,
    onToggleLike: (FeedPostEntity) -> Unit,
    onAddComment: (FeedPostEntity, String) -> Unit,
    onMarkNotificationsRead: () -> Unit
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedSubTab, containerColor = MaterialTheme.colorScheme.surface) {
            Tab(
                selected = selectedSubTab == 0,
                onClick = { selectedSubTab = 0 },
                text = { Text("Berita & Laporan") },
                modifier = Modifier.testTag("feed_subtab_posts")
            )
            Tab(
                selected = selectedSubTab == 1,
                onClick = { selectedSubTab = 1 },
                text = { Text(if (unreadCount > 0) "Notifikasi ($unreadCount)" else "Notifikasi") },
                modifier = Modifier.testTag("feed_subtab_notifications")
            )
        }

        if (selectedSubTab == 0) {
            FeedPostsTab(
                session = session,
                currentUserPhotoPath = currentUserPhotoPath,
                userPhotosMap = userPhotosMap,
                feedPosts = feedPosts,
                onPostFeed = onPostFeed,
                onToggleLike = onToggleLike,
                onAddComment = onAddComment
            )
        } else {
            RealTimeNotificationsTab(
                notifications = notifications,
                onMarkAllRead = onMarkNotificationsRead
            )
        }
    }
}

@Composable
private fun FeedPostsTab(
    session: ActiveUserSession,
    currentUserPhotoPath: String,
    userPhotosMap: Map<String, String>,
    feedPosts: List<FeedPostEntity>,
    onPostFeed: (String, String?) -> Unit,
    onToggleLike: (FeedPostEntity) -> Unit,
    onAddComment: (FeedPostEntity, String) -> Unit
) {
    val context = LocalContext.current
    var postText by remember { mutableStateOf("") }
    var pickedPhotoUri by remember { mutableStateOf<String?>(null) }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // Zero-permission Photo Picker per Google Play policy
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri.toString()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PumpaktabCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Buat Laporan / Pengumuman Baru", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = postText,
                    onValueChange = { postText = it },
                    placeholder = { Text("Tuliskan berita, dokumentasi, atau info ujian...") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("feed_compose_input"),
                    shape = RoundedCornerShape(14.dp)
                )
                if (pickedPhotoUri != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                        AsyncImage(
                            model = pickedPhotoUri,
                            contentDescription = "Lampiran Foto",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp))
                        )
                        IconButton(
                            onClick = { pickedPhotoUri = null },
                            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                        ) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.error) {
                                Icon(Icons.Default.Close, contentDescription = "Hapus Foto", tint = MaterialTheme.colorScheme.onError, modifier = Modifier.padding(4.dp))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("feed_pick_photo"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Foto")
                    }
                    Button(
                        onClick = {
                            if (postText.isNotBlank() || pickedPhotoUri != null) {
                                onPostFeed(postText.trim(), pickedPhotoUri)
                                postText = ""
                                pickedPhotoUri = null
                            }
                        },
                        enabled = postText.isNotBlank() || pickedPhotoUri != null,
                        modifier = Modifier.weight(1.6f).height(48.dp).testTag("feed_publish_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Posting")
                    }
                }
            }
        }

        if (feedPosts.isEmpty()) {
            item {
                PumpaktabCard {
                    Text("Belum ada postingan Feed.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(feedPosts, key = { it.id }) { post ->
                FeedPostCard(
                    post = post,
                    nowMillis = nowMillis,
                    currentUserName = session.displayName,
                    currentUserPhotoPath = currentUserPhotoPath,
                    userPhotosMap = userPhotosMap,
                    onLike = { onToggleLike(post) },
                    onAddComment = { comment -> onAddComment(post, comment) },
                    onShare = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Feed PUMPAKTAB", "${post.text}\n\nOleh: ${post.authorName} (${post.authorRole})"))
                        Toast.makeText(context, "Postingan disalin untuk dibagikan", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }
}

@Composable
private fun FeedPostCard(
    post: FeedPostEntity,
    nowMillis: Long,
    currentUserName: String,
    currentUserPhotoPath: String,
    userPhotosMap: Map<String, String>,
    onLike: () -> Unit,
    onAddComment: (String) -> Unit,
    onShare: () -> Unit
) {
    val semantic = LocalPumpaktabColors.current
    val likesList = remember(post.likesJson) {
        val arr = runCatching { JSONArray(post.likesJson) }.getOrNull() ?: JSONArray()
        (0 until arr.length()).map { arr.optString(it) }
    }
    val commentsList = remember(post.commentsJson) {
        val arr = runCatching { JSONArray(post.commentsJson) }.getOrNull() ?: JSONArray()
        (0 until arr.length()).mapNotNull {
            val obj = arr.optJSONObject(it) ?: return@mapNotNull null
            obj.optString("author") to obj.optString("text")
        }
    }
    val isLiked = likesList.contains(currentUserName)
    var showComments by remember { mutableStateOf(false) }
    var commentDraft by remember { mutableStateOf("") }
    val realtimeLabel = FeedTimeFormatter.formatRelativeRealtime(post.createdAt, nowMillis, post.timeLabel)
    val authorPhoto = userPhotosMap[post.authorName]
        ?: userPhotosMap[post.authorRole]
        ?: if (post.authorName.equals(currentUserName, ignoreCase = true)) currentUserPhotoPath else ""

    PumpaktabCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                UserAvatarBadge(name = post.authorName, photoPath = authorPhoto, size = 38.dp)
                Column {
                    Text(post.authorName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(post.authorRole, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(realtimeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (!post.imageUrl.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            val imageModel: Any = if (post.imageUrl.startsWith("/")) File(post.imageUrl) else post.imageUrl
            AsyncImage(
                model = imageModel,
                contentDescription = post.text,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(185.dp).clip(RoundedCornerShape(14.dp))
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(post.text, style = MaterialTheme.typography.bodyLarge)
        Spacer(modifier = Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onLike).padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Suka",
                    tint = if (isLiked) semantic.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Text("${likesList.size}", style = MaterialTheme.typography.labelMedium)
            }

            Row(
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { showComments = !showComments }.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Default.ChatBubbleOutline, contentDescription = "Komentar", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${commentsList.size}", style = MaterialTheme.typography.labelMedium)
            }

            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = onShare) {
                Icon(Icons.Default.Share, contentDescription = "Salin & Bagikan", modifier = Modifier.size(18.dp))
            }
        }

        AnimatedVisibility(visible = showComments) {
            Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                commentsList.forEach { (author, msg) ->
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = "$author: $msg",
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = commentDraft,
                        onValueChange = { commentDraft = it },
                        placeholder = { Text("Tulis komentar...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Button(
                        onClick = {
                            if (commentDraft.isNotBlank()) {
                                onAddComment(commentDraft.trim())
                                commentDraft = ""
                            }
                        },
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Kirim")
                    }
                }
            }
        }
    }
}

@Composable
private fun RealTimeNotificationsTab(
    notifications: List<AppNotificationEntity>,
    onMarkAllRead: () -> Unit
) {
    val semantic = LocalPumpaktabColors.current
    val fmt = remember { SimpleDateFormat("dd MMM HH:mm:ss", Locale("id", "ID")) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Log Notifikasi Real-Time", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onMarkAllRead) {
                    Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tandai Dibaca")
                }
            }
        }

        if (notifications.isEmpty()) {
            item {
                PumpaktabCard {
                    Text(
                        "Belum ada notifikasi. Setiap update Google Sheet, sinkronisasi offline, dan pengingat surat akan muncul otomatis di sini & di bilah notifikasi HP.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(notifications, key = { it.id }) { notif ->
                val accent = when (notif.category) {
                    "REMINDER" -> semantic.warning
                    "SURAT" -> MaterialTheme.colorScheme.secondary
                    "FEED" -> semantic.info
                    else -> semantic.success
                }
                PumpaktabCard(
                    accentBorderColor = if (!notif.isRead) accent.copy(alpha = 0.6f) else semantic.cardBorder
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(shape = CircleShape, color = accent.copy(alpha = 0.16f)) {
                            Icon(Icons.Default.Notifications, contentDescription = null, tint = accent, modifier = Modifier.padding(8.dp).size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(notif.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(fmt.format(Date(notif.timestamp)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(notif.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
