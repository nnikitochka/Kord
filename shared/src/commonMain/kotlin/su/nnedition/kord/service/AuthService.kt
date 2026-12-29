package su.nnedition.kord.service

import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import su.nnedition.kord.data.model.UserSession
import su.nnedition.kord.data.remote.AuthenticationException
import su.nnedition.kord.data.remote.KordClient
import su.nnedition.kord.data.repository.AuthRepository

class AuthService(
    private val remoteClient: KordClient = KordClient.default,
    private val authRepository: AuthRepository = AuthRepository.default,
) {
    private val logger = Logger.withTag("AuthService")
    private val _currentSession = MutableStateFlow<UserSession?>(null)
    val currentSession: StateFlow<UserSession?> = _currentSession.asStateFlow()
    private val invalidatedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val invalidatedSessions = invalidatedEvents.asSharedFlow()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            remoteClient.expiredSessions.collect { token ->
                if (_currentSession.value?.token == token) {
                    remoteClient.clearSession()
                    _currentSession.value = null
                    withContext(Dispatchers.Default) { authRepository.clear() }
                    invalidatedEvents.tryEmit(Unit)
                }
            }
        }
    }

    suspend fun ping(baseUrl: String): Boolean = remoteClient.ping(baseUrl)

    suspend fun requiresInitialAdmin(baseUrl: String): Result<Boolean> =
        remoteClient.requiresInitialAdmin(baseUrl)

    suspend fun createInitialAdmin(
        baseUrl: String,
        username: String,
        password: String,
    ): Result<UserSession> {
        val setup = remoteClient.createInitialAdmin(baseUrl, username, password)
        val failure = setup.exceptionOrNull()
        if (failure is CancellationException) throw failure
        if (failure != null) return Result.failure(failure)
        return login(baseUrl, username, password)
    }

    suspend fun login(
        baseUrl: String,
        username: String,
        password: String,
    ): Result<UserSession> {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        return try {
            val token = remoteClient.login(cleanUrl, username, password).getOrThrow()
            remoteClient.setSession(cleanUrl, username, token)
            val user = remoteClient.getUser(username).getOrThrow()
            val session = UserSession(
                serverUrl = cleanUrl,
                username = user.username,
                token = token,
                isAdmin = user.isAdmin,
            )
            withContext(Dispatchers.Default) { authRepository.saveSession(session) }
            remoteClient.players.start()
            _currentSession.value = session
            Result.success(session)
        } catch (error: CancellationException) {
            remoteClient.clearSession()
            throw error
        } catch (error: Exception) {
            remoteClient.clearSession()
            Result.failure(error)
        }
    }

    suspend fun restoreSession(): UserSession? {
        val session = withContext(Dispatchers.Default) { authRepository.getSession() } ?: return null
        remoteClient.setSession(session.serverUrl, session.username, session.token)
        val result = remoteClient.getUser(session.username)
        val error = result.exceptionOrNull()
        if (error is CancellationException) throw error
        if (error != null) {
            if (error is AuthenticationException) withContext(Dispatchers.Default) { authRepository.clear() }
            remoteClient.clearSession()
            logger.w { "Не удалось восстановить сессию: ${error.message}" }
            return null
        }
        val updated = session.copy(isAdmin = result.getOrThrow().isAdmin)
        remoteClient.players.start()
        _currentSession.value = updated
        return updated
    }

    suspend fun refreshUserRole() {
        val session = _currentSession.value ?: return
        val result = remoteClient.getUser(session.username)
        val error = result.exceptionOrNull()
        if (error is CancellationException) throw error
        if (error is AuthenticationException) {
            withContext(Dispatchers.Default) { authRepository.clear() }
            remoteClient.clearSession()
            _currentSession.value = null
            invalidatedEvents.tryEmit(Unit)
        } else {
            result.getOrNull()?.let { user -> _currentSession.value = session.copy(isAdmin = user.isAdmin) }
        }
    }

    suspend fun logout() {
        try {
            remoteClient.logout().getOrThrow()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            logger.w { "Не удалось отозвать сессию на сервере: ${error.message}" }
        } finally {
            withContext(NonCancellable + Dispatchers.Default) { authRepository.clear() }
            remoteClient.clearSession()
            _currentSession.value = null
        }
    }

    companion object {
        val default: AuthService by lazy { AuthService() }
    }
}
