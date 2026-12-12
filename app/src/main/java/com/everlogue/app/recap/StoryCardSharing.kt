package com.everlogue.app.recap

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Each share has its own file so a receiver can finish reading an earlier card. */
suspend fun prepareStoryCardShare(context: Context, content: StoryCardContent, photo: Bitmap?): Intent =
    withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "story-cards").apply { check(isDirectory || mkdirs()) }
        val file = File(directory, "入景-${UUID.randomUUID()}.png")
        val bitmap = StoryCardRenderer.render(content, photo)
        try {
            file.outputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
                output.flush()
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.media", file)
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, "游览故事卡", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (error: Exception) {
            file.delete()
            throw error
        } finally {
            bitmap.recycle()
        }
    }
