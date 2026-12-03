package su.nnedition.kord.data.remote

class ListeningApiException(
    val statusCode: Int,
    message: String,
) : IllegalStateException(message)
