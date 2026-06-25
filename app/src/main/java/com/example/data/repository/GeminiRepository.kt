package com.example.data.repository

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.data.remote.Content
import com.example.data.remote.GeminiRequest
import com.example.data.remote.GeminiService
import com.example.data.remote.GenerationConfig
import com.example.data.remote.Part
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class GeminiRepository(private val context: Context) {
    private val geminiService: GeminiService

    init {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        // Configure 60-second timeouts for Gemini API
        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl("https://generativelanguage.googleapis.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()

        geminiService = retrofit.create(GeminiService::class.java)
    }

    private fun stripHtml(html: String): String {
        // Strip out style and script content first
        val cleanHtml = html.replace(Regex("(?i)<style[^>]*>.*?</style>", RegexOption.DOT_MATCHES_ALL), "")
            .replace(Regex("(?i)<script[^>]*>.*?</script>", RegexOption.DOT_MATCHES_ALL), "")
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                android.text.Html.fromHtml(cleanHtml, android.text.Html.FROM_HTML_MODE_LEGACY).toString()
            } else {
                @Suppress("DEPRECATION")
                android.text.Html.fromHtml(cleanHtml).toString()
            }
        } catch (e: Exception) {
            cleanHtml.replace(Regex("<[^>]*>"), "")
        }
    }

    suspend fun generateSummary(title: String, rawContent: String): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return "Error: Kunci API Gemini belum dikonfigurasi. Silakan tambahkan kunci API Gemini Anda di panel Secrets AI Studio."
        }

        val cleanContent = stripHtml(rawContent).take(6000) // limit length to keep it responsive and safe
        val systemMessage = Content(
            parts = listOf(Part(text = "Anda adalah asisten AI yang cerdas untuk blog fasen.my.id (milik Mas Fawzan). Tugas Anda adalah membaca artikel yang diberikan dan memberikan ringkasan yang ringkas, terstruktur (gunakan emoji yang relevan), dan informatif dalam bahasa Indonesia."))
        )
        val request = GeminiRequest(
            contents = listOf(
                Content(
                    parts = listOf(Part(text = "Tolong buat ringkasan yang menarik dan terstruktur untuk artikel berikut:\n\nJudul: $title\n\nKonten:\n$cleanContent"))
                )
            ),
            generationConfig = GenerationConfig(temperature = 0.5f),
            systemInstruction = systemMessage
        )

        return try {
            val response = geminiService.generateContent(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text 
                ?: "Gagal membuat ringkasan. Silakan coba lagi."
        } catch (e: Exception) {
            Log.e("GeminiRepository", "Error generating summary", e)
            "Koneksi gagal atau Kunci API tidak valid. Detail: ${e.localizedMessage}"
        }
    }

    suspend fun askQuestion(title: String, rawContent: String, question: String): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return "Error: Kunci API Gemini belum dikonfigurasi. Silakan tambahkan kunci API Gemini Anda di panel Secrets AI Studio."
        }

        val cleanContent = stripHtml(rawContent).take(6000)
        val systemMessage = Content(
            parts = listOf(Part(text = "Anda adalah asisten AI yang cerdas untuk blog fasen.my.id (milik Mas Fawzan). Tugas Anda adalah menjawab pertanyaan pembaca tentang artikel dengan ramah, akurat, dan informatif dalam bahasa Indonesia."))
        )
        val request = GeminiRequest(
            contents = listOf(
                Content(
                    parts = listOf(
                        Part(
                            text = "Artikel Referensi:\nJudul: $title\n\nKonten:\n$cleanContent\n\nPertanyaan Pembaca: $question"
                        )
                    )
                )
            ),
            generationConfig = GenerationConfig(temperature = 0.7f),
            systemInstruction = systemMessage
        )

        return try {
            val response = geminiService.generateContent(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text 
                ?: "Asisten AI tidak memberikan jawaban. Silakan coba lagi."
        } catch (e: Exception) {
            Log.e("GeminiRepository", "Error asking question", e)
            "Koneksi gagal atau Kunci API tidak valid. Detail: ${e.localizedMessage}"
        }
    }
}
