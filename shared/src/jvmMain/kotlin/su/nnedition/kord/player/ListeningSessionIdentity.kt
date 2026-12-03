package su.nnedition.kord.player

data class ListeningSessionIdentity(
    val baseUrl: String,
    val username: String,
) {
    fun matches(baseUrl: String, username: String): Boolean =
        this.baseUrl == baseUrl.trimEnd('/') && this.username == username
}
