package com.codetaker.ammusic.utils

import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.ImageView
import androidx.palette.graphics.Palette
import coil.load
import coil.transform.RoundedCornersTransformation
import com.codetaker.ammusic.R
import com.codetaker.ammusic.models.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

data class AudioTrackDetails(
    val format: String,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val fileSizeBytes: Long,
    val filePath: String,
)

object AudioMetadataHelper {
    private val ioScope = CoroutineScope(Dispatchers.IO)

    fun loadSongArtwork(
        imageView: ImageView,
        song: Song,
        cornerRadiusPx: Float,
        onPaletteColor: ((Int) -> Unit)? = null,
    ) {
        val artUri = song.albumArtPath?.let { Uri.parse(it) }
        imageView.tag = song.filePath
        imageView.load(artUri) {
            crossfade(true)
            allowHardware(onPaletteColor == null)
            placeholder(R.drawable.logo)
            error(R.drawable.logo)
            transformations(RoundedCornersTransformation(cornerRadiusPx))
            listener(
                onSuccess = { _, result ->
                    if (onPaletteColor != null && imageView.tag == song.filePath) {
                        val bmp = (result.drawable as? BitmapDrawable)?.bitmap
                        if (bmp != null) {
                            Palette.from(bmp).generate { palette ->
                                val color = palette?.getMutedColor(0)
                                    ?.takeIf { it != 0 }
                                    ?: palette?.getDominantColor(0)
                                    ?: 0
                                if (color != 0 && imageView.tag == song.filePath) {
                                    onPaletteColor(color)
                                }
                            }
                        }
                    }
                },
                onError = { _, _ ->
                    ioScope.launch {
                        val embedded = extractEmbeddedArt(song.filePath) ?: return@launch
                        withContext(Dispatchers.Main) {
                            if (imageView.tag == song.filePath) {
                                imageView.load(embedded) {
                                    crossfade(true)
                                    allowHardware(onPaletteColor == null)
                                    placeholder(R.drawable.logo)
                                    error(R.drawable.logo)
                                    transformations(RoundedCornersTransformation(cornerRadiusPx))
                                    listener(
                                        onSuccess = { _, result ->
                                            if (onPaletteColor != null && imageView.tag == song.filePath) {
                                                val bmp = (result.drawable as? BitmapDrawable)?.bitmap
                                                if (bmp != null) {
                                                    Palette.from(bmp).generate { palette ->
                                                        val color = palette?.getMutedColor(0)
                                                            ?.takeIf { it != 0 }
                                                            ?: palette?.getDominantColor(0)
                                                            ?: 0
                                                        if (color != 0 && imageView.tag == song.filePath) {
                                                            onPaletteColor(color)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            )
        }
    }

    fun extractEmbeddedArt(filePath: String): ByteArray? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(filePath)
            retriever.embeddedPicture
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun extractTrackDetails(filePath: String): AudioTrackDetails {
        val file = File(filePath)
        val retriever = MediaMetadataRetriever()
        var bitrateKbps = 0
        var sampleRateHz = 0
        var mimeType = ""
        try {
            retriever.setDataSource(filePath)
            bitrateKbps = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull() ?: 0) / 1000
            sampleRateHz = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                ?.toIntOrNull() ?: 0
            mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                .orEmpty()
        } catch (_: Exception) {
            // Fall back to file extension below
        } finally {
            runCatching { retriever.release() }
        }
        val format = mimeType.substringAfter('/', "").ifEmpty { file.extension }.uppercase()
        return AudioTrackDetails(
            format = format.ifEmpty { "AUDIO" },
            bitrateKbps = bitrateKbps,
            sampleRateHz = sampleRateHz,
            fileSizeBytes = if (file.exists()) file.length() else 0L,
            filePath = filePath
        )
    }

    fun extractLyrics(filePath: String): ParsedLyrics? {
        val audioFile = File(filePath)
        val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
        if (lrcFile.exists() && lrcFile.canRead()) {
            val raw = runCatching { lrcFile.readText() }.getOrNull()
            if (!raw.isNullOrBlank()) {
                val parsed = LyricsParser.parse(raw)
                if (parsed.lines.isNotEmpty()) return parsed
            }
        }
        val embeddedText = readId3UsltLyrics(audioFile)
        if (!embeddedText.isNullOrBlank()) {
            val parsed = LyricsParser.parse(embeddedText)
            if (parsed.lines.isNotEmpty()) return parsed
        }
        return null
    }

    private fun readId3UsltLyrics(file: File): String? {
        if (!file.exists() || !file.canRead() || file.length() < 10) return null
        return runCatching {
            file.inputStream().buffered().use { input ->
                val header = ByteArray(10)
                if (input.read(header) < 10) return null
                if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
                    return null
                }
                val majorVersion = header[3].toInt() and 0xFF
                val tagSize = syncSafeToInt(header, 6).coerceAtMost(2 * 1024 * 1024)
                val tagBytes = ByteArray(tagSize)
                var read = 0
                while (read < tagSize) {
                    val count = input.read(tagBytes, read, tagSize - read)
                    if (count <= 0) break
                    read += count
                }
                parseUsltFromId3Bytes(tagBytes, read, majorVersion)
            }
        }.getOrNull()
    }

    private fun parseUsltFromId3Bytes(bytes: ByteArray, length: Int, majorVersion: Int): String? {
        var offset = 0
        while (offset + 10 <= length) {
            val frameId = String(bytes, offset, 4, StandardCharsets.ISO_8859_1)
            if (frameId.all { it == '\u0000' }) break
            val frameSize = if (majorVersion >= 4) {
                syncSafeToInt(bytes, offset + 4)
            } else {
                ((bytes[offset + 4].toInt() and 0xFF) shl 24) or
                    ((bytes[offset + 5].toInt() and 0xFF) shl 16) or
                    ((bytes[offset + 6].toInt() and 0xFF) shl 8) or
                    (bytes[offset + 7].toInt() and 0xFF)
            }
            if (frameSize <= 0 || offset + 10 + frameSize > length) break
            if (frameId == "USLT" && frameSize > 4) {
                val payloadStart = offset + 10
                val encodingByte = bytes[payloadStart].toInt() and 0xFF
                val charset = id3Charset(encodingByte)
                val textRegionStart = payloadStart + 4 // skip encoding + 3-byte language
                val payloadEnd = payloadStart + frameSize
                val descriptorEnd = findNullTerminator(bytes, textRegionStart, payloadEnd, encodingByte)
                val lyricsStart = if (descriptorEnd < payloadEnd) descriptorEnd else textRegionStart
                return String(bytes, lyricsStart, payloadEnd - lyricsStart, charset)
                    .trim('\u0000', ' ', '\r', '\n')
            }
            offset += 10 + frameSize
        }
        return null
    }

    private fun syncSafeToInt(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0x7F) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
            (bytes[offset + 3].toInt() and 0x7F)
    }

    private fun id3Charset(encoding: Int): Charset = when (encoding) {
        1 -> StandardCharsets.UTF_16
        2 -> StandardCharsets.UTF_16BE
        3 -> StandardCharsets.UTF_8
        else -> StandardCharsets.ISO_8859_1
    }

    private fun findNullTerminator(
        bytes: ByteArray,
        start: Int,
        end: Int,
        encoding: Int,
    ): Int {
        val twoByte = encoding == 1 || encoding == 2
        var i = start
        if (twoByte) {
            while (i + 1 < end) {
                if (bytes[i] == 0.toByte() && bytes[i + 1] == 0.toByte()) return i + 2
                i += 2
            }
        } else {
            while (i < end) {
                if (bytes[i] == 0.toByte()) return i + 1
                i++
            }
        }
        return start
    }
}
