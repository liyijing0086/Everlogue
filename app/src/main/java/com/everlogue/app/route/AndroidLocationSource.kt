package com.everlogue.app.route

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.*

class AndroidLocationSource(context: Context) {
    private val app=context.applicationContext
    private val manager=app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val scope=kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob()+kotlinx.coroutines.Dispatchers.Main.immediate)
    private val shared=raw().map { Result.success(it) }.catch { emit(Result.failure(it)) }
        .shareIn(scope, SharingStarted.WhileSubscribed(stopTimeoutMillis=0, replayExpirationMillis=0), replay=0)
    fun observe(): Flow<LocationFix> = shared.map { it.getOrThrow() }
    @SuppressLint("MissingPermission")
    private fun raw(): Flow<LocationFix> = callbackFlow {
        val fine=app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        val coarse=app.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) throw SecurityException("Location permission denied")
        val providers=(if(fine) listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER)
            else listOf(LocationManager.NETWORK_PROVIDER)).filter { manager.isProviderEnabled(it) }
        check(providers.isNotEmpty()) { "Location service unavailable" }
        val listener=object: LocationListener {
            override fun onLocationChanged(location: Location) {
                trySend(LocationFix(GeoPoint(location.latitude,location.longitude),
                    if(location.hasAccuracy()) location.accuracy.toDouble() else Double.NaN,
                    location.elapsedRealtimeNanos/1_000_000))
            }
            override fun onProviderDisabled(provider: String) { close(IllegalStateException("Location disabled")) }
            override fun onProviderEnabled(provider: String) = Unit
            @Deprecated("Legacy callback")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        try {
            providers.forEach { manager.requestLocationUpdates(it,2_000L,0f,listener,Looper.getMainLooper()) }
            awaitClose { manager.removeUpdates(listener) }
        } finally { manager.removeUpdates(listener) }
    }
}
