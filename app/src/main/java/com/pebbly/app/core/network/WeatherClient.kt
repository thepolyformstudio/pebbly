package com.pebbly.app.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class WeatherSnapshot(
    val weatherCode: Int,
    val temperatureCelsius: Double,
    val isRainy: Boolean
)

data class CityCoordinates(
    val name: String,
    val latitude: Double,
    val longitude: Double
)

@Serializable
private data class OpenMeteoForecastResponse(
    val current: CurrentWeatherDto? = null
)

@Serializable
private data class CurrentWeatherDto(
    @SerialName("temperature_2m") val temperature2m: Double = 21.0,
    @SerialName("weather_code") val weatherCode: Int = 0
)

@Serializable
private data class GeocodingResponse(
    val results: List<GeocodingResultDto> = emptyList()
)

@Serializable
private data class GeocodingResultDto(
    val name: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0
)

class WeatherClient {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchCurrentWeather(lat: Double, lon: Double): Result<WeatherSnapshot> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code"
                val raw = httpGet(url)
                val parsed = json.decodeFromString<OpenMeteoForecastResponse>(raw)
                val current = parsed.current ?: error("Missing current weather block")
                WeatherSnapshot(
                    weatherCode = current.weatherCode,
                    temperatureCelsius = current.temperature2m,
                    isRainy = isRainWeatherCode(current.weatherCode)
                )
            }
        }

    suspend fun geocodeCity(cityQuery: String): Result<CityCoordinates> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encoded = URLEncoder.encode(cityQuery.trim(), "UTF-8")
                val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
                val raw = httpGet(url)
                val parsed = json.decodeFromString<GeocodingResponse>(raw)
                val first = parsed.results.firstOrNull() ?: error("City not found")
                CityCoordinates(
                    name = first.name,
                    latitude = first.latitude,
                    longitude = first.longitude
                )
            }
        }

    companion object {
        fun isRainWeatherCode(code: Int): Boolean {
            return code in setOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99)
        }

        internal fun httpGet(urlString: String): String {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
            }
            return conn.useInputStream()
        }

        private fun HttpURLConnection.useInputStream(): String {
            return try {
                if (responseCode !in 200..299) {
                    error("HTTP $responseCode")
                }
                inputStream.bufferedReader().use { it.readText() }
            } finally {
                disconnect()
            }
        }
    }
}
