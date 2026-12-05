package su.nnedition.kord.data.model

data class MusicFolder(
    val id: Int,
    val name: String,
    val path: String? = null,
    val trackCount: Int? = null
)
