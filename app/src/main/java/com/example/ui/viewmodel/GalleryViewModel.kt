package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SrpdmtApplication
import com.example.data.model.PhotoMediaItem
import com.example.data.model.VideoMediaItem
import com.example.service.CaptureEvent
import com.example.service.CaptureStateHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GalleryUiState(
    val isLoading: Boolean = true,
    val videos: List<VideoMediaItem> = emptyList(),
    val photos: List<PhotoMediaItem> = emptyList(),
    val thumbnails: Map<Long, Bitmap> = emptyMap(),
    val feedbackMessage: String? = null
)

class GalleryViewModel(application: Application) : AndroidViewModel(application) {
    private val mediaRepo = (application as SrpdmtApplication).container.mediaStoreRepository

    private val _uiState = MutableStateFlow(GalleryUiState())
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    init {
        refreshMedia()
        viewModelScope.launch {
            CaptureStateHolder.events.collect { event ->
                if (event is CaptureEvent.VideoSaved || event is CaptureEvent.ScreenshotSaved) {
                    refreshMedia()
                }
            }
        }
    }

    fun refreshMedia() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val videos = mediaRepo.loadVideos()
            val photos = mediaRepo.loadPhotos()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    videos = videos,
                    photos = photos
                )
            }
            videos.take(12).forEach { video ->
                launch {
                    val bmp = mediaRepo.loadVideoThumbnail(video)
                    if (bmp != null) {
                        _uiState.update { state ->
                            state.copy(thumbnails = state.thumbnails + (video.id to bmp))
                        }
                    }
                }
            }
        }
    }

    fun ensureThumbnail(video: VideoMediaItem) {
        if (_uiState.value.thumbnails.containsKey(video.id)) return
        viewModelScope.launch {
            val bmp = mediaRepo.loadVideoThumbnail(video)
            if (bmp != null) {
                _uiState.update { it.copy(thumbnails = it.thumbnails + (video.id to bmp)) }
            }
        }
    }

    fun renameVideo(item: VideoMediaItem, newName: String) {
        viewModelScope.launch {
            val ok = mediaRepo.renameMedia(item.uri, item.displayName, newName)
            _uiState.update {
                it.copy(feedbackMessage = if (ok) "Video renamed" else "Unable to rename video")
            }
            refreshMedia()
        }
    }

    fun renamePhoto(item: PhotoMediaItem, newName: String) {
        viewModelScope.launch {
            val ok = mediaRepo.renameMedia(item.uri, item.displayName, newName)
            _uiState.update {
                it.copy(feedbackMessage = if (ok) "Screenshot renamed" else "Unable to rename screenshot")
            }
            refreshMedia()
        }
    }

    fun deleteVideo(item: VideoMediaItem) {
        viewModelScope.launch {
            val ok = mediaRepo.deleteMedia(item.uri, item.id)
            _uiState.update {
                it.copy(feedbackMessage = if (ok) "Video deleted" else "Unable to delete video")
            }
            refreshMedia()
        }
    }

    fun deletePhoto(item: PhotoMediaItem) {
        viewModelScope.launch {
            val ok = mediaRepo.deleteMedia(item.uri)
            _uiState.update {
                it.copy(feedbackMessage = if (ok) "Screenshot deleted" else "Unable to delete screenshot")
            }
            refreshMedia()
        }
    }

    fun shareMedia(uri: Uri, mimeType: String, title: String) {
        val intent = mediaRepo.buildShareIntent(uri, mimeType, title)
        getApplication<Application>().startActivity(intent)
    }

    fun clearMessage() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}
