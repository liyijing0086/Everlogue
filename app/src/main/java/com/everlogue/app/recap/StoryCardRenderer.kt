package com.everlogue.app.recap

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

/** Renders a completed trip with its optional, currently readable photo. */
object StoryCardRenderer {
    fun render(content: StoryCardContent, photo: Bitmap? = null): Bitmap {
        val bitmap = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(247, 245, 239))
        val ink = Color.rgb(49, 94, 80)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }
        canvas.drawRoundRect(48f, 48f, 852f, 1152f, 32f, 32f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        fun line(text: String, top: Int, size: Float, color: Int = ink) {
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textSize = size
            }
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, textPaint, 680)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).build()
            canvas.save()
            canvas.translate(110f, top.toFloat())
            layout.draw(canvas)
            canvas.restore()
        }
        line("入景", 125, 68f)
        line("西湖 · ${content.theme}", 255, 42f)
        canvas.drawRect(110f, 345f, 790f, 348f, paint)
        line("这一程，你带去了", 410, 32f, Color.DKGRAY)
        line(content.scenery, 475, 88f)
        if (photo != null) {
            val left = 110f
            val top = 600f
            val width = 680f
            val height = 330f
            canvas.save()
            canvas.clipRect(left, top, left + width, top + height)
            canvas.drawColor(Color.rgb(244, 242, 236))
            val scale = minOf(width / photo.width, height / photo.height)
            val drawnWidth = photo.width * scale
            val drawnHeight = photo.height * scale
            canvas.drawBitmap(photo, null, android.graphics.RectF(
                left + (width - drawnWidth) / 2, top + (height - drawnHeight) / 2,
                left + (width + drawnWidth) / 2, top + (height + drawnHeight) / 2), paint)
            canvas.restore()
            line("清河坊 · 乡音 ${content.phrase}", 960, 30f)
            line(content.ending, 1020, 32f, Color.DKGRAY)
        } else {
            line("清河坊 · 乡音 ${content.phrase}", 645, 32f)
            line(content.ending, 735, 42f, Color.DKGRAY)
        }
        line("游览故事卡", 1100, 24f, Color.GRAY)
        return bitmap
    }
}
