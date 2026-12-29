package com.t3entreprises.partner.studio

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class AiProductSuggestion(
    val success: Boolean,
    val name: String = "",
    val brand: String = "",
    val packSize: String = "",
    val category: String = "",
    val description: String = "",
    val errorMessage: String = ""
)

object GeminiProductHelper {
    private const val PREFS_NAME = "t3_partner_ai_prefs"
    private const val KEY_API = "gemini_api_key"

    private val MODEL_CANDIDATES = listOf(
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite",
        "gemini-2.0-flash"
    )

    fun getApiKey(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_API, "").orEmpty().trim()
    }

    fun saveApiKey(context: Context, key: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_API, key.trim()).apply()
    }

    /**
     * Sends the product photo (base64 data URI) to Gemini Vision (free tier)
     * and returns suggested Name, Brand, Pack Size, Category, and clean store Description.
     */
    suspend fun analyzeProductPhoto(
        context: Context,
        photoDataUri: String,
        section: String,
        availableCategories: List<String>
    ): AiProductSuggestion = withContext(Dispatchers.IO) {
        val apiKey = getApiKey(context)
        if (apiKey.isBlank()) {
            return@withContext AiProductSuggestion(
                success = false,
                errorMessage = "Add your free Gemini API key in the Reach/Settings tab first."
            )
        }

        val base64Part = if (photoDataUri.contains("base64,")) {
            photoDataUri.substringAfter("base64,").trim()
        } else {
            photoDataUri.trim()
        }
        if (base64Part.isBlank()) {
            return@withContext AiProductSuggestion(
                success = false,
                errorMessage = "Take or pick a product photo first."
            )
        }

        val mimeType = when {
            photoDataUri.startsWith("data:image/png") -> "image/png"
            photoDataUri.startsWith("data:image/webp") -> "image/webp"
            else -> "image/jpeg"
        }

        val isWholesale = section.equals("WHOLESALE", ignoreCase = true)
        val catList = availableCategories.joinToString(", ")

        val prompt = """
            You are helping a grocery & wholesale store owner list a product from this photo.
            Store mode: ${if (isWholesale) "WHOLESALE (bulk carton / tray / case)" else "REGULAR (retail single pack)"}.
            Available categories: [$catList].

            Reply ONLY with a valid JSON object (no markdown, no code fences) with these exact keys:
            {
              "name": "Short clear product name without brand if brand is separate, or common retail name",
              "brand": "Brand name if visible on pack, else empty string",
              "packSize": "Weight/volume or carton count like 250g, 750ml, 24 x 300ml carton",
              "category": "Best matching category from the available categories list above",
              "description": "1-2 short, clean, helpful sentences describing this product for Indian grocery customers. No prices, no fake discounts."
            }
        """.trimIndent()

        val requestBody = JSONObject().put(
            "contents",
            JSONArray().put(
                JSONObject().put(
                    "parts",
                    JSONArray()
                        .put(JSONObject().put("text", prompt))
                        .put(
                            JSONObject().put(
                                "inline_data",
                                JSONObject()
                                    .put("mime_type", mimeType)
                                    .put("data", base64Part)
                            )
                        )
                )
            )
        ).put(
            "generationConfig",
            JSONObject().put("temperature", 0.2)
        )

        var lastError = "Could not connect to Gemini AI."
        for (model in MODEL_CANDIDATES) {
            try {
                val urlStr =
                    "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 12000
                    readTimeout = 20000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }

                OutputStreamWriter(conn.outputStream).use { it.write(requestBody.toString()) }
                val code = conn.responseCode

                if (code in 200..299) {
                    val raw = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                    conn.disconnect()

                    val parsed = parseResponseJson(raw)
                    if (parsed != null) return@withContext parsed
                    lastError = "AI returned an unreadable format. Try again."
                } else {
                    val errText = try {
                        conn.errorStream?.let { BufferedReader(InputStreamReader(it)).readText() }.orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                    conn.disconnect()
                    if (code == 400 || code == 403) {
                        return@withContext AiProductSuggestion(
                            success = false,
                            errorMessage = "Invalid or restricted Gemini API key (HTTP $code)."
                        )
                    }
                    lastError = "AI busy (HTTP $code).${errText.take(80)}"
                }
            } catch (e: Exception) {
                lastError = "Network error: ${e.message ?: "check internet"}"
            }
        }

        AiProductSuggestion(success = false, errorMessage = lastError)
    }

    private fun parseResponseJson(raw: String): AiProductSuggestion? {
        return try {
            val root = JSONObject(raw)
            val text = root.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text", "")
                .orEmpty()
                .trim()

            if (text.isBlank()) return null

            val cleanJson = text
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val start = cleanJson.indexOf('{')
            val end = cleanJson.lastIndexOf('}')
            if (start < 0 || end <= start) return null

            val obj = JSONObject(cleanJson.substring(start, end + 1))
            AiProductSuggestion(
                success = true,
                name = obj.optString("name", "").trim(),
                brand = obj.optString("brand", "").trim(),
                packSize = obj.optString("packSize", "").trim(),
                category = obj.optString("category", "").trim(),
                description = obj.optString("description", "").trim()
            )
        } catch (_: Exception) {
            null
        }
    }
}
