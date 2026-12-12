package com.sanobld.laststats

import android.app.Activity
import android.app.Application

/** Gives the shared code the Android application. Set it in Application.onCreate before AppBootstrap.start(). */
object AndroidPlatform {
    lateinit var app: Application

    /** The visible main activity, or null. Set by MainActivity. Used to cap the screen refresh rate. */
    @Volatile
    var activity: Activity? = null
}
