package org.mupl.app.save

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import org.mupl.app.R
import org.mupl.app.i18n.UiText
import java.io.File
import java.nio.ByteBuffer

/**
 * webm/mp4에서 오디오 트랙만 떼어 재인코딩 없이 remux한다.
 * Android 내장 MediaExtractor + MediaMuxer 사용 (의존성 0).
 *
 * 실패하면(extractor가 파일을 못 읽음, muxer가 코덱/timestamp를 거부 등) 원본을 그대로 보관한다.
 * 오디오 트랙이 아예 없으면 NoAudio를 돌려주고 저장하지 않는다.
 */
object AudioRemuxer {

    sealed interface Result {
        /** 오디오만 남긴 파일 */
        data class Remuxed(val file: File, val mime: String) : Result
        /** remux 실패 또는 이미 오디오 전용 → 원본 보관 */
        data class Original(val file: File, val reason: UiText) : Result
        /** 오디오 트랙 없음 */
        data object NoAudio : Result
    }

    private const val TAG = "AudioRemuxer"

    /**
     * @param input 다운로드된 원본 파일 (호출 후 이동되거나 삭제될 수 있음)
     * @param outDir 라이브러리 디렉터리
     * @param baseName 확장자를 뺀 출력 파일명
     * @param originalExt 원본 확장자 (fallback 시 사용, 예: "webm")
     * @param remux false면 오디오 트랙 유무만 확인하고 원본을 그대로 보관한다 (설정: 원본 파일 그대로 저장)
     */
    fun extractAudio(input: File, outDir: File, baseName: String, originalExt: String, remux: Boolean = true): Result {
        val extractor = MediaExtractor()
        var audioIndex = -1
        var audioFormat: MediaFormat? = null
        var hasVideo = false
        try {
            extractor.setDataSource(input.absolutePath)
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                when {
                    mime.startsWith("audio/") && audioIndex < 0 -> { audioIndex = i; audioFormat = f }
                    mime.startsWith("video/") -> hasVideo = true
                }
            }
        } catch (e: Exception) {
            extractor.release()
            Log.w(TAG, "extractor failed: ${e.message}")
            return keepOriginal(input, outDir, baseName, originalExt, UiText.of(R.string.reason_extractor_failed, e.message ?: e.javaClass.simpleName))
        }

        if (audioIndex < 0 || audioFormat == null) {
            extractor.release()
            return Result.NoAudio
        }
        if (!remux) {
            extractor.release()
            return keepOriginal(input, outDir, baseName, originalExt, UiText.of(R.string.reason_setting_original))
        }
        if (!hasVideo) {
            extractor.release()
            return keepOriginal(input, outDir, baseName, originalExt, UiText.of(R.string.reason_audio_only))
        }

        val mime = audioFormat.getString(MediaFormat.KEY_MIME)!!
        val channels = if (audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT))
            audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
        // MediaMuxer(WebM)는 multistream Opus의 channel mapping(stream/coupled 수)을 잘못 다시 쓴다.
        // 실측: 8ch 파일이 streams=5,coupled=3 → 8,0으로 바뀌어 디코딩 불가. 이런 파일은 원본 보관.
        if (mime == MediaFormat.MIMETYPE_AUDIO_OPUS && channels > 2) {
            extractor.release()
            return keepOriginal(input, outDir, baseName, originalExt, UiText.of(R.string.reason_multichannel, channels))
        }
        val (container, ext) = when (mime) {
            MediaFormat.MIMETYPE_AUDIO_OPUS, MediaFormat.MIMETYPE_AUDIO_VORBIS ->
                MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM to "webm"
            MediaFormat.MIMETYPE_AUDIO_AAC ->
                MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4 to "m4a"
            else -> {
                extractor.release()
                return keepOriginal(input, outDir, baseName, originalExt, UiText.of(R.string.reason_unsupported_codec, mime))
            }
        }

        val part = File(outDir, "$baseName.$ext.part")
        var muxer: MediaMuxer? = null
        try {
            muxer = MediaMuxer(part.absolutePath, container)
            val dst = muxer.addTrack(audioFormat)
            muxer.start()
            extractor.selectTrack(audioIndex)

            val maxInput = if (audioFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE))
                audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 0
            val buffer = ByteBuffer.allocate(maxOf(maxInput, 256 * 1024))
            val info = MediaCodec.BufferInfo()
            var samples = 0
            var lastPts = Long.MIN_VALUE
            while (true) {
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                // muxer는 단조 증가 timestamp를 요구한다. 음수(preroll)나 역행은 보정.
                val pts = maxOf(extractor.sampleTime, 0L, lastPts + 1)
                info.set(0, size, pts, MediaCodec.BUFFER_FLAG_KEY_FRAME)
                muxer.writeSampleData(dst, buffer, info)
                lastPts = pts
                samples++
                extractor.advance()
            }
            muxer.stop()
            muxer.release()
            muxer = null
            if (samples == 0) throw IllegalStateException("no audio samples")
            if (mime == MediaFormat.MIMETYPE_AUDIO_OPUS) restoreOpusPreSkip(audioFormat, part)

            val out = File(outDir, "$baseName.$ext")
            out.delete()
            if (!part.renameTo(out)) throw IllegalStateException("rename failed")
            input.delete()
            return Result.Remuxed(out, mime)
        } catch (e: Exception) {
            Log.w(TAG, "remux failed ($mime): ${e.message}")
            part.delete()
            return keepOriginal(input, outDir, baseName, originalExt, UiText.of(R.string.reason_remux_failed, mime, e.message ?: e.javaClass.simpleName))
        } finally {
            runCatching { muxer?.release() }
            extractor.release()
        }
    }

    /**
     * MediaMuxer는 OpusHead의 pre-skip을 0으로 쓰고 CodecDelay도 넣지 않는다 (실측).
     * 원본 OpusHead(csd-0)의 pre-skip(offset 10, uint16 LE)을 출력 파일의 OpusHead에 같은 자리로 덮어쓴다.
     * 길이가 바뀌지 않는 in-place 패치라 컨테이너 구조는 그대로다.
     */
    private fun restoreOpusPreSkip(format: MediaFormat, file: File) {
        val csd0 = format.getByteBuffer("csd-0") ?: return
        val head = ByteArray(csd0.remaining()).also { csd0.duplicate().get(it) }
        if (head.size < 19 || String(head, 0, 8, Charsets.US_ASCII) != "OpusHead") return
        val preSkipLo = head[10]
        val preSkipHi = head[11]
        if (preSkipLo == 0.toByte() && preSkipHi == 0.toByte()) return

        java.io.RandomAccessFile(file, "rw").use { raf ->
            val window = ByteArray(minOf(raf.length(), 64L * 1024).toInt())
            raf.readFully(window)
            val magic = "OpusHead".toByteArray(Charsets.US_ASCII)
            val pos = (0..window.size - 19).firstOrNull { i ->
                magic.indices.all { window[i + it] == magic[it] }
            } ?: return
            // 채널 수가 원본과 같은지 확인한 뒤에만 패치
            if (window[pos + 9] != head[9]) return
            raf.seek(pos + 10L)
            raf.write(byteArrayOf(preSkipLo, preSkipHi))
        }
    }

    private fun keepOriginal(input: File, outDir: File, baseName: String, ext: String, reason: UiText): Result {
        val out = File(outDir, "$baseName.$ext")
        out.delete()
        if (!input.renameTo(out)) {
            input.copyTo(out, overwrite = true)
            input.delete()
        }
        return Result.Original(out, reason)
    }
}
