package com.everlogue.app.recap

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

/** Renders only the completed trip snapshot. Synthetic demo photos are never embedded. */
object StoryCardRenderer {
    fun render(content: StoryCardContent): Bitmap {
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
        line("清河坊 · 乡音 ${content.phrase}", 645, 32f)
        line(content.ending, 735, 42f, Color.DKGRAY)
        line("游览故事卡", 1035, 26f, Color.GRAY)
        return bitmap
    }
}
