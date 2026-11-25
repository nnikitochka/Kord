package su.nnedition.kord.data.repository

import kotlinx.coroutines.flow.MutableStateFlow
import su.nnedition.kord.data.model.UserSession

internal class MemoryAuthRepository : AuthRepository {
    private val session = MutableStateFlow<UserSession?>(null)

    override fun saveSession(session: UserSession) {
        this.session.value = session
    }

    override fun getSession(): UserSession? = session.value

    override fun clear() {
        session.value = null
    }
}
