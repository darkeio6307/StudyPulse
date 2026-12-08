package com.darkeio.studypulse

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import kotlin.math.roundToInt

data class WeatherData(
    val tempC: Int,
    val weatherCode: Int,
    val isDay: Boolean
)

class WeatherManager(private val context: Context) {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun fetchRealTimeWeather(onResult: (WeatherData?) -> Unit) {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) {
            onResult(null)
            return
        }

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val bestLast = getBestLastKnownLocation(lm)

        if (bestLast != null) {
            queryOpenMeteo(bestLast.latitude, bestLast.longitude, onResult)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val provider = when {
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                else -> null
            }
            if (provider != null) {
                try {
                    val signal = CancellationSignal()
                    mainHandler.postDelayed({ signal.cancel() }, 8000L)
                    lm.getCurrentLocation(provider, signal, context.mainExecutor) { freshLoc ->
                        if (freshLoc != null) {
                            queryOpenMeteo(freshLoc.latitude, freshLoc.longitude, onResult)
                        } else if (bestLast == null) {
                            onResult(null)
                        }
                    }
                } catch (_: SecurityException) {
                    if (bestLast == null) onResult(null)
                } catch (_: Exception) {
                    if (bestLast == null) onResult(null)
                }
            } else if (bestLast == null) {
                onResult(null)
            }
        } else if (bestLast == null) {
            onResult(null)
        }
    }

    private fun getBestLastKnownLocation(lm: LocationManager): Location? {
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (p in providers) {
            try {
                val loc = lm.getLastKnownLocation(p) ?: continue
                if (best == null || loc.time > best.time) {
                    best = loc
                }
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }
        return best
    }

    private fun queryOpenMeteo(lat: Double, lon: Double, onResult: (WeatherData?) -> Unit) {
        executor.execute {
            var conn: HttpURLConnection? = null
            try {
                val endpoint =
                    "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,is_day"
                conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 7000
                    readTimeout = 7000
                }
                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val current = JSONObject(body).getJSONObject("current")
                    val temp = current.getDouble("temperature_2m").roundToInt()
                    val code = current.getInt("weather_code")
                    val isDay = current.optInt("is_day", 1) == 1
                    val data = WeatherData(temp, code, isDay)
                    mainHandler.post { onResult(data) }
                } else {
                    mainHandler.post { onResult(null) }
                }
            } catch (_: Exception) {
                mainHandler.post { onResult(null) }
            } finally {
                conn?.disconnect()
            }
        }
    }

    fun shutdown() {
        executor.shutdownNow()
    }
}
