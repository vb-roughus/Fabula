package app.fabula.player

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import app.fabula.FabulaApp
import java.io.File
import java.io.FileNotFoundException

/**
 * Hands a book's cover to other processes: the Bluetooth stack that sends it to
 * a car's display, the system's media controls, a future Android Auto browser.
 *
 * The cover already travels as bytes inside the media metadata, which is how
 * the notification and the lock screen show it. But that is not the only
 * place the system looks. The session also publishes its queue -- one entry
 * per file of the book -- and the Bluetooth stack takes the playing track from
 * there when it can. A queue entry carries the cover only as an address, and
 * the two addresses this app used to give were both dead ends from outside it:
 * the server URL needs the user's login, and a downloaded cover lives in
 * private storage. Other processes load artwork from `content://` addresses,
 * which is what this provider serves.
 *
 * Read-only, and it serves nothing but the cover files [publishArtwork] put in
 * its own directory, addressed by book id. Exported without a permission on
 * purpose: the readers are system components whose package names differ
 * between devices, and a book cover is what the car shows to anyone in it.
 */
class ArtworkProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String? {
        val bookId = bookIdOfArtworkPath(uri.path) ?: return null
        val file = artworkFile(context?.filesDir ?: return null, bookId)
        val header = runCatching {
            file.inputStream().use { input -> ByteArray(12).also { input.read(it) } }
        }.getOrNull() ?: return null
        return imageMimeOf(header)
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw SecurityException("Covers are read-only")
        val bookId = bookIdOfArtworkPath(uri.path)
            ?: throw FileNotFoundException("Not a cover: $uri")
        val filesDir = context?.filesDir ?: throw FileNotFoundException("No storage")
        val file = artworkFile(filesDir, bookId)
        if (!file.isFile) throw FileNotFoundException("No cover for book $bookId")

        // Which component actually came for the cover is the one thing a car
        // problem cannot be diagnosed without, and it is invisible otherwise.
        // The app may still be starting up when the first request arrives.
        runCatching {
            val caller = runCatching { callingPackage }.getOrNull() ?: "?"
            (context?.applicationContext as? FabulaApp)?.logStore
                ?.i("Cover", "Cover für Buch $bookId an $caller ausgeliefert")
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
}

/** Where [ArtworkProvider] keeps the covers it serves, under the app's files. */
private const val ARTWORK_DIR = "artwork"

/** Covers kept around for books played recently; older ones are cleared. */
private const val ARTWORK_KEEP = 30

/** The authority in the manifest is `${applicationId}.artwork`. */
internal fun artworkAuthority(packageName: String): String = "$packageName.artwork"

/** The path of a book's cover inside the provider. */
internal fun artworkPath(bookId: Int): String = "/book/$bookId"

/**
 * The book a provider path names, or null for anything else. Only a plain
 * number is accepted, so no path ever reaches the file system from outside.
 */
internal fun bookIdOfArtworkPath(path: String?): Int? {
    if (path == null || !path.startsWith("/book/")) return null
    val id = path.removePrefix("/book/").toIntOrNull() ?: return null
    return id.takeIf { it > 0 }
}

/** What the stored bytes are, from their first bytes. JPEG when unsure. */
internal fun imageMimeOf(header: ByteArray): String {
    fun at(i: Int) = if (i < header.size) header[i].toInt() and 0xFF else -1
    return when {
        at(0) == 0x89 && at(1) == 'P'.code && at(2) == 'N'.code && at(3) == 'G'.code -> "image/png"
        at(0) == 'R'.code && at(1) == 'I'.code && at(2) == 'F'.code && at(3) == 'F'.code &&
            at(8) == 'W'.code && at(9) == 'E'.code && at(10) == 'B'.code && at(11) == 'P'.code -> "image/webp"
        at(0) == 'G'.code && at(1) == 'I'.code && at(2) == 'F'.code -> "image/gif"
        else -> "image/jpeg"
    }
}

/**
 * The version tag in a cover's address. A new cover gets a new address, so a
 * reader that caches by address -- the system's media controls do -- does not
 * keep showing the old one.
 */
internal fun artworkVersionOf(bytes: ByteArray): String =
    Integer.toHexString(bytes.contentHashCode())

internal fun artworkFile(filesDir: File, bookId: Int): File =
    File(File(filesDir, ARTWORK_DIR), "book-$bookId")

/**
 * Puts [bytes] where [ArtworkProvider] serves them and returns their address,
 * or null when they could not be stored -- the cover then simply goes without
 * an address, as before.
 *
 * Rewritten only when the cover changed, and the covers of books not played in
 * a while are cleared, so the directory stays a handful of small files.
 */
internal fun publishArtwork(context: Context, bookId: Int, bytes: ByteArray): Uri? = runCatching {
    val file = artworkFile(context.filesDir, bookId)
    val dir = file.parentFile ?: return@runCatching null
    dir.mkdirs()
    val unchanged = file.isFile && file.length() == bytes.size.toLong() &&
        file.readBytes().contentEquals(bytes)
    if (unchanged) {
        file.setLastModified(System.currentTimeMillis())
    } else {
        val tmp = File(dir, "${file.name}.tmp")
        tmp.writeBytes(bytes)
        if (file.exists()) file.delete()
        if (!tmp.renameTo(file)) return@runCatching null
        pruneArtwork(dir)
    }
    Uri.Builder()
        .scheme("content")
        .authority(artworkAuthority(context.packageName))
        .path(artworkPath(bookId))
        .appendQueryParameter("v", artworkVersionOf(bytes))
        .build()
}.getOrNull()

/** The cover stored for [bookId] by an earlier [publishArtwork], if any. */
internal fun publishedArtwork(context: Context, bookId: Int): ByteArray? = runCatching {
    artworkFile(context.filesDir, bookId).takeIf { it.isFile }?.readBytes()
}.getOrNull()?.takeIf { it.isNotEmpty() }

private fun pruneArtwork(dir: File) {
    val covers = dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") } ?: return
    covers.sortedByDescending { it.lastModified() }
        .drop(ARTWORK_KEEP)
        .forEach { it.delete() }
}
