package com.muzrc.devguard.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.Drawable
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap
import com.muzrc.devguard.R
import com.muzrc.devguard.SafeLaunchActivity

object ShortcutHelper {

    private const val EXTRA_SHORTCUT_UID = "extra_shortcut_uid"

    fun isPinSupported(context: Context): Boolean {
        return ShortcutManagerCompat.isRequestPinShortcutSupported(context)
    }

    fun pinSafeShortcut(context: Context, app: InstalledAppItem): Boolean {
        val icon = buildBadgedShortcutIcon(context, app.icon)
        val shortLabel = "${app.label} • Safe"
        val longLabel = "Buka ${app.label} (DevGuard Safe)"

        // Daftarkan juga sebagai Dynamic Shortcut (sandaran: tekan lama ikon DevGuard -> seret ke Home Screen)
        pushDynamicSafeShortcut(
            context = context,
            app = app,
            icon = icon,
            shortLabel = shortLabel,
            longLabel = longLabel
        )

        if (!isPinSupported(context)) return false

        val uniqueStamp = System.currentTimeMillis()
        val launchIntent = Intent(context, SafeLaunchActivity::class.java).apply {
            action = SafeLaunchActivity.ACTION_SAFE_LAUNCH
            putExtra(SafeLaunchActivity.EXTRA_TARGET_PACKAGE, app.packageName)
            putExtra(SafeLaunchActivity.EXTRA_TARGET_LABEL, app.label)
            putExtra(EXTRA_SHORTCUT_UID, uniqueStamp)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        val shortcutId = "safe_${app.packageName}_$uniqueStamp"

        val shortcutInfo = ShortcutInfoCompat.Builder(context, shortcutId)
            .setShortLabel(shortLabel)
            .setLongLabel(longLabel)
            .setIcon(icon)
            .setIntent(launchIntent)
            .build()

        return ShortcutManagerCompat.requestPinShortcut(context, shortcutInfo, null)
    }

    private fun pushDynamicSafeShortcut(
        context: Context,
        app: InstalledAppItem,
        icon: IconCompat,
        shortLabel: String,
        longLabel: String
    ) {
        runCatching {
            val dynamicIntent = Intent(context, SafeLaunchActivity::class.java).apply {
                action = SafeLaunchActivity.ACTION_SAFE_LAUNCH
                putExtra(SafeLaunchActivity.EXTRA_TARGET_PACKAGE, app.packageName)
                putExtra(SafeLaunchActivity.EXTRA_TARGET_LABEL, app.label)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }

            val dynamicInfo = ShortcutInfoCompat.Builder(context, "dyn_safe_${app.packageName}")
                .setShortLabel(shortLabel)
                .setLongLabel(longLabel)
                .setIcon(icon)
                .setIntent(dynamicIntent)
                .build()

            ShortcutManagerCompat.pushDynamicShortcut(context, dynamicInfo)
        }
    }

    private fun buildBadgedShortcutIcon(context: Context, appDrawable: Drawable?): IconCompat {
        if (appDrawable == null) {
            return IconCompat.createWithResource(context, R.mipmap.ic_launcher)
        }

        return try {
            val size = 192
            val baseBitmap = appDrawable.toBitmap(width = size, height = size, config = Bitmap.Config.ARGB_8888)
            val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            canvas.drawBitmap(baseBitmap, 0f, 0f, null)

            // Draw a crisp DevGuard shield badge on bottom-right corner
            val badgeRadius = size * 0.21f
            val cx = size - badgeRadius - 6f
            val cy = size - badgeRadius - 6f

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                style = Paint.Style.FILL
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#38BDF8")
                style = Paint.Style.STROKE
                strokeWidth = 5f
            }
            canvas.drawCircle(cx, cy, badgeRadius, bgPaint)
            canvas.drawCircle(cx, cy, badgeRadius - 2f, borderPaint)

            val shieldPath = Path().apply {
                val w = badgeRadius * 0.56f
                val h = badgeRadius * 0.68f
                moveTo(cx, cy - h * 0.78f)
                lineTo(cx + w, cy - h * 0.35f)
                lineTo(cx + w, cy + h * 0.15f)
                cubicTo(cx + w, cy + h * 0.58f, cx + w * 0.45f, cy + h * 0.85f, cx, cy + h)
                cubicTo(cx - w * 0.45f, cy + h * 0.85f, cx - w, cy + h * 0.58f, cx - w, cy + h * 0.15f)
                lineTo(cx - w, cy - h * 0.35f)
                close()
            }
            val shieldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#38BDF8")
                style = Paint.Style.FILL
            }
            canvas.drawPath(shieldPath, shieldPaint)

            IconCompat.createWithBitmap(output)
        } catch (_: Exception) {
            IconCompat.createWithResource(context, R.mipmap.ic_launcher)
        }
    }
}
