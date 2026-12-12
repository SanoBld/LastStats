package com.sanobld.laststats.core

import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification

/**
 * Tells [AppVisibility] when iOS sends the app to the background or brings it back,
 * so polling, loops and videos pause there like on Android and desktop. No Swift code needed.
 */
object IosAppVisibility {
    private var installed = false

    fun install() {
        if (installed) return
        installed = true
        val center = NSNotificationCenter.defaultCenter
        val main = NSOperationQueue.mainQueue
        center.addObserverForName(UIApplicationDidEnterBackgroundNotification, null, main) { _ -> AppVisibility.set(false) }
        center.addObserverForName(UIApplicationWillEnterForegroundNotification, null, main) { _ -> AppVisibility.set(true) }
        center.addObserverForName(UIApplicationDidBecomeActiveNotification, null, main) { _ -> AppVisibility.set(true) }
    }
}
