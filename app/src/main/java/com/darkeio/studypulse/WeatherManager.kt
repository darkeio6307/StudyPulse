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
import org.json.JSONArray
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
            fetchByCityName(manualCity) { data ->
                if (data != null) deliver(data, onResult) else mainHandler.post { onResult(null) }
            }
            return
        }

        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val bestLast = getBestLastKnownLocation(lm)
            val isFresh = bestLast != null && (System.currentTimeMillis() - bestLast.time) < 20 * 60 * 1000L

            if (bestLast != null && isFresh) {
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
                            } else if (bestLast != null) {
                                fetchOpenMeteoWithReverseCity(bestLast.latitude, bestLast.longitude, onResult)
                            } else {
                                fetchViaIpFallback(onResult)
                            }
                        }
                        return
                    } catch (_: Exception) {
                    }
                }
            }

            if (bestLast != null) {
                fetchOpenMeteoWithReverseCity(bestLast.latitude, bestLast.longitude, onResult)
                return
            }
        }

        fetchViaIpFallback(onResult)
    }

    private fun getBestLastKnownLocation(lm: LocationManager): Location? {
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        var best: Location? = null
        for (p in providers) {
            try {
                val loc = lm.getLastKnownLocation(p) ?: continue
                if (best == null || loc.time > best.time) best = loc
            } catch (_: Exception) {
            }
        }
        return best
    }

    private fun fetchByCityName(city: String, onDone: (WeatherData?) -> Unit) {
        executor.execute {
            try {
                val encoded = URLEncoder.encode(city, "UTF-8")
                val omUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=5&language=en&format=json"
                val omBody = httpGet(omUrl)
                if (omBody != null) {
                    val results = JSONObject(omBody).optJSONArray("results")
                    if (results != null && results.length() > 0) {
                        var chosen = results.getJSONObject(0)
                        for (i in 0 until results.length()) {
                            val item = results.getJSONObject(i)
                            if (item.optString("country_code").equals("IN", ignoreCase = true)) {
                                chosen = item
                                break
                            }
                        }
                        val data = queryOpenMeteoSync(
                            chosen.getDouble("latitude"),
                            chosen.getDouble("longitude"),
                            chosen.optString("name", city)
                        )
                        if (data != null) {
                            onDone(data)
                            return@execute
                        }
                    }
                }

                val nomUrl = "https://nominatim.openstreetmap.org/search?q=$encoded&format=json&limit=1"
                val nomBody = httpGet(nomUrl)
                if (nomBody != null) {
                    val arr = JSONArray(nomBody)
                    if (arr.length() > 0) {
                        val first = arr.getJSONObject(0)
                        val lat = first.getString("lat").toDoubleOrNull()
                        val lon = first.getString("lon").toDoubleOrNull()
                        val niceName = city.split(" ")
                            .filter { it.isNotBlank() }
                            .joinToString(" ") { p -> p.replaceFirstChar { it.uppercase(Locale.ENGLISH) } }
                        if (lat != null && lon != null) {
                            val data = queryOpenMeteoSync(lat, lon, niceName.ifBlank { city })
                            if (data != null) {
                                onDone(data)
                                return@execute
                            }
                        }
                    }
                }
                onDone(null)
            } catch (_: Exception) {
                onDone(null)
            }
        }
    }

    private fun fetchOpenMeteoWithReverseCity(lat: Double, lon: Double, onResult: (WeatherData?) -> Unit) {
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
                    val rawCity = json.optString("city").ifBlank { json.optString("region", "Local Weather") }
                    val city = if (isWeirdLandmark(rawCity)) json.optString("region", "Local Weather") else rawCity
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

    private fun isWeirdLandmark(name: String?): Boolean {
        if (name.isNullOrBlank()) return true
        val lower = name.lowercase(Locale.ENGLISH)
        return lower.contains("airport") || lower.contains("airfield") || lower.contains("airstrip") || lower.contains("station")
    }

    private fun resolveCityNameSync(lat: Double, lon: Double): String? {
        try {
            val geocoder = Geocoder(context, Locale.ENGLISH)
            @Suppress("DEPRECATION")
            val list = geocoder.getFromLocation(lat, lon, 1)
            val addr = list?.firstOrNull()
            if (addr != null) {
                val clean = listOf(addr.locality, addr.subAdminArea, addr.adminArea).firstOrNull { !isWeirdLandmark(it) }
                if (!clean.isNullOrBlank()) return clean
            }
        } catch (_: Exception) {
        }

        try {
            val body = httpGet("https://nominatim.openstreetmap.org/reverse?lat=$lat&lon=$lon&format=json")
            if (body != null) {
                val address = JSONObject(body).optJSONObject("address")
                if (address != null) {
                    val clean = listOf(
                        address.optString("city"),
                        address.optString("town"),
                        address.optString("county"),
                        address.optString("state_district"),
                        address.optString("state")
                    ).firstOrNull { !isWeirdLandmark(it) }
                    if (!clean.isNullOrBlank()) return clean
                }
            }
        } catch (_: Exception) {
        }
        return null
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

            WeatherData(temp, code, isDay, feels, humidity, wind, minT, maxT, rain, cityName, System.currentTimeMillis())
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
                setRequestProperty("User-Agent", "NovaPulseApp/4.0 (Android)")
            }
            if (conn.responseCode == 200) conn.inputStream.bufferedReader().use { it.readText() } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun deliver(data: WeatherData?, onResult: (WeatherData?) -> Unit) {
        if (data != null) prefs.saveWeather(data)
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
