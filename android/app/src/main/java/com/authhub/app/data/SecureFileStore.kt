package com.authhub.app.data

import android.util.AtomicFile
import com.authhub.app.security.Sealer
import java.io.File

/** Stores small blobs encrypted with [Sealer], written atomically. The file name is bound as AAD. */
class SecureFileStore(private val dir: File, private val sealer: Sealer) {
    init { dir.mkdirs() }

    fun read(name: String): ByteArray? {
        val f = File(dir, "$name.bin")
        if (!f.exists()) return null
        return sealer.open(AtomicFile(f).readFully(), aad(name))
    }

    fun write(name: String, data: ByteArray) {
        val af = AtomicFile(File(dir, "$name.bin"))
        val out = af.startWrite()
        try {
            out.write(sealer.seal(data, aad(name)))
            af.finishWrite(out)
        } catch (e: Exception) {
            af.failWrite(out)
            throw e
        }
    }

    fun delete(name: String) { AtomicFile(File(dir, "$name.bin")).delete() }

    private fun aad(name: String) = "authhub:$name".toByteArray()
}
