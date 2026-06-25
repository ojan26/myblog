package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class BloggerFeedResponse(
    @Json(name = "feed") val feed: BloggerFeed?
)

@JsonClass(generateAdapter = true)
data class BloggerFeed(
    @Json(name = "title") val title: TextNode?,
    @Json(name = "entry") val entry: List<BloggerEntry>?
)

@JsonClass(generateAdapter = true)
data class TextNode(
    @Json(name = "\$t") val text: String?
)

@JsonClass(generateAdapter = true)
data class BloggerEntry(
    @Json(name = "id") val id: TextNode?,
    @Json(name = "published") val published: TextNode?,
    @Json(name = "updated") val updated: TextNode?,
    @Json(name = "title") val title: TextNode?,
    @Json(name = "content") val content: TextNode?,
    @Json(name = "summary") val summary: TextNode?,
    @Json(name = "link") val link: List<LinkNode>?,
    @Json(name = "category") val category: List<CategoryNode>?,
    @Json(name = "author") val author: List<AuthorNode>?,
    @Json(name = "media\$thumbnail") val mediaThumbnail: ThumbnailNode?
)

@JsonClass(generateAdapter = true)
data class LinkNode(
    @Json(name = "rel") val rel: String?,
    @Json(name = "type") val type: String?,
    @Json(name = "href") val href: String?
)

@JsonClass(generateAdapter = true)
data class CategoryNode(
    @Json(name = "term") val term: String?
)

@JsonClass(generateAdapter = true)
data class AuthorNode(
    @Json(name = "name") val name: TextNode?,
    @Json(name = "gd\$image") val gdImage: AuthorImageNode?
)

@JsonClass(generateAdapter = true)
data class AuthorImageNode(
    @Json(name = "src") val src: String?
)

@JsonClass(generateAdapter = true)
data class ThumbnailNode(
    @Json(name = "url") val url: String?
)

data class BlogPost(
    val id: String,
    val title: String,
    val content: String,
    val published: Long,
    val url: String,
    val thumbnail: String?,
    val authorName: String,
    val authorAvatar: String?,
    val categories: List<String>,
    val isBookmarked: Boolean = false
)
