package com.sanobld.laststats.system

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

private const val TIMEOUT_MS = 10_000L

@Composable
actual fun rememberLocationRequest(onAnswer: (LocationAnswer) -> Unit): (() -> Unit)? {
    val context = LocalContext.current
    val answer by rememberUpdatedState(onAnswer)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) locate(context) { answer(it) } else answer(LocationAnswer.Denied)
    }
    return {
        val permission = Manifest.permission.ACCESS_COARSE_LOCATION
        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            locate(context) { answer(it) }
        } else {
            launcher.launch(permission)
        }
    }
}

private fun found(l: Location) = LocationAnswer.Found(l.latitude, l.longitude)

@SuppressLint("MissingPermission")
private fun locate(context: Context, answer: (LocationAnswer) -> Unit) {
    try {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = manager.getProviders(true)
        // A recent known position is enough for concerts around a town
        val last = providers.mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }
        if (last != null) return answer(found(last))
        val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).firstOrNull { it in providers }
            ?: return answer(LocationAnswer.Unavailable)
        val handler = Handler(Looper.getMainLooper())
        var done = false
        fun finish(l: Location?) {
            if (done) return
            done = true
            answer(if (l != null) found(l) else LocationAnswer.Unavailable)
        }
        if (Build.VERSION.SDK_INT >= 30) {
            manager.getCurrentLocation(provider, null, context.mainExecutor) { finish(it) }
        } else {
            val listener = LocationListener { finish(it) }
            @Suppress("DEPRECATION")
            manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
        }
        handler.postDelayed({ finish(null) }, TIMEOUT_MS)
    } catch (_: Exception) {
        answer(LocationAnswer.Unavailable)
    }
}
