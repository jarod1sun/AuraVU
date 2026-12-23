package com.auravu.meter.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Captures the live hardware-rendered AuraVU meter surface via PixelCopy (API 26+)
 * and launches the native Android Share Sheet with a crisp PNG snapshot.
 */
object ShareHelper {

    fun captureAndShare(activity: Activity) {
        val decorView = activity.window?.decorView ?: return
        val w = decorView.width
        val h = decorView.height
        if (w <= 0 || h <= 0) return

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val mainHandler = Handler(Looper.getMainLooper())

        try {
            PixelCopy.request(
                activity.window,
                bitmap,
                { copyResult ->
                    if (copyResult == PixelCopy.SUCCESS) {
                        saveAndLaunchShare(activity, bitmap)
                    } else {
                        // Fallback to software view draw
                        fallbackDrawAndShare(activity, bitmap)
                    }
                },
                mainHandler
            )
        } catch (_: Exception) {
            fallbackDrawAndShare(activity, bitmap)
        }
    }

    private fun fallbackDrawAndShare(activity: Activity, bitmap: Bitmap) {
        try {
            val canvas = Canvas(bitmap)
            activity.window.decorView.draw(canvas)
            saveAndLaunchShare(activity, bitmap)
        } catch (_: Exception) {
            bitmap.recycle()
            Toast.makeText(activity, "截图失败，请稍后重试", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveAndLaunchShare(activity: Activity, bitmap: Bitmap) {
        try {
            val shareDir = File(activity.cacheDir, "shares").apply { mkdirs() }
            // Keep cache tidy (retain only last 5 captures)
            shareDir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach {
                it.delete()
            }

            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val outFile = File(shareDir, "AuraVU_$stamp.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                fos.flush()
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(
                activity,
                "${activity.packageName}.fileprovider",
                outFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "AuraVU 桌面 Hi-Fi 拾音表 · https://github.com/jarod1sun/AuraVU")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(Intent.createChooser(shareIntent, "分享 AuraVU 仪表画面"))
        } catch (_: Exception) {
            Toast.makeText(activity, "分享截图失败，请重试", Toast.LENGTH_SHORT).show()
        }
    }
}
