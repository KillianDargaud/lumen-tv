package com.lumen.tv.data

data class Account(val server: String, val user: String, val pass: String)

data class Category(val id: String, val name: String)

data class Channel(
    val id: Int,
    val num: Int,
    val name: String,
    val logo: String?,
    val categoryId: String,
    val epgId: String?,
    val archive: Boolean,
)

data class Movie(
    val id: Int,
    val name: String,
    val poster: String?,
    val categoryId: String,
    val rating: String?,
    val added: Long,
    val ext: String,
)

data class Series(
    val id: Int,
    val name: String,
    val cover: String?,
    val categoryId: String,
    val rating: String?,
    val plot: String?,
    val genre: String?,
    val year: String?,
    val lastModified: Long,
)

data class Episode(
    val id: String,
    val season: Int,
    val num: Int,
    val title: String,
    val ext: String,
    val durationSec: Int,
    val image: String?,
    val plot: String?,
)

data class SeriesInfo(
    val plot: String?,
    val backdrop: String?,
    val seasons: Map<Int, List<Episode>>,
)

data class MovieInfo(
    val plot: String?,
    val genre: String?,
    val year: String?,
    val durationSec: Int,
    val backdrop: String?,
    val cast: String?,
)

data class Program(val title: String, val start: Long, val end: Long, val description: String?)

data class Catalog(
    val liveCats: List<Category>,
    val channels: List<Channel>,
    val vodCats: List<Category>,
    val movies: List<Movie>,
    val seriesCats: List<Category>,
    val series: List<Series>,
    val fetchedAt: Long,
)

data class Profile(val id: String, val name: String, val color: Long, val kid: Boolean)

/** Ce qui est en cours de lecture. key = live:ID, movie:ID ou ep:SERIEID:EPID */
data class PlayItem(
    val key: String,
    val url: String,
    val title: String,
    val subtitle: String,
    val image: String?,
    val live: Boolean,
    val channelId: Int = -1,
    val seriesId: Int = -1,
    val episodeId: String? = null,
    val startPosition: Long = 0L,
)

data class Progress(
    val key: String,
    val url: String,
    val title: String,
    val subtitle: String,
    val image: String?,
    val position: Long,
    val duration: Long,
    val updated: Long,
    val seriesId: Int,
    val episodeId: String?,
)

data class HistoryEntry(
    val key: String,
    val url: String,
    val title: String,
    val subtitle: String,
    val image: String?,
    val live: Boolean,
    val time: Long,
    val watchedSec: Long,
    val seriesId: Int,
    val episodeId: String?,
)
