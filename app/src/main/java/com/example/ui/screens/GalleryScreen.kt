package com.example.ui.screens

import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.model.PhotoMediaItem
import com.example.data.model.VideoMediaItem
import com.example.ui.components.FormatUtils
import com.example.ui.components.HudPanel
import com.example.ui.components.SrpdmtSubScreenHeader
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.NeonRed
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianVoid
import com.example.ui.viewmodel.GalleryUiState

@Composable
fun GalleryScreen(
    uiState: GalleryUiState,
    initialTab: Int = 0,
    onRefresh: () -> Unit,
    onEnsureThumbnail: (VideoMediaItem) -> Unit,
    onRenameVideo: (VideoMediaItem, String) -> Unit,
    onDeleteVideo: (VideoMediaItem) -> Unit,
    onRenamePhoto: (PhotoMediaItem, String) -> Unit,
    onDeletePhoto: (PhotoMediaItem) -> Unit,
    onShareVideo: (VideoMediaItem) -> Unit,
    onSharePhoto: (PhotoMediaItem) -> Unit,
    onOpenVideoPlayer: (VideoMediaItem) -> Unit,
    onOpenPhotoViewer: (PhotoMediaItem) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }
    var renameTargetVideo by remember { mutableStateOf<VideoMediaItem?>(null) }
    var renameTargetPhoto by remember { mutableStateOf<PhotoMediaItem?>(null) }
    var deleteTargetVideo by remember { mutableStateOf<VideoMediaItem?>(null) }
    var deleteTargetPhoto by remember { mutableStateOf<PhotoMediaItem?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("gallery_screen")
    ) {
        SrpdmtSubScreenHeader(
            title = "Media Gallery",
            subtitle = "Movies/SRPDMT/ & Pictures/SRPDMT/",
            trailing = {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("gallery_refresh_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh gallery", tint = Color.White)
                }
            }
        )

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = NeonRed,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = NeonRed
                )
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.testTag("gallery_tab_videos"),
                text = { Text("VIDEOS (${uiState.videos.size})", style = MaterialTheme.typography.labelLarge) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.testTag("gallery_tab_photos"),
                text = { Text("PHOTOS (${uiState.photos.size})", style = MaterialTheme.typography.labelLarge) }
            )
        }

        if (selectedTab == 0) {
            if (uiState.videos.isEmpty()) {
                EmptyGalleryState(
                    title = "No Recorded Videos Yet",
                    message = "Recorded gameplay videos automatically save to Movies/SRPDMT/ and appear in your phone Gallery.",
                    isVideo = true
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.videos, key = { it.id }) { video ->
                        LaunchedEffect(video.id) { onEnsureThumbnail(video) }
                        VideoGalleryCard(
                            video = video,
                            thumbnail = uiState.thumbnails[video.id],
                            onPlay = { onOpenVideoPlayer(video) },
                            onRename = { renameTargetVideo = video },
                            onShare = { onShareVideo(video) },
                            onDelete = { deleteTargetVideo = video }
                        )
                    }
                }
            }
        } else {
            if (uiState.photos.isEmpty()) {
                EmptyGalleryState(
                    title = "No Screenshots Yet",
                    message = "Captured gameplay screenshots automatically save to Pictures/SRPDMT/ in PNG or JPEG format.",
                    isVideo = false
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.photos, key = { it.id }) { photo ->
                        PhotoGalleryTile(
                            photo = photo,
                            onPreview = { onOpenPhotoViewer(photo) },
                            onRename = { renameTargetPhoto = photo },
                            onShare = { onSharePhoto(photo) },
                            onDelete = { deleteTargetPhoto = photo }
                        )
                    }
                }
            }
        }
    }

    renameTargetVideo?.let { target ->
        RenameMediaDialog(
            initialName = target.displayName.substringBeforeLast("."),
            onDismiss = { renameTargetVideo = null },
            onConfirm = { newName ->
                onRenameVideo(target, newName)
                renameTargetVideo = null
            }
        )
    }

    renameTargetPhoto?.let { target ->
        RenameMediaDialog(
            initialName = target.displayName.substringBeforeLast("."),
            onDismiss = { renameTargetPhoto = null },
            onConfirm = { newName ->
                onRenamePhoto(target, newName)
                renameTargetPhoto = null
            }
        )
    }

    deleteTargetVideo?.let { target ->
        DeleteMediaDialog(
            fileName = target.displayName,
            onDismiss = { deleteTargetVideo = null },
            onConfirm = {
                onDeleteVideo(target)
                deleteTargetVideo = null
            }
        )
    }

    deleteTargetPhoto?.let { target ->
        DeleteMediaDialog(
            fileName = target.displayName,
            onDismiss = { deleteTargetPhoto = null },
            onConfirm = {
                onDeletePhoto(target)
                deleteTargetPhoto = null
            }
        )
    }
}

