package com.everlogue.app.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri

/** A-side temporary media adapter, keyed by the persisted trip ID. */
class TripPhotoStore(private val context: Context) {
    private val preferences = context.getSharedPreferences("trip-photos", Context.MODE_PRIVATE)

    fun uri(tripId: String): Uri? = preferences.getString(tripId, null)?.let(Uri::parse)

    fun select(tripId: String, selected: Uri): Boolean = try {
        context.contentResolver.takePersistableUriPermission(selected, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // Validate before replacing the previous photo; cancellation never calls this method.
        context.contentResolver.openInputStream(selected)?.use { it.read() >= 0 } == true &&
            preferences.edit().putString(tripId, selected.toString()).commit()
    } catch (_: Exception) { false }

    fun decode(tripId: String, maxSide: Int = 1200): Bitmap? {
        val selected = uri(tripId) ?: return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(selected)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(selected)?.use { BitmapFactory.decodeStream(it, null, options) }
        } catch (_: Exception) { null }
    }
}
