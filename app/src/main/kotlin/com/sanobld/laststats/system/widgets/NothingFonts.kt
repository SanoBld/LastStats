package com.sanobld.laststats.system.widgets

import android.content.Context
import android.graphics.Typeface
import java.util.concurrent.ConcurrentHashMap

/**
 * The Nothing fonts for the widgets in the Nothing style. They are shipped once, with the app's shared
 * resources (assets/composeResources/<package>/font), and read from there.
 */
internal object NothingFonts {
    private val cache = ConcurrentHashMap<String, Typeface>()

    @Volatile
    private var app: Context? = null

    @Volatile
    private var dir: String? = null

    /** The font [file] (e.g. "ndot55_regular.otf"), or null when it cannot be read. [context] may be null once loaded. */
    fun get(context: Context?, file: String): Typeface? {
        cache[file]?.let { return it }
        val ctx = context?.applicationContext?.also { app = it } ?: app ?: return null
        return try {
            val folder = dir ?: find(ctx)?.also { dir = it } ?: return null
            Typeface.createFromAsset(ctx.assets, "$folder/$file").also { cache[file] = it }
        } catch (_: Throwable) {
            null
        }
    }

    /** True when [face] is the bold Nothing font (big numbers then use the dot font). */
    fun isHeadline(face: Typeface): Boolean = cache["ntype82_headline.otf"] === face

    private fun find(ctx: Context): String? {
        val known = "composeResources/com.sanobld.laststats.resources/font"
        try {
            if (ctx.assets.list(known)?.isNotEmpty() == true) return known
        } catch (_: Throwable) {
        }
        // Other layouts of the packaged resources: look for the folder that holds the font
        return try {
            ctx.assets.list("composeResources")?.map { "composeResources/$it/font" }
                ?.firstOrNull { ctx.assets.list(it)?.contains("ndot55_regular.otf") == true }
        } catch (_: Throwable) {
            null
        }
    }
}
