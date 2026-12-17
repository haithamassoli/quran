package com.haithamassoli.aywabayan.reminders

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.annotation.RequiresPermission
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.haithamassoli.aywabayan.ui.reminders.LocationProblem
import com.haithamassoli.aywabayan.ui.reminders.Reminders

// A fix this recent is as good as a new one for prayer times, and costs no radio time.
private const val RECENT_NANOS = 30L * 60 * 1_000_000_000

/**
 * One coarse fix through the platform's LocationManager, without Google Play services. Every provider that can answer
 * is asked at once and the first fix wins: the fused provider alone may wait for a network position a phone without
 * a SIM or Wi-Fi never gets, while GPS answers outdoors. Coarse access may use GPS from Android 12 on, and the system
 * blurs what it returns; a city-sized answer is all prayer times need. Reports through [Reminders] on the main thread.
 * A [fresh] request, the reader's own tap, skips the cached fix: it may be from before the trip they just made.
 */
internal fun Context.locateIfAllowed(fresh: Boolean = false) {
    val manager = getSystemService(LocationManager::class.java)
    when {
        checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED -> {
            Reminders.location.failed(LocationProblem.DENIED)
        }

        !LocationManagerCompat.isLocationEnabled(manager) -> {
            Reminders.location.failed(LocationProblem.OFF)
        }

        else -> {
            locate(manager, fresh)
        }
    }
}

private fun LocationManager.providers(): List<String> {
    val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val fused = if (modern && hasProvider(LocationManager.FUSED_PROVIDER)) LocationManager.FUSED_PROVIDER else null
    val gps = if (modern && isProviderEnabled(LocationManager.GPS_PROVIDER)) LocationManager.GPS_PROVIDER else null
    val network = LocationManager.NETWORK_PROVIDER.takeIf { isProviderEnabled(it) }
    return listOfNotNull(fused, network, gps)
}

@RequiresPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
private fun Context.locate(
    manager: LocationManager,
    fresh: Boolean,
) {
    val providers = manager.providers()
    val cached = if (fresh) emptyList() else providers + LocationManager.PASSIVE_PROVIDER
    val recent =
        cached
            .mapNotNull { manager.lastFix(it) }
            .filter { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos < RECENT_NANOS }
            .maxByOrNull { it.elapsedRealtimeNanos }
    when {
        recent != null -> report(recent)
        providers.isEmpty() -> Reminders.location.failed(LocationProblem.OFF)
        else -> race(manager, providers)
    }
}

/**
 * A cached fix is a bonus: one provider refusing must not hide the others' answers. Before Android 11 the passive
 * provider needs fine access and throws for coarse; a provider can also vanish when the reader turns location off.
 */
@RequiresPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
private fun LocationManager.lastFix(provider: String): Location? =
    try {
        getLastKnownLocation(provider)
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

/**
 * The first provider to answer reports and cancels the others; only when all come back empty, or none could be
 * asked, does it fail. [done] keeps a late answer from a cancelled request out of the next one.
 */
@RequiresPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
private fun Context.race(
    manager: LocationManager,
    providers: List<String>,
) {
    val signals = providers.map { CancellationSignal() }
    var pending = providers.size
    var done = false
    var refused = false
    val answer = { location: Location? ->
        pending--
        when {
            done -> {
                Unit
            }

            location != null -> {
                done = true
                signals.forEach { it.cancel() }
                report(location)
            }

            pending == 0 -> {
                done = true
                Reminders.location.failed(if (refused) LocationProblem.DENIED else LocationProblem.UNAVAILABLE)
            }
        }
    }
    providers.forEachIndexed { index, provider ->
        try {
            LocationManagerCompat.getCurrentLocation(
                manager,
                provider,
                signals[index],
                ContextCompat.getMainExecutor(this),
            ) { answer(it) }
        } catch (_: SecurityException) {
            // Access withdrawn between the check and the request: this provider counts as one that found nothing.
            refused = true
            answer(null)
        } catch (_: IllegalArgumentException) {
            // A provider listed a moment ago can disappear when the reader turns location off.
            answer(null)
        }
    }
}

private fun report(location: Location) = Reminders.location.located(location.latitude, location.longitude)
