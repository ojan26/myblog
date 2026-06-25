package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.BlogPost

@Entity(tableName = "posts")
data class PostEntity(
    @PrimaryKey val id: String,
    val title: String,
    val content: String,
    val published: Long,
    val url: String,
    val thumbnail: String?,
    val authorName: String,
    val authorAvatar: String?,
    val categories: String, // Comma separated list of labels
    val isBookmarked: Boolean = false
) {
    fun toDomain(): BlogPost {
        return BlogPost(
            id = id,
            title = title,
            content = content,
            published = published,
            url = url,
            thumbnail = thumbnail,
            authorName = authorName,
            authorAvatar = authorAvatar,
            categories = if (categories.isEmpty()) emptyList() else categories.split(","),
            isBookmarked = isBookmarked
        )
    }

    companion object {
        fun fromDomain(post: BlogPost): PostEntity {
            return PostEntity(
                id = post.id,
                title = post.title,
                content = post.content,
                published = post.published,
                url = post.url,
                thumbnail = post.thumbnail,
                authorName = post.authorName,
                authorAvatar = post.authorAvatar,
                categories = post.categories.joinToString(","),
                isBookmarked = post.isBookmarked
            )
        }
    }
}
