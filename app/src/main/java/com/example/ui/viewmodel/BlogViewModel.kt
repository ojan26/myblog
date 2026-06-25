package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.NotificationEntity
import com.example.data.model.BlogPost
import com.example.data.remote.BloggerService
import com.example.data.repository.BlogRepository
import com.example.data.repository.GeminiRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

sealed interface AiSummaryUiState {
    object Idle : AiSummaryUiState
    object Loading : AiSummaryUiState
    data class Success(val summary: String) : AiSummaryUiState
    data class Error(val message: String) : AiSummaryUiState
}

sealed interface AiChatUiState {
    object Idle : AiChatUiState
    object Loading : AiChatUiState
    data class Success(val answer: String) : AiChatUiState
    data class Error(val message: String) : AiChatUiState
}

class BlogViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: BlogRepository
    private val geminiRepository: GeminiRepository = GeminiRepository(application)

    // Gemini API states
    private val _aiSummary = MutableStateFlow<AiSummaryUiState>(AiSummaryUiState.Idle)
    val aiSummary = _aiSummary.asStateFlow()

    private val _aiChat = MutableStateFlow<AiChatUiState>(AiChatUiState.Idle)
    val aiChat = _aiChat.asStateFlow()

    // Search and filters
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory = _selectedCategory.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing = _isSyncing.asStateFlow()

    private val _isOnline = MutableStateFlow(true)
    val isOnline = _isOnline.asStateFlow()

    private val _fontSizeMultiplier = MutableStateFlow(1.0f) // 1.0f = normal, 1.2f = large, 1.4f = extra large
    val fontSizeMultiplier = _fontSizeMultiplier.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(true)
    val notificationsEnabled = _notificationsEnabled.asStateFlow()

    init {
        // Build OkHttpClient with Offline Cache Support
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
        
        val cacheSize = (10 * 1024 * 1024).toLong() // 10 MB Cache
        val okHttpCache = Cache(application.cacheDir, cacheSize)

        val okHttpClient = OkHttpClient.Builder()
            .cache(okHttpCache)
            .addInterceptor(logging)
            .addInterceptor { chain ->
                var request = chain.request()
                // If offline, force cached responses
                if (!isNetworkAvailable(application)) {
                    request = request.newBuilder()
                        .header("Cache-Control", "public, only-if-cached, max-stale=" + 60 * 60 * 24 * 7) // 1 week stale
                        .build()
                }
                chain.proceed(request)
            }
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

        // Build Retrofit
        val retrofit = Retrofit.Builder()
            .baseUrl("https://www.fasen.my.id/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()

        val bloggerService = retrofit.create(BloggerService::class.java)

        val database = AppDatabase.getDatabase(application)
        repository = BlogRepository(application, database, bloggerService)

        // Monitor initial network state
        _isOnline.value = isNetworkAvailable(application)

        // Sync initially
        syncPosts()
    }

    // Expose raw posts
    val rawPosts: StateFlow<List<BlogPost>> = repository.allPosts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Filtered posts based on search query and category
    val postsState: StateFlow<List<BlogPost>> = combine(
        rawPosts,
        _searchQuery,
        _selectedCategory
    ) { posts, query, category ->
        posts.filter { post ->
            val matchesSearch = post.title.contains(query, ignoreCase = true) ||
                    post.content.contains(query, ignoreCase = true)
            val matchesCategory = category == "All" || post.categories.contains(category)
            matchesSearch && matchesCategory
        }
    }
    .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Dynamically extracted categories
    val categories: StateFlow<List<String>> = rawPosts.map { posts ->
        val cats = posts.flatMap { it.categories }.distinct().sorted()
        listOf("All") + cats
    }
    .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = listOf("All")
    )

    // Bookmarked posts list
    val bookmarkedPostsState: StateFlow<List<BlogPost>> = repository.bookmarkedPosts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Notifications list
    val notificationsState: StateFlow<List<NotificationEntity>> = repository.notifications
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategory(category: String) {
        _selectedCategory.value = category
    }

    fun setFontSizeMultiplier(multiplier: Float) {
        _fontSizeMultiplier.value = multiplier
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        _notificationsEnabled.value = enabled
    }

    fun syncPosts() {
        viewModelScope.launch {
            _isOnline.value = isNetworkAvailable(getApplication())
            _isSyncing.value = true
            repository.syncLatestPosts()
            _isSyncing.value = false
        }
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val nw = connectivityManager.activeNetwork ?: return false
            val actNw = connectivityManager.getNetworkCapabilities(nw) ?: return false
            return when {
                actNw.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true
                actNw.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true
                actNw.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true
                else -> false
            }
        } else {
            @Suppress("DEPRECATION")
            val nwInfo = connectivityManager.activeNetworkInfo ?: return false
            @Suppress("DEPRECATION")
            return nwInfo.isConnected
        }
    }

    fun toggleBookmark(id: String, isBookmarked: Boolean) {
        viewModelScope.launch {
            repository.toggleBookmark(id, isBookmarked)
        }
    }

    fun markNotificationAsRead(id: Int) {
        viewModelScope.launch {
            repository.markNotificationAsRead(id)
        }
    }

    fun markAllNotificationsAsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsAsRead()
        }
    }

    fun clearNotifications() {
        viewModelScope.launch {
            repository.clearNotifications()
        }
    }

    fun triggerTestNotification(title: String, message: String, url: String) {
        if (!_notificationsEnabled.value) return
        viewModelScope.launch {
            repository.triggerTestNotification(title, message, url)
        }
    }

    fun fetchAiSummary(title: String, content: String) {
        _aiSummary.value = AiSummaryUiState.Loading
        viewModelScope.launch {
            try {
                val result = geminiRepository.generateSummary(title, content)
                if (result.startsWith("Error")) {
                    _aiSummary.value = AiSummaryUiState.Error(result)
                } else {
                    _aiSummary.value = AiSummaryUiState.Success(result)
                }
            } catch (e: Exception) {
                _aiSummary.value = AiSummaryUiState.Error(e.localizedMessage ?: "Terjadi kesalahan")
            }
        }
    }

    fun askAiQuestion(title: String, content: String, question: String) {
        _aiChat.value = AiChatUiState.Loading
        viewModelScope.launch {
            try {
                val result = geminiRepository.askQuestion(title, content, question)
                if (result.startsWith("Error")) {
                    _aiChat.value = AiChatUiState.Error(result)
                } else {
                    _aiChat.value = AiChatUiState.Success(result)
                }
            } catch (e: Exception) {
                _aiChat.value = AiChatUiState.Error(e.localizedMessage ?: "Terjadi kesalahan")
            }
        }
    }

    fun resetAiStates() {
        _aiSummary.value = AiSummaryUiState.Idle
        _aiChat.value = AiChatUiState.Idle
    }
}
