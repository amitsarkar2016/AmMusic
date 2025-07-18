package com.codetaker.ammusic.ui.player

import android.content.Context
import androidx.appcompat.app.AlertDialog
import com.codetaker.ammusic.R
import com.codetaker.ammusic.models.Song
import com.codetaker.ammusic.utils.AudioMetadataHelper
import com.codetaker.ammusic.utils.GeneralFunctions.formatTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

object TrackDetailsDialog {
    fun show(context: Context, scope: CoroutineScope, song: Song) {
        scope.launch {
            val details = withContext(Dispatchers.IO) {
                AudioMetadataHelper.extractTrackDetails(song.filePath)
            }
            val sizeMb = details.fileSizeBytes / (1024.0 * 1024.0)
            val message = buildString {
                appendLine("Title: ${song.title}")
                appendLine("Artist: ${song.artist}")
                appendLine("Album: ${song.album}")
                appendLine("Duration: ${formatTime(song.duration)}")
                appendLine("Format: ${details.format}")
                if (details.bitrateKbps > 0) appendLine("Bitrate: ${details.bitrateKbps} kbps")
                if (details.sampleRateHz > 0) appendLine("Sample Rate: ${details.sampleRateHz} Hz")
                appendLine(String.format(Locale.getDefault(), "Size: %.2f MB", sizeMb))
                append("Path: ${details.filePath}")
            }
            AlertDialog.Builder(context)
                .setTitle(R.string.song_info)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }
}
