package com.example.kiosksmc.core.session

interface SessionStorage {
    fun read(): AuthSession?

    fun write(session: AuthSession)

    fun clear()

    fun readServer(): String?

    fun writeServer(server: String)
}
