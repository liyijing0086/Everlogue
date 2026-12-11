package com.everlogue.app.media

/**
 * Decisions for the camera round trip, kept free of Android types so they can run as JVM tests.
 * The activity result alone is not proof of a usable photo: the camera app may return `false`,
 * or `true` while leaving an empty file.
 */
enum class CaptureDisposition { IMPORT, DISCARD_CANCELLED, DISCARD_EMPTY }

object CaptureResultPolicy {
    fun authority(packageName: String): String = "$packageName.photos"

    /** Captures served by this app's FileProvider stay readable without a persisted URI grant. */
    fun isOwnCapture(authority: String?, packageName: String): Boolean =
        authority != null && authority == authority(packageName)

    fun decide(saved: Boolean, fileSize: Long): CaptureDisposition = when {
        !saved -> CaptureDisposition.DISCARD_CANCELLED
        fileSize <= 0L -> CaptureDisposition.DISCARD_EMPTY
        else -> CaptureDisposition.IMPORT
    }
}