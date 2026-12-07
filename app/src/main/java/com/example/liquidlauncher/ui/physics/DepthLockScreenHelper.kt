package com.example.liquidlauncher.ui.physics

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.tasks.await

object DepthLockScreenHelper {

    suspend fun extractForegroundSubject(wallpaper: Bitmap): Bitmap? {
        return try {
            val options = SubjectSegmenterOptions.Builder()
                .enableForegroundBitmap()
                .build()
            val segmenter = SubjectSegmentation.getClient(options)
            val inputImage = InputImage.fromBitmap(wallpaper, 0)
            val result = segmenter.process(inputImage).await()
            result.foregroundBitmap
        } catch (_: Exception) {
            null
        }
    }
}
