package com.everlogue.app.di

import android.content.Context
import com.everlogue.app.BuildConfig
import com.everlogue.app.demo.DemoTrip

object AppGraph {
    fun demoTrip(context: Context): DemoTrip? {
        if (!BuildConfig.DEBUG) return null
        val scene = context.assets.open("scene.json").bufferedReader().use { it.readText() }
        val script = context.assets.open("old_friend.json").bufferedReader().use { it.readText() }
        return DemoTrip(scene, script)
    }
}
