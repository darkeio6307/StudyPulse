package com.darkeio.studypulse

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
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
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

data class WeatherData(
    val tempC: Int,
    val weatherCode: Int,
    val isDay: Boolean,
    val feelsLikeC: Int = tempC,
    val humidity: Int = 0,
    val windKmh: Int = 0,
    val minTempC: Int = tempC,
    val maxTempC: Int = tempC,
    val rainChance: Int = 0,
    val cityName: String = "Local Weather",
    val updatedAt: Long = System.currentTimeMillis()
)

class WeatherManager(private val context: Context) {

    private val prefs = PrefsManager(context)
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun fetchRealTimeWeather(onResult: (WeatherData?) -> Unit) {
        val manualCity = prefs.manualCity
        if (manualCity.isNotEmpty()) {
            // Layer 3: User's explicit manual city override
            fetchByCityName(manualCity) { data ->
                if (data != null) {
                    deliver(data, onResult)
                } else {
                    fetchViaIpFallback(onResult)
                }
            }
            return
        }

        // Layer 1: Try Device GPS / Network Location
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val bestLast = getBestLastKnownLocation(lm)

            if (bestLast != null) {
                fetchOpenMeteoWithReverseCity(bestLast.latitude, bestLast.longitude, onResult)
                return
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
                        mainHandler.postDelayed({ signal.cancel() }, 6000L)
                        lm.getCurrentLocation(provider, signal, context.mainExecutor) { freshLoc ->
                            if (freshLoc != null) {
                                fetchOpenMeteoWithReverseCity(freshLoc.latitude, freshLoc.longitude, onResult)
                            } else {
                                // Layer 2: Auto IP Fallback if GPS returned null
                                fetchViaIpFallback(onResult)
                            }
                        }
                        return
                    } catch (_: Exception) {
                    }
                }
            }
        }

        // Layer 2: Automatic IP Geolocation (works even when GPS is OFF)
        fetchViaIpFallback(onResult)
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
            } catch (_: Exception) {
            }
        }
        return best
    }

    private fun fetchByCityName(city: String, onDone: (WeatherData?) -> Unit) {
        executor.execute {
            try {
                val encoded = URLEncoder.encode(city, "UTF-8")
                val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
                val body = httpGet(url)
                if (body != null) {
                    val results = JSONObject(body).optJSONArray("results")
                    if (results != null && results.length() > 0) {
                        val first = results.getJSONObject(0)
                        val lat = first.getDouble("latitude")
                        val lon = first.getDouble("longitude")
                        val resolvedName = first.optString("name", city)
                        val data = queryOpenMeteoSync(lat, lon, resolvedName)
                        onDone(data)
                        return@execute
                    }
                }
                onDone(null)
            } catch (_: Exception) {
                onDone(null)
            }
        }
    }

    private fun fetchOpenMeteoWithReverseCity(
        lat: Double,
        lon: Double,
        onResult: (WeatherData?) -> Unit
    ) {
        executor.execute {
            val cityName = resolveCityNameSync(lat, lon) ?: "Your Location"
            val data = queryOpenMeteoSync(lat, lon, cityName)
            deliver(data ?: prefs.getCachedWeather(), onResult)
        }
    }

    private fun fetchViaIpFallback(onResult: (WeatherData?) -> Unit) {
        executor.execute {
            try {
                val body = httpGet("https://get.geojs.io/v1/ip/geo.json")
                if (body != null) {
                    val json = JSONObject(body)
                    val lat = json.optString("latitude").toDoubleOrNull()
                    val lon = json.optString("longitude").toDoubleOrNull()
                    val city = json.optString("city").ifBlank { json.optString("region", "Local Weather") }
                    if (lat != null && lon != null) {
                        val data = queryOpenMeteoSync(lat, lon, city)
                        if (data != null) {
                            deliver(data, onResult)
                            return@execute
                        }
                    }
                }
            } catch (_: Exception) {
            }
            deliver(prefs.getCachedWeather(), onResult)
        }
    }

    private fun resolveCityNameSync(lat: Double, lon: Double): String? {
        return try {
            val geocoder = Geocoder(context, Locale.ENGLISH)
            @Suppress("DEPRECATION")
            val list = geocoder.getFromLocation(lat, lon, 1)
            val addr = list?.firstOrNull()
            addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea
        } catch (_: Exception) {
            null
        }
    }

    private fun queryOpenMeteoSync(lat: Double, lon: Double, cityName: String): WeatherData? {
        return try {
            val endpoint = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                "&timezone=auto&forecast_days=1"

            val body = httpGet(endpoint) ?: return null
            val root = JSONObject(body)
            val current = root.getJSONObject("current")
            val daily = root.optJSONObject("daily")

            val temp = current.getDouble("temperature_2m").roundToInt()
            val feels = current.optDouble("apparent_temperature", temp.toDouble()).roundToInt()
            val humidity = current.optInt("relative_humidity_2m", 0)
            val wind = current.optDouble("wind_speed_10m", 0.0).roundToInt()
            val code = current.optInt("weather_code", 1)
            val isDay = current.optInt("is_day", 1) == 1

            val maxArr = daily?.optJSONArray("temperature_2m_max")
            val minArr = daily?.optJSONArray("temperature_2m_min")
            val rainArr = daily?.optJSONArray("precipitation_probability_max")

            val maxT = if (maxArr != null && maxArr.length() > 0) maxArr.getDouble(0).roundToInt() else temp
            val minT = if (minArr != null && minArr.length() > 0) minArr.getDouble(0).roundToInt() else temp
            val rain = if (rainArr != null && rainArr.length() > 0 && !rainArr.isNull(0)) rainArr.getInt(0) else 0

            WeatherData(
                tempC = temp,
                weatherCode = code,
                isDay = isDay,
                feelsLikeC = feels,
                humidity = humidity,
                windKmh = wind,
                minTempC = minT,
                maxTempC = maxT,
                rainChance = rain,
                cityName = cityName,
                updatedAt = System.currentTimeMillis()
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6500
                readTimeout = 6500
                setRequestProperty("User-Agent", "StudyPulse/3.0")
            }
            if (conn.responseCode == 200) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun deliver(data: WeatherData?, onResult: (WeatherData?) -> Unit) {
        if (data != null) {
            prefs.saveWeather(data)
        }
        mainHandler.post { onResult(data) }
    }

    fun shutdown() {
        executor.shutdownNow()
    }

    companion object {
        fun describeCode(code: Int): String = when (code) {
            0 -> "Clear Sky"
            1, 2 -> "Partly Cloudy"
            3 -> "Overcast"
            45, 48 -> "Fog / Mist"
            in 51..57 -> "Light Drizzle"
            in 61..67 -> "Rain"
            in 71..77 -> "Snow"
            in 80..82 -> "Rain Showers"
            in 95..99 -> "Thunderstorm"
            else -> "Pleasant"
        }
    }
}
