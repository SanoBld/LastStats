package com.sanobld.laststats.system

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusDenied
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLAuthorizationStatusRestricted
import platform.CoreLocation.kCLLocationAccuracyKilometer
import platform.Foundation.NSError
import platform.darwin.NSObject

private class Locator : NSObject(), CLLocationManagerDelegateProtocol {
    var answer: (LocationAnswer) -> Unit = {}
    private var waiting = false
    private val manager = CLLocationManager().also {
        it.desiredAccuracy = kCLLocationAccuracyKilometer
    }

    fun request() {
        waiting = true
        manager.delegate = this
        handle()
    }

    private fun handle() {
        if (!waiting) return
        when (manager.authorizationStatus) {
            kCLAuthorizationStatusNotDetermined -> manager.requestWhenInUseAuthorization()
            kCLAuthorizationStatusAuthorizedWhenInUse, kCLAuthorizationStatusAuthorizedAlways -> manager.requestLocation()
            kCLAuthorizationStatusDenied, kCLAuthorizationStatusRestricted -> finish(LocationAnswer.Denied)
            else -> finish(LocationAnswer.Unavailable)
        }
    }

    private fun finish(a: LocationAnswer) {
        if (!waiting) return
        waiting = false
        answer(a)
    }

    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) = handle()

    @OptIn(ExperimentalForeignApi::class)
    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        val place = didUpdateLocations.lastOrNull() as? CLLocation ?: return finish(LocationAnswer.Unavailable)
        place.coordinate.useContents { finish(LocationAnswer.Found(latitude, longitude)) }
    }

    override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) = finish(LocationAnswer.Unavailable)
}

@Composable
actual fun rememberLocationRequest(onAnswer: (LocationAnswer) -> Unit): (() -> Unit)? {
    val current by rememberUpdatedState(onAnswer)
    // Remembered: the system keeps only a weak link to the delegate
    val locator = remember { Locator() }
    locator.answer = { current(it) }
    return { locator.request() }
}
