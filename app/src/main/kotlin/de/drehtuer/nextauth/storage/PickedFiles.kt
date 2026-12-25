package de.drehtuer.nextauth.storage

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import de.drehtuer.nextauth.ui.common.PickedFile
import de.drehtuer.nextauth.ui.common.PickedTarget
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The same limit as for a vault on Nextcloud. */
private const val MAX_SIZE = 32 * 1024 * 1024

/** The file that the user has chosen in the system's picker. It can belong to another app and be on a server. */
suspend fun ContentResolver.pickedFile(uri: Uri, dispatcher: CoroutineDispatcher = Dispatchers.IO): PickedFile {
    val name = withContext(dispatcher) { nameOf(uri) }
    return PickedFile(name) { withContext(dispatcher) { read(uri) } }
}

/** The new file that the user has created in the system's picker. */
suspend fun ContentResolver.pickedTarget(uri: Uri, dispatcher: CoroutineDispatcher = Dispatchers.IO): PickedTarget {
    val name = withContext(dispatcher) { nameOf(uri) }
    return PickedTarget(name) { content -> withContext(dispatcher) { write(uri, content) } }
}

/**
 * Some places only report a failure when the file is closed. The file stays after a failure, because the user may have
 * chosen one that existed before.
 */
private fun ContentResolver.write(uri: Uri, content: ByteArray): Boolean = orNull {
    openOutputStream(uri, "wt")?.use {
        it.write(content)
        true
    }
} == true

private fun ContentResolver.nameOf(uri: Uri): String = orNull {
    query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }
} ?: uri.lastPathSegment.orEmpty()

/** Null if the file cannot be read or is too large to be a vault. */
private fun ContentResolver.read(uri: Uri): ByteArray? =
    orNull { openInputStream(uri)?.use { it.readNBytes(MAX_SIZE + 1) } }?.takeIf { it.size <= MAX_SIZE }

private fun <T : Any> orNull(action: () -> T?): T? = try {
    action()
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
}
