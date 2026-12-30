package com.example.passwordvault.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DateTimeUtils {
    private val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)

    fun format(timestamp: Long): String = formatter.format(Date(timestamp))

    fun formatRelativeExpire(expireAt: Long): String {
        val days = ((expireAt - System.currentTimeMillis()) / (24 * 60 * 60 * 1000L)).coerceAtLeast(0)
        return "预计 ${days + 1} 天后永久删除"
    }
}

object FileOpener {
    fun openUrl(context: Context, url: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        } catch (e: IllegalArgumentException) {
            false
        }
    }
}
