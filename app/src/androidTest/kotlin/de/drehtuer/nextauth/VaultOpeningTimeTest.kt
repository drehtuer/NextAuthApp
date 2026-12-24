package de.drehtuer.nextauth

import android.os.Build
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.keemobile.kotpass.cryptography.EncryptedValue
import app.keemobile.kotpass.database.Credentials
import app.keemobile.kotpass.database.KeePassDatabase
import app.keemobile.kotpass.database.decode
import app.keemobile.kotpass.database.encode
import app.keemobile.kotpass.database.header.KdfParameters
import app.keemobile.kotpass.models.Meta
import java.io.ByteArrayOutputStream
import kotlin.system.measureTimeMillis
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Measures how long kotpass needs to open a vault with different Argon2id parameters (design.md, D3). Only the numbers
 * from the Pixel 10a count. How to run it is described in README.adoc, "Opening time".
 */
@RunWith(AndroidJUnit4::class)
class VaultOpeningTimeTest {
    @Test
    fun measureOpeningTime() {
        report("${Build.MODEL}, heap limit ${Runtime.getRuntime().maxMemory() / MEBIBYTE} MiB")
        open(vault(memory = 64, iterations = 1)) // Not counted: the code is compiled during the first runs.
        for ((memory, iterations) in listOf(64 to 1, 64 to 2, 64 to 4, 128 to 1, 128 to 2)) {
            val vault = vault(memory, iterations)
            val times = List(RUNS) { measureTimeMillis { open(vault) } }.sorted()
            report("$memory MiB, $iterations iterations: median ${times[RUNS / 2]} ms, all $times")
        }
    }

    private fun open(vault: ByteArray) {
        assertEquals("NextAuth", KeePassDatabase.decode(vault.inputStream(), credentials()).content.group.name)
    }

    private fun vault(memory: Int, iterations: Int): ByteArray {
        val created = KeePassDatabase.Ver4x.create("NextAuth", Meta(), credentials())
        val argon2id = (created.header.kdfParameters as KdfParameters.Argon2).copy(
            variant = KdfParameters.Argon2.Variant.Argon2id,
            memory = (memory * MEBIBYTE).toULong(),
            iterations = iterations.toULong(),
        )
        val database = created.copy(header = created.header.copy(kdfParameters = argon2id))
        return ByteArrayOutputStream().also { database.encode(it) }.toByteArray()
    }

    private fun credentials() = Credentials.from(EncryptedValue.fromString("a made-up passphrase"))

    private fun report(text: String) {
        Log.i("OpeningTime", text)
    }

    private companion object {
        const val RUNS = 3
        const val MEBIBYTE = 1024L * 1024L
    }
}
