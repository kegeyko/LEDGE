package com.ledge.app.media

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.palette.graphics.Palette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NowPlayingInfo(
    val title: String? = null,
    val artist: String? = null,
    val paletteColors: List<Triple<Int, Int, Int>> = emptyList(),
    val albumArt: Bitmap? = null
)

object NowPlayingState {
    private val _state = MutableStateFlow(NowPlayingInfo())
    val state: StateFlow<NowPlayingInfo> = _state.asStateFlow()

    fun update(info: NowPlayingInfo) {
        _state.value = info
    }

    fun isNotificationAccessEnabled(context: Context): Boolean {
        val cn = ComponentName(context, NowPlayingListenerService::class.java)
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        return flat != null && flat.contains(cn.flattenToString())
    }
}

class NowPlayingListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching {
            activeNotifications?.forEach { inspectNotification(it) }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        inspectNotification(sbn)
    }

    @Suppress("DEPRECATION")
    private fun inspectNotification(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return
        val isMedia = extras.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
            notification.category == Notification.CATEGORY_TRANSPORT
        if (!isMedia) return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.takeIf { it.isNotBlank() }
            ?: return
        val artist = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()

        val bitmap: Bitmap? = runCatching {
            val largeIconObj = notification.getLargeIcon()
            val fromIcon = largeIconObj?.loadDrawable(this)?.let { drawable ->
                if (drawable is BitmapDrawable && drawable.bitmap != null) {
                    drawable.bitmap
                } else {
                    val w = drawable.intrinsicWidth.coerceIn(1, 256)
                    val h = drawable.intrinsicHeight.coerceIn(1, 256)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    drawable.setBounds(0, 0, canvas.width, canvas.height)
                    drawable.draw(canvas)
                    bmp
                }
            }
            fromIcon ?: extras.getParcelable<Bitmap>(Notification.EXTRA_LARGE_ICON)
        }.getOrNull()

        val colors = if (bitmap != null) {
            extractVividColors(bitmap)
        } else {
            NowPlayingState.state.value.paletteColors
        }

        NowPlayingState.update(
            NowPlayingInfo(
                title = title,
                artist = artist,
                paletteColors = colors,
                albumArt = bitmap
            )
        )
    }

    private fun extractVividColors(bitmap: Bitmap): List<Triple<Int, Int, Int>> {
        val palette = runCatching {
            Palette.from(bitmap).maximumColorCount(12).generate()
        }.getOrNull() ?: return emptyList()

        val candidates = listOfNotNull(
            palette.vibrantSwatch?.rgb,
            palette.lightVibrantSwatch?.rgb,
            palette.dominantSwatch?.rgb,
            palette.mutedSwatch?.rgb,
            palette.darkVibrantSwatch?.rgb
        ).distinct()

        return candidates.take(3).map { boostSaturation(it) }
    }

    private fun boostSaturation(colorInt: Int): Triple<Int, Int, Int> {
        val hsv = FloatArray(3)
        Color.colorToHSV(colorInt, hsv)
        hsv[1] = (hsv[1] * 1.25f).coerceIn(0.45f, 1f)
        hsv[2] = hsv[2].coerceAtLeast(0.75f)
        val vivid = Color.HSVToColor(hsv)
        return Triple(Color.red(vivid), Color.green(vivid), Color.blue(vivid))
    }
}
