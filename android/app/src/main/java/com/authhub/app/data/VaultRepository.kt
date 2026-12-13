package com.authhub.app.data

import com.authhub.app.core.OtpAccount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import com.authhub.app.security.PasswordCrypto

class VaultRepository(private val store: SecureFileStore) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _accounts = MutableStateFlow<List<OtpAccount>>(emptyList())
    val accounts: StateFlow<List<OtpAccount>> = _accounts.asStateFlow()
    @Volatile private var loaded = false

    @Synchronized
    fun load() {
        if (loaded) return
        val bytes = store.read(FILE)
        _accounts.value = bytes?.let { json.decodeFromString(ListSerializer(OtpAccount.serializer()), it.decodeToString()) } ?: emptyList()
        loaded = true
    }

    @Synchronized
    private fun save(list: List<OtpAccount>) {
        val sorted = list.mapIndexed { i, a -> a.copy(sortOrder = i) }
        store.write(FILE, json.encodeToString(ListSerializer(OtpAccount.serializer()), sorted).encodeToByteArray())
        _accounts.value = sorted
    }

    /** Returns false when an account with the same secret, issuer and label already exists. */
    @Synchronized
    fun add(account: OtpAccount): Boolean {
        load()
        if (_accounts.value.any { it.secret == account.secret && it.issuer == account.issuer && it.label == account.label }) return false
        save(_accounts.value + account)
        return true
    }

    @Synchronized
    fun update(account: OtpAccount) { load(); save(_accounts.value.map { if (it.id == account.id) account else it }) }

    @Synchronized
    fun delete(id: String) { load(); save(_accounts.value.filterNot { it.id == id }) }

    @Synchronized
    fun move(id: String, delta: Int) {
        load()
        val l = _accounts.value.toMutableList()
        val i = l.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j !in l.indices) return
        l.add(j, l.removeAt(i))
        save(l)
    }

    fun get(id: String): OtpAccount? = _accounts.value.firstOrNull { it.id == id }

    // ---- Encrypted backup ----
    @Serializable
    data class BackupPayload(val app: String = "AUTH HUB", val exportedAt: Long, val accounts: List<OtpAccount>)

    fun exportBackup(password: CharArray): String {
        load()
        val payload = json.encodeToString(BackupPayload.serializer(), BackupPayload(exportedAt = System.currentTimeMillis(), accounts = _accounts.value))
        return PasswordCrypto.encryptBackup(payload.encodeToByteArray(), password)
    }

    /** Merges accounts from a backup; every entry is re-validated. Returns (added, skipped). */
    @Synchronized
    fun importBackup(text: String, password: CharArray): Pair<Int, Int> {
        load()
        val payload = json.decodeFromString(BackupPayload.serializer(), PasswordCrypto.decryptBackup(text, password).decodeToString())
        var added = 0
        var skipped = 0
        val current = _accounts.value.toMutableList()
        for (a in payload.accounts) {
            val valid = runCatching { OtpAccount.create(a.issuer, a.label, a.secret, a.algorithm, a.digits, a.period, a.id) }.getOrNull()
            if (valid == null || current.any { it.secret == valid.secret && it.issuer == valid.issuer && it.label == valid.label }) { skipped++; continue }
            current += if (current.any { it.id == valid.id }) valid.copy(id = java.util.UUID.randomUUID().toString()) else valid
            added++
        }
        save(current)
        return added to skipped
    }

    private companion object { const val FILE = "vault" }
}
