package com.everlogue.app.a3

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 大图按目标像素尺寸选择 2 的幂次采样并缓存。Theme 卷轴、题签等明确只
 * 在进入页面或尺寸变化时解码一次，动画帧只读 ImageBitmap。
 */
internal object EverlogueImages {
    private const val maxBytes = 32 * 1024 * 1024
    private val cache = object : LruCache<String, ImageBitmap>(maxBytes) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    private fun sampleSize(resources: Resources, @DrawableRes id: Int, needW: Int, needH: Int): Int {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(resources, id, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return 1
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= needW && bounds.outHeight / (sample * 2) >= needH) {
            sample *= 2
        }
        return sample
    }

    fun get(resources: Resources, @DrawableRes id: Int, needW: Int, needH: Int): ImageBitmap? {
        val sample = sampleSize(resources, id, needW.coerceAtLeast(1), needH.coerceAtLeast(1))
        val key = "$id/$sample"
        cache.get(key)?.let { return it }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inScaled = false
        }
        val bitmap = BitmapFactory.decodeResource(resources, id, options) ?: return null
        val image = bitmap.asImageBitmap()
        cache.put(key, image)
        return image
    }

    /** 同步读取已缓存结果，返回主题页时不会先画一帧空底。 */
    fun cached(resources: Resources, @DrawableRes id: Int, needW: Int, needH: Int): ImageBitmap? {
        val sample = sampleSize(resources, id, needW.coerceAtLeast(1), needH.coerceAtLeast(1))
        return cache.get("$id/$sample")
    }
}

@Composable
internal fun rememberSampledImage(@DrawableRes id: Int, needW: Int, needH: Int): ImageBitmap? {
    val resources = LocalContext.current.resources
    val initial = remember(id, needW, needH) {
        EverlogueImages.cached(resources, id, needW, needH)
    }
    val state = produceState<ImageBitmap?>(
        initialValue = initial,
        key1 = id,
        key2 = needW,
        key3 = needH
    ) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                EverlogueImages.get(resources, id, needW, needH)
            }
        }
    }
    return state.value
}
