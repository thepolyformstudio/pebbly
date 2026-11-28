package com.pebbly.app.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

@Serializable
private data class ZenQuoteDto(
    val q: String = "",
    val a: String = ""
)

@Serializable
private data class AdviceSlipEnvelope(
    val slip: AdviceSlipDto? = null
)

@Serializable
private data class AdviceSlipDto(
    val advice: String = ""
)

class DailyPromptClient {
    private val json = Json { ignoreUnknownKeys = true }

    private val curatedFallbackPrompts = listOf(
        "One tiny win is enough to start today's tide.",
        "Progress pauses peacefully whenever you need rest.",
        "Pick one gentle step that fits the energy you have right now.",
        "Even a two-minute reset feeds your momentum.",
        "No streaks to protect—just a warm companion cheering you on."
    )

    suspend fun fetchDailyPrompt(): String = withContext(Dispatchers.IO) {
        fetchZenQuote().getOrNull()
            ?: fetchAdviceSlip().getOrNull()
            ?: curatedFallbackPrompts[Random.nextInt(curatedFallbackPrompts.size)]
    }

    private fun fetchZenQuote(): Result<String> = runCatching {
        val raw = WeatherClient.httpGet("https://zenquotes.io/api/today")
        val list = json.decodeFromString<List<ZenQuoteDto>>(raw)
        val first = list.firstOrNull() ?: error("Empty quote list")
        require(first.q.isNotBlank())
        "\"${first.q.trim()}\" — ${first.a.trim()}"
    }

    private fun fetchAdviceSlip(): Result<String> = runCatching {
        val raw = WeatherClient.httpGet("https://api.adviceslip.com/advice")
        val envelope = json.decodeFromString<AdviceSlipEnvelope>(raw)
        val advice = envelope.slip?.advice?.trim().orEmpty()
        require(advice.isNotBlank())
        advice
    }
}
