package su.nnedition.kord.data.repository

internal actual fun createDefaultAuthRepository(): AuthRepository = MemoryAuthRepository()
