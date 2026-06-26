package com.dailydigest.edge.sources

/** A normalised item from any source — mirrors the server connectors' dict shape. */
data class FeedItem(
    val title: String,
    val summary: String,
    val link: String,
    val source: String,
    val category: String,
    val publishedMillis: Long?,
)
