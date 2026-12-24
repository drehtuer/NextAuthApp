package de.drehtuer.nextauth.domain.nextcloud

import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.jupiter.api.Test

class RemotePathTest {
    @Test
    fun `a path consists of folders and a file`() {
        for ((input, path) in listOf(
            "NextAuth/auth.kdbx" to RemotePath.DEFAULT,
            " /NextAuth/auth.kdbx " to RemotePath.DEFAULT,
            "auth.kdbx" to RemotePath(emptyList(), "auth.kdbx"),
            "My files/Schlüssel & Co/a..b.kdbx" to RemotePath(listOf("My files", "Schlüssel & Co"), "a..b.kdbx"),
        )) {
            assertEquals(path, RemotePath.parse(input))
            assertEquals(path, RemotePath.parse(path.toString()))
        }
    }

    @Test
    fun `what names no file is refused`() {
        for (input in listOf("", " ", "/", "folder/", "a//b", "../auth.kdbx", "a/./b", "a/..", "a/ /b")) {
            assertNull(RemotePath.parse(input), input)
        }
    }
}
