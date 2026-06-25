package com.example.data.remote

import com.example.data.model.BloggerFeedResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface BloggerService {
    @GET("feeds/posts/default")
    suspend fun getLatestPosts(
        @Query("alt") alt: String = "json",
        @Query("max-results") maxResults: Int = 40
    ): BloggerFeedResponse
}
