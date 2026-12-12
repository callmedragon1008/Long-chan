package dev.chantree.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Board(
    val board: String,
    val title: String,
    @SerialName("ws_board") val worksafe: Int = 1,
)

@Serializable
data class Post(
    val no: Long,
    val resto: Long = 0,
    val time: Long,
    val name: String? = null,
    val sub: String? = null,
    val com: String? = null,
    val tim: Long? = null,
    val ext: String? = null,
    val filename: String? = null,
    val fsize: Long? = null,
    val w: Int? = null,
    val h: Int? = null,
    @SerialName("tn_w") val tnW: Int? = null,
    @SerialName("tn_h") val tnH: Int? = null,
    val spoiler: Int? = null,
    val id: String? = null,
    @SerialName("country_name") val countryName: String? = null,
    val replies: Int? = null,
    val images: Int? = null,
    @SerialName("last_modified") val lastModified: Long? = null,
) {
    val hasMedia: Boolean get() = tim != null && ext != null
    val isVideo: Boolean get() = ext == ".webm" || ext == ".mp4"
}

@Serializable
data class ThreadResponse(val posts: List<Post>)

@Serializable
data class CatalogPage(val page: Int, val threads: List<Post>)

@Serializable
data class BoardsResponse(val boards: List<Board>)
