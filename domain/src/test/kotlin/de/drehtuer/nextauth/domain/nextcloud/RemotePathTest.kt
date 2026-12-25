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
            "Old.KDBX" to RemotePath(emptyList(), "Old.KDBX"),
            "My files/Schlüssel & Co/a..b.kdbx" to RemotePath(listOf("My files", "Schlüssel & Co"), "a..b.kdbx"),
        )) {
            assertEquals(path, RemotePath.parse(input))
            assertEquals(path, RemotePath.parse(path.toString()))
        }
    }

    @Test
    fun `what names no KeePass file is refused`() {
        for (input in listOf(
            "", " ", "/", "folder/", "a//b.kdbx", "../auth.kdbx", "a/./b.kdbx", "a/..", "a/ /b.kdbx", "folder/file.txt",
        )) {
            assertNull(RemotePath.parse(input), input)
        }
    }
}
