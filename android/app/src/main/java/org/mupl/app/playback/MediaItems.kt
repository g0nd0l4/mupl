package org.mupl.app.playback

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import org.mupl.app.model.Track
import java.io.File

fun Track.toMediaItem(libraryDir: File): MediaItem? {
    val uri = playUri(libraryDir) ?: return null
    return MediaItem.Builder()
        .setMediaId(id)
        .setUri(uri)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(subtitle.ifBlank { null })
                .setArtworkUri(thumbnailUrl?.let(Uri::parse))
                .build()
        )
        .build()
}
