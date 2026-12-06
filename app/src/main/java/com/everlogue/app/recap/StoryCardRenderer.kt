package com.everlogue.app.recap

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

/** The same layout is used by the on-screen preview and the saved PNG. */
object StoryCardRenderer {
    fun render(content: StoryCardContent, photo: Bitmap? = null): Bitmap {
        val ink = Color.rgb(49, 94, 80)
        fun layout(text: String, size: Float, color: Int = ink): StaticLayout {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = size }
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, 680)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).build()
        }

        val title = layout("入景", 68f)
        val theme = layout("西湖 · ${content.theme}", 42f)
        val route = layout(content.places, 30f, Color.DKGRAY)
        val scenery = layout(content.scenery, 80f)
        val phrase = layout("清河坊 · ${content.phrase}", 30f)
        val photoTop = 570
        val phraseTop = if (photo == null) 585 else 905
        val endingTop = phraseTop + phrase.height + 38
        val ending = layout(content.ending, 34f, Color.DKGRAY)
        val height = maxOf(1200, endingTop + ending.height + 125)
        val bitmap = Bitmap.createBitmap(900, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(247, 245, 239))
        val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }
        canvas.drawRoundRect(48f, 48f, 852f, (height - 48).toFloat(), 32f, 32f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        fun draw(text: StaticLayout, top: Int) {
            canvas.save()
            canvas.translate(110f, top.toFloat())
            text.draw(canvas)
            canvas.restore()
        }
        draw(title, 115)
        draw(theme, 215)
        draw(route, 285)
        canvas.drawRect(110f, 365f, 790f, 368f, accent)
        draw(layout("这一程，你带去了", 30f, Color.DKGRAY), 405)
        draw(scenery, 445)
        if (photo != null) {
            val left = 110f
            val width = 680f
            val boxHeight = 300f
            val scale = minOf(width / photo.width, boxHeight / photo.height)
            val drawnWidth = photo.width * scale
            val drawnHeight = photo.height * scale
            canvas.drawRect(left, photoTop.toFloat(), left + width, photoTop + boxHeight,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(244, 242, 236) })
            canvas.drawBitmap(photo, null, RectF(
                left + (width - drawnWidth) / 2, photoTop + (boxHeight - drawnHeight) / 2,
                left + (width + drawnWidth) / 2, photoTop + (boxHeight + drawnHeight) / 2), accent)
        }
        draw(phrase, phraseTop)
        draw(ending, endingTop)
        draw(layout("游览故事卡", 24f, Color.GRAY), height - 90)
        return bitmap
    }
}
