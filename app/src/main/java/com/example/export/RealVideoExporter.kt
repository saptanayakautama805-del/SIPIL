package com.example.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.view.Surface
import androidx.core.content.FileProvider
import com.example.domain.AtmospherePreset
import com.example.domain.BuildingGeometrySpec
import com.example.domain.CameraPathMode
import com.example.domain.LumionSceneRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object RealVideoExporter {

    private const val WIDTH = 640
    private const val HEIGHT = 360
    private const val FRAME_RATE = 24
    private const val BIT_RATE = 2_200_000

    suspend fun exportWalkthroughMp4(
        context: Context,
        spec: BuildingGeometrySpec,
        atmosphere: AtmospherePreset,
        cameraMode: CameraPathMode,
        sunAzimuthDeg: Float,
        aiRenderBitmap: Bitmap? = null,
        onProgress: (Float) -> Unit = {}
    ): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        val outFile = File(dir, "SipilNusa_VideoReal_${System.currentTimeMillis()}.mp4")

        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, WIDTH, HEIGHT).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
                setInteger(MediaFormat.KEY_FRAME_RATE, FRAME_RATE)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        } catch (_: Exception) {
            val safeFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, WIDTH, HEIGHT).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 1_200_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, FRAME_RATE)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            codec.configure(safeFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        }
        val inputSurface: Surface = codec.createInputSurface()
        codec.start()

        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var muxerStarted = false

        val totalWalkthroughFrames = FRAME_RATE * 5 // 5 seconds smooth walkthrough
        val aiHoldFrames = if (aiRenderBitmap != null) FRAME_RATE * 2 else 0 // +2 sec AI photorealistic finale
        val totalFrames = totalWalkthroughFrames + aiHoldFrames
        val bufferInfo = MediaCodec.BufferInfo()

        fun drainEncoder(endOfStream: Boolean) {
            if (endOfStream) {
                codec.signalEndOfInputStream()
            }
            while (true) {
                val outputIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream) break
                    }
                    outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (muxerStarted) {
                            throw IllegalStateException("Format changed twice during MP4 encoding")
                        }
                        trackIndex = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                    outputIndex >= 0 -> {
                        val encodedData = codec.getOutputBuffer(outputIndex)
                            ?: throw IllegalStateException("Null encoder output buffer")
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            bufferInfo.size = 0
                        }
                        if (bufferInfo.size != 0 && muxerStarted) {
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                        }
                        codec.releaseOutputBuffer(outputIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            break
                        }
                    }
                }
            }
        }

        try {
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val destRect = Rect(0, 0, WIDTH, HEIGHT)

            for (frameIdx in 0 until totalFrames) {
                val canvas = inputSurface.lockCanvas(null)
                try {
                    if (frameIdx < totalWalkthroughFrames) {
                        val progress = frameIdx.toFloat() / totalWalkthroughFrames.toFloat()
                        LumionSceneRenderer.drawRealArchitecturalFrame(
                            canvas = canvas,
                            width = WIDTH.toFloat(),
                            height = HEIGHT.toFloat(),
                            spec = spec,
                            cameraProgress = progress,
                            manualOrbitDeg = 28f,
                            sunAzimuthDeg = sunAzimuthDeg,
                            atmosphere = atmosphere,
                            cameraMode = cameraMode,
                            showWatermark = true
                        )
                    } else if (aiRenderBitmap != null) {
                        // Cross-fade into AI Photorealistic Render finale
                        val aiProgress = (frameIdx - totalWalkthroughFrames).toFloat() / aiHoldFrames.coerceAtLeast(1)
                        val fadeAlpha = ((aiProgress * 2.5f).coerceIn(0f, 1f) * 255).toInt()
                        if (fadeAlpha < 255) {
                            LumionSceneRenderer.drawRealArchitecturalFrame(
                                canvas = canvas,
                                width = WIDTH.toFloat(),
                                height = HEIGHT.toFloat(),
                                spec = spec,
                                cameraProgress = 1f,
                                manualOrbitDeg = 28f,
                                sunAzimuthDeg = sunAzimuthDeg,
                                atmosphere = atmosphere,
                                cameraMode = cameraMode,
                                showWatermark = true
                            )
                        }
                        bitmapPaint.alpha = fadeAlpha
                        canvas.drawBitmap(aiRenderBitmap, null, destRect, bitmapPaint)
                    }
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                drainEncoder(endOfStream = false)
                onProgress((frameIdx + 1).toFloat() / totalFrames.toFloat())
            }

            drainEncoder(endOfStream = true)
        } finally {
            try {
                codec.stop()
            } catch (_: Exception) {
            }
            codec.release()
            inputSurface.release()
            if (muxerStarted) {
                try {
                    muxer.stop()
                } catch (_: Exception) {
                }
            }
            muxer.release()
        }

        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }
}