@Composable
private fun VideoGalleryCard(
    video: VideoMediaItem,
    thumbnail: android.graphics.Bitmap?,
    onPlay: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
            .testTag("video_card_${video.id}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(124.dp)
                    .height(74.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianVoid),
                contentAlignment = Alignment.Center
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail.asImageBitmap(),
                        contentDescription = video.displayName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = NeonRed)
                }
                Text(
                    text = FormatUtils.formatTimer(video.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.8f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = video.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${FormatUtils.formatBytes(video.sizeBytes)} • ${video.width}x${video.height}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onRename, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Rename", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onShare, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Share, contentDescription = "Share", tint = CyberCyan, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = NeonRed, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoGalleryTile(
    photo: PhotoMediaItem,
    onPreview: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onPreview)
            .testTag("photo_card_${photo.id}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Column {
            AsyncImage(
                model = photo.uri,
                contentDescription = photo.displayName,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.25f)
                    .background(ObsidianVoid),
                contentScale = ContentScale.Crop
            )
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = photo.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = FormatUtils.formatBytes(photo.sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onRename, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Rename", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onShare, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Share, contentDescription = "Share", tint = CyberCyan, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = NeonRed, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun VideoPlayerScreen(
    video: VideoMediaItem,
    onShare: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .testTag("video_player_screen")
    ) {
        SrpdmtSubScreenHeader(
            title = video.displayName,
            subtitle = "${FormatUtils.formatTimer(video.durationMs)} • ${FormatUtils.formatBytes(video.sizeBytes)}",
            onBack = onBack,
            trailing = {
                IconButton(onClick = onShare, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.Share, contentDescription = "Share video", tint = CyberCyan)
                }
            }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        val controller = MediaController(ctx)
                        controller.setAnchorView(this)
                        setMediaController(controller)
                        setVideoURI(video.uri)
                        setOnPreparedListener { start() }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun PhotoViewerScreen(
    photo: PhotoMediaItem,
    onShare: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .testTag("photo_viewer_screen")
    ) {
        SrpdmtSubScreenHeader(
            title = photo.displayName,
            subtitle = "${photo.width}x${photo.height} • ${FormatUtils.formatBytes(photo.sizeBytes)}",
            onBack = onBack,
            trailing = {
                IconButton(onClick = onShare, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Default.Share, contentDescription = "Share screenshot", tint = CyberCyan)
                }
            }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = photo.uri,
                contentDescription = photo.displayName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }
    }
}

@Composable
private fun EmptyGalleryState(title: String, message: String, isVideo: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        HudPanel {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isVideo) Icons.Default.Videocam else Icons.Default.PhotoLibrary,
                    contentDescription = null,
                    tint = if (isVideo) NeonRed else CyberCyan,
                    modifier = Modifier.size(44.dp)
                )
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RenameMediaDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename File", style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text("New file name") }
            )
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) onConfirm(text) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonRed)
            ) {
                Text("RENAME")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL") }
        }
    )
}

@Composable
private fun DeleteMediaDialog(
    fileName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Media?", style = MaterialTheme.typography.titleLarge) },
        text = { Text("Remove \"$fileName\" permanently from your device Gallery?") },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = NeonRed)
            ) {
                Text("DELETE")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL") }
        }
    )
}
