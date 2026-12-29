package com.smartcard.ai.ui.screens.scan

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.exifinterface.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import android.os.CancellationSignal
import com.smartcard.ai.data.model.CapturePlace
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

internal object CaptureLocation {
    private fun preferences(context: Context) = context.getSharedPreferences("capture", Context.MODE_PRIVATE)
    fun enabled(context: Context) = preferences(context).getBoolean("tag", true)
    fun asked(context: Context) = preferences(context).contains("tag")
    fun setEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean("tag", enabled).apply()
    }
    fun permitted(context: Context) = ContextCompat.checkSelfPermission(context,
        Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    // Read once per front photo. Never assign today's position to an older gallery photo.
    suspend fun lookup(context: Context, gallery: Uri?): String = withContext(Dispatchers.IO) {
        try {
            if (!enabled(context) || !permitted(context) || !Geocoder.isPresent()) return@withContext ""
            val point = if (gallery == null) current(context) else embedded(context, gallery)
            if (point == null) return@withContext ""
            repeat(2) { attempt ->
                val label = try {
                    resolve(context, point)
                } catch (_: java.io.IOException) { "" }
                if (label.isNotBlank()) return@withContext label
                if (attempt == 0) delay(350)
            }
            ""
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            ""
        }
    }

    private suspend fun resolve(context: Context, point: Pair<Double, Double>): String {
        val coder = Geocoder(context, Locale.getDefault())
        val address = if (Build.VERSION.SDK_INT >= 33) {
            withTimeoutOrNull(3500) {
                suspendCancellableCoroutine<android.location.Address?> { continuation ->
                    coder.getFromLocation(point.first, point.second, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<android.location.Address>) {
                            if (continuation.isActive) continuation.resume(addresses.firstOrNull())
                        }
                        override fun onError(errorMessage: String?) {
                            if (continuation.isActive) continuation.resume(null)
                        }
                    })
                }
            }
        } else {
            @Suppress("DEPRECATION")
            coder.getFromLocation(point.first, point.second, 1)?.firstOrNull()
        }
        return if (address == null) "" else CapturePlace(
            address.countryName ?: address.countryCode.orEmpty(),
            address.adminArea.orEmpty(), address.subAdminArea.orEmpty(),
            address.locality ?: address.subLocality.orEmpty()
        ).encode()
    }

    private fun embedded(context: Context, uri: Uri): Pair<Double, Double>? {
        val coordinates = FloatArray(2)
        val available = context.contentResolver.openInputStream(uri)?.use {
            ExifInterface(it).getLatLong(coordinates)
        }
        return if (available == true) coordinates[0].toDouble() to coordinates[1].toDouble() else null
    }

    @Suppress("DEPRECATION")
    private suspend fun current(context: Context): Pair<Double, Double>? {
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        if (!LocationManagerCompat.isLocationEnabled(manager)) return null
        val available = manager.allProviders
        val providers = listOf("fused", LocationManager.NETWORK_PROVIDER)
            .filter { it in available && runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }

        fun Location.recent(seconds: Long) = SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos in
            0..TimeUnit.SECONDS.toNanos(seconds)
        fun Location.point() = latitude to longitude
        val cached = (providers + LocationManager.PASSIVE_PROVIDER).mapNotNull {
            try {
                manager.getLastKnownLocation(it)
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }.maxByOrNull { it.elapsedRealtimeNanos }
        if (cached != null && cached.recent(30)) return cached.point()

        // Let the first usable fix win. A disabled or silent provider cannot block the other.
        val fresh = withTimeoutOrNull(4700) {
            val replies = Channel<Location?>(providers.size)
            val requests = providers.map { provider ->
                launch {
                    val fix = suspendCancellableCoroutine<Location?> { continuation ->
                        val signal = CancellationSignal()
                        continuation.invokeOnCancellation { signal.cancel() }
                        try {
                            LocationManagerCompat.getCurrentLocation(manager, provider, signal,
                                ContextCompat.getMainExecutor(context)) {
                                if (continuation.isActive) continuation.resume(it)
                            }
                        } catch (_: IllegalArgumentException) {
                            continuation.resume(null)
                        } catch (_: SecurityException) {
                            continuation.resume(null)
                        }
                    }
                    replies.send(fix)
                }
            }
            try {
                repeat(providers.size) {
                    val fix = replies.receive()
                    if (fix != null && fix.recent(120)) return@withTimeoutOrNull fix
                }
                null
            } finally {
                requests.forEach { it.cancel() }
            }
        }
        return (fresh ?: cached?.takeIf { it.recent(120) })?.point()
    }
}
