package com.example.data.repository

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.local.AppDatabase
import com.example.data.local.NotificationEntity
import com.example.data.local.PostEntity
import com.example.data.model.BlogPost
import com.example.data.model.BloggerEntry
import com.example.data.remote.BloggerService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class BlogRepository(
    private val context: Context,
    private val database: AppDatabase,
    private val bloggerService: BloggerService
) {
    private val postDao = database.postDao()

    val allPosts: Flow<List<BlogPost>> = postDao.getAllPosts().map { list ->
        list.map { it.toDomain() }
    }

    val bookmarkedPosts: Flow<List<BlogPost>> = postDao.getBookmarkedPosts().map { list ->
        list.map { it.toDomain() }
    }

    val notifications: Flow<List<NotificationEntity>> = postDao.getAllNotifications()

    suspend fun getPostById(id: String): BlogPost? {
        return postDao.getPostById(id)?.toDomain()
    }

    suspend fun toggleBookmark(id: String, isBookmarked: Boolean) {
        postDao.updateBookmark(id, isBookmarked)
    }

    suspend fun clearCache() {
        postDao.clearCache()
    }

    suspend fun markNotificationAsRead(id: Int) {
        postDao.markAsRead(id)
    }

    suspend fun markAllNotificationsAsRead() {
        postDao.markAllAsRead()
    }

    suspend fun clearNotifications() {
        postDao.clearAllNotifications()
    }

    suspend fun syncLatestPosts(): Result<List<BlogPost>> {
        return try {
            val response = bloggerService.getLatestPosts()
            val entries = response.feed?.entry ?: emptyList()
            
            if (entries.isEmpty()) {
                // If remote database returned empty, we make sure we have at least fallback data
                ensureFallbackData()
                return Result.success(emptyList())
            }

            val fetchedPosts = entries.map { entry -> parseEntry(entry) }
            val existingPosts = mutableMapOf<String, Boolean>()
            
            // Check existing post IDs to find if there are new ones
            val currentEntities = database.postDao().getAllPosts()
            // We need to run inside transaction or just check DB directly
            
            val savedEntities = fetchedPosts.map { post ->
                val existing = postDao.getPostById(post.id)
                if (existing != null) {
                    // Retain bookmark status
                    PostEntity.fromDomain(post.copy(isBookmarked = existing.isBookmarked))
                } else {
                    // This is a NEW post! Let's trigger a notification
                    triggerNewPostNotification(post)
                    PostEntity.fromDomain(post)
                }
            }

            postDao.insertPosts(savedEntities)
            Result.success(fetchedPosts)
        } catch (e: Exception) {
            e.printStackTrace()
            // Graceful fallback: ensure database is populated with offline placeholder data on error
            ensureFallbackData()
            Result.failure(e)
        }
    }

    private fun parseEntry(entry: BloggerEntry): BlogPost {
        val rawId = entry.id?.text ?: ""
        // Extract clean post ID (after 'post-')
        val id = if (rawId.contains("post-")) {
            rawId.substringAfterLast("post-")
        } else {
            rawId.replace(":", "_").replace(",", "_")
        }

        val title = entry.title?.text ?: "Judul Artikel"
        val content = entry.content?.text ?: entry.summary?.text ?: ""
        
        // Find alternate link
        val url = entry.link?.find { it.rel == "alternate" && it.type == "text/html" }?.href
            ?: "https://www.fasen.my.id"

        // Get thumbnail image
        var thumbnail = entry.mediaThumbnail?.url
        if (thumbnail == null) {
            thumbnail = extractFirstImage(content)
        } else {
            // Upgrade blogger thumbnail resolution (s72-c to s640)
            thumbnail = thumbnail.replace("/s72-c/", "/s640/")
        }

        val publishedLong = parsePublishedDate(entry.published?.text)
        val authorName = entry.author?.firstOrNull()?.name?.text ?: "Fasen Admin"
        val authorAvatar = entry.author?.firstOrNull()?.gdImage?.src

        val categories = entry.category?.mapNotNull { it.term } ?: emptyList()

        return BlogPost(
            id = id,
            title = title,
            content = content,
            published = publishedLong,
            url = url,
            thumbnail = thumbnail,
            authorName = authorName,
            authorAvatar = authorAvatar,
            categories = categories
        )
    }

    private fun parsePublishedDate(dateStr: String?): Long {
        if (dateStr.isNullOrEmpty()) return System.currentTimeMillis()
        return try {
            val cleaned = if (dateStr.length > 19) dateStr.substring(0, 19) else dateStr
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
            format.timeZone = TimeZone.getTimeZone("UTC")
            format.parse(cleaned)?.time ?: System.currentTimeMillis()
        } catch (e: Exception) {
            System.currentTimeMillis()
        }
    }

    private fun extractFirstImage(htmlContent: String): String? {
        val regex = "<img[^>]+src\\s*=\\s*['\"]([^'\"]+)['\"]".toRegex()
        val matchResult = regex.find(htmlContent)
        return matchResult?.groups?.get(1)?.value
    }

    suspend fun triggerTestNotification(title: String, body: String, url: String) {
        val testNotification = NotificationEntity(
            title = title,
            message = body,
            postUrl = url,
            timestamp = System.currentTimeMillis()
        )
        postDao.insertNotification(testNotification)
        sendAndroidNotification(title, body, url)
    }

    private suspend fun triggerNewPostNotification(post: BlogPost) {
        val title = "Artikel Baru Terbit!"
        val body = post.title
        val notification = NotificationEntity(
            title = title,
            message = body,
            postUrl = post.url,
            timestamp = System.currentTimeMillis()
        )
        postDao.insertNotification(notification)
        sendAndroidNotification(title, body, post.url)
    }

    private fun sendAndroidNotification(title: String, message: String, postUrl: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "fasen_blog_notifications"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Pembaruan Blog Fasen",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifikasi setiap kali ada postingan blog baru terbit"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("POST_URL", postUrl)
        }
        
        val pendingIntent = PendingIntent.getActivity(
            context,
            System.currentTimeMillis().toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        notificationManager.notify(System.currentTimeMillis().toInt(), builder.build())
    }

    private suspend fun ensureFallbackData() {
        val sampleList = listOf(
            BlogPost(
                id = "sample_1",
                title = "Mengenal Fitur Baru Android 15 & Jetpack Compose Modern",
                content = """
                    <p>Android 15 membawa berbagai peningkatan luar biasa, terutama dalam performa, runtime efficiency, dan integrasi Jetpack Compose. Bagi pengembang native, pembaruan ini sangat penting untuk dipahami agar aplikasi tetap responsif dan hemat baterai.</p>
                    <h3>Apa yang Baru di Compose 2026?</h3>
                    <p>Compose versi terbaru memperkenalkan sistem rendering baru yang secara drastis mengurangi overhead recompositions. Fitur lazy layouts kini memiliki adapter cache otomatis yang membuat scrolling artikel panjang menjadi sehalus sutra.</p>
                    <p>Selain itu, integrasi dynamic colors (Material You) semakin seamless dengan dukungan dynamic contrasts yang menyesuaikan kontras secara otomatis berdasarkan kondisi pencahayaan lingkungan sekitar.</p>
                    <h3>Bagaimana Cara Memulainya?</h3>
                    <p>Anda hanya perlu memperbarui BOM Compose Anda ke versi terbaru. Di Fasen Blog, kami menyarankan Anda untuk terus memperhatikan performa rendering menggunakan Profiler bawaan Android Studio.</p>
                """.trimIndent(),
                published = System.currentTimeMillis() - 3600000 * 2, // 2 hours ago
                url = "https://www.fasen.my.id/2026/06/android-15-jetpack-compose.html",
                thumbnail = "https://picsum.photos/id/1/800/450",
                authorName = "Fazan Zifa",
                authorAvatar = "https://picsum.photos/id/1012/100/100",
                categories = listOf("Technology", "Coding", "Android")
            ),
            BlogPost(
                id = "sample_2",
                title = "Tutorial Firebase Push Notification untuk Pemula",
                content = """
                    <p>Firebase Cloud Messaging (FCM) adalah solusi andalan untuk mengirimkan notifikasi dari server ke perangkat pengguna secara real-time. Artikel ini akan membahas langkah-langkah mudah mengonfigurasinya di Blogger dengan dukungan push notification.</p>
                    <h3>Langkah 1: Setup Konsol Firebase</h3>
                    <p>Pertama, buka Firebase Console, buat proyek baru, lalu tambahkan aplikasi Android Anda dengan mencantumkan Package Name (Application ID) yang sesuai. Jangan lupa untuk mengunduh berkas <code>google-services.json</code> dan menyimpannya di direktori <code>app/</code> aplikasi Anda.</p>
                    <h3>Langkah 2: Menambahkan SDK FCM</h3>
                    <p>Gunakan dependensi Firebase Messaging terbaru di berkas gradle Anda:</p>
                    <pre><code>implementation("com.google.firebase:firebase-messaging-ktx")</code></pre>
                    <p>Buat kelas layanan baru yang mewarisi <code>FirebaseMessagingService</code> untuk menangani pesan masuk (onMessageReceived) baik saat aplikasi aktif maupun di latar belakang.</p>
                """.trimIndent(),
                published = System.currentTimeMillis() - 3600000 * 12, // 12 hours ago
                url = "https://www.fasen.my.id/2026/06/firebase-push-notifications.html",
                thumbnail = "https://picsum.photos/id/2/800/450",
                authorName = "Fasen Admin",
                authorAvatar = null,
                categories = listOf("Tutorial", "Firebase", "Android")
            ),
            BlogPost(
                id = "sample_3",
                title = "10 Optimasi Kecepatan Blog Blogger (Blogspot) 2026",
                content = """
                    <p>Blogger terkenal dengan kestabilan hostingnya yang didukung Google. Namun, tanpa optimasi yang tepat, template Blogger bisa menjadi sangat lambat karena tumpukan skrip JavaScript pihak ketiga atau gambar berukuran raksasa.</p>
                    <h3>Kenapa Kecepatan Blog Sangat Penting?</h3>
                    <p>Algoritma pencarian Google mengutamakan pengalaman pengguna (User Experience), di mana Core Web Vitals (CWV) seperti LCP (Largest Contentful Paint) dan FID (First Input Delay) menjadi metrik utama penentu ranking website Anda.</p>
                    <h3>Langkah Optimasi Utama</h3>
                    <ul>
                        <li>Gunakan format gambar WebP yang jauh lebih ringan dibanding PNG/JPEG.</li>
                        <li>Minify HTML, CSS, dan JavaScript di tab Edit HTML Blogger.</li>
                        <li>Tunda pemuatan script non-kritikal dengan atribut <code>defer</code> atau <code>async</code>.</li>
                        <li>Batasi jumlah artikel di halaman depan (maksimal 5-7 artikel).</li>
                    </ul>
                """.trimIndent(),
                published = System.currentTimeMillis() - 3600000 * 24 * 2, // 2 days ago
                url = "https://www.fasen.my.id/2026/06/optimasi-blogger-speed.html",
                thumbnail = "https://picsum.photos/id/3/800/450",
                authorName = "Fazan Zifa",
                authorAvatar = "https://picsum.photos/id/1012/100/100",
                categories = listOf("Tutorial", "SEO", "Blogger")
            ),
            BlogPost(
                id = "sample_4",
                title = "Tips Desain UI/UX Native yang Menyerupai Website Aslinya",
                content = """
                    <p>Membangun aplikasi native blog bukanlah tentang sekadar menyematkan WebView. Pengunjung blog Anda ingin mendapatkan pengalaman yang terasa familiar tetapi dengan kecepatan responsif khas aplikasi native.</p>
                    <h3>1. Skema Warna dan Tipografi Seragam</h3>
                    <p>Gunakan hex warna primer dan sekunder yang persis sama dengan elemen CSS utama blog Anda. Begitu juga dengan pemilihan jenis font (display headings vs body text).</p>
                    <h3>2. Navigasi yang Alami</h3>
                    <p>Ganti navigasi desktop website dengan pola navigasi native Android modern seperti Bottom Navigation Bar, Floating Action Button untuk bookmark, serta gesture swipe untuk kembali.</p>
                """.trimIndent(),
                published = System.currentTimeMillis() - 3600000 * 24 * 5, // 5 days ago
                url = "https://www.fasen.my.id/2026/06/native-ui-design-tips.html",
                thumbnail = "https://picsum.photos/id/4/800/450",
                authorName = "Design Team",
                authorAvatar = null,
                categories = listOf("Technology", "Design", "UIUX")
            )
        )

        // Convert sample posts to entities
        val entities = sampleList.map { PostEntity.fromDomain(it) }
        postDao.insertPosts(entities)
    }
}
