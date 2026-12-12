package com.sanobld.laststats.data.local

import kotlin.test.Test
import kotlin.test.assertEquals

class VideoDiskCacheResolveTest {
    private val base = "https://cdn.example.com/a/b/master.m3u8?token=1"

    @Test
    fun absoluteUrlStaysTheSame() {
        assertEquals("https://x.com/v.ts", VideoDiskCache.resolve(base, "https://x.com/v.ts"))
    }

    @Test
    fun relativeNameUsesTheFolderOfTheBase() {
        assertEquals("https://cdn.example.com/a/b/seg1.ts", VideoDiskCache.resolve(base, "seg1.ts"))
    }

    @Test
    fun parentFolderIsResolved() {
        assertEquals("https://cdn.example.com/a/seg.ts?x=2", VideoDiskCache.resolve(base, "../seg.ts?x=2"))
    }

    @Test
    fun rootPathAndSchemeRelative() {
        assertEquals("https://cdn.example.com/v/seg.ts", VideoDiskCache.resolve(base, "/v/seg.ts"))
        assertEquals("https://other.com/seg.ts", VideoDiskCache.resolve(base, "//other.com/seg.ts"))
    }
}
