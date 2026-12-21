package app.fabula.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The cover provider is reachable by every app on the device, so what an
 * address may name is pinned down here: a book id and nothing else.
 */
class ArtworkProviderTest {

    @Test
    fun `a cover address names its book`() {
        assertEquals("/book/42", artworkPath(42))
        assertEquals(42, bookIdOfArtworkPath(artworkPath(42)))
    }

    /** Nothing but a positive number gets through to the file system. */
    @Test
    fun `anything but a book id is refused`() {
        assertNull(bookIdOfArtworkPath(null))
        assertNull(bookIdOfArtworkPath(""))
        assertNull(bookIdOfArtworkPath("/book/"))
        assertNull(bookIdOfArtworkPath("/book/0"))
        assertNull(bookIdOfArtworkPath("/book/-3"))
        assertNull(bookIdOfArtworkPath("/book/../../shared_prefs/x"))
        assertNull(bookIdOfArtworkPath("/book/12/../13"))
        assertNull(bookIdOfArtworkPath("/offline/book-12/cover.jpg"))
    }

    @Test
    fun `the authority follows the package`() {
        assertEquals("app.fabula.artwork", artworkAuthority("app.fabula"))
    }

    /** Readers pick a decoder by the declared type; it has to match the bytes. */
    @Test
    fun `the image type is read from the bytes`() {
        assertEquals("image/jpeg", imageMimeOf(bytes(0xFF, 0xD8, 0xFF, 0xE0)))
        assertEquals("image/png", imageMimeOf(bytes(0x89, 'P'.code, 'N'.code, 'G'.code, 0x0D, 0x0A)))
        assertEquals(
            "image/webp",
            imageMimeOf("RIFF\u0000\u0000\u0000\u0000WEBP".toByteArray(Charsets.ISO_8859_1))
        )
        assertEquals("image/gif", imageMimeOf("GIF89a".toByteArray(Charsets.ISO_8859_1)))
    }

    @Test
    fun `unknown or short headers count as jpeg`() {
        assertEquals("image/jpeg", imageMimeOf(ByteArray(0)))
        assertEquals("image/jpeg", imageMimeOf(bytes(0x00, 0x01)))
        assertEquals("image/jpeg", imageMimeOf("RIFF".toByteArray(Charsets.ISO_8859_1)))
    }

    /** A changed cover gets a new address, so caches keyed by address let go. */
    @Test
    fun `a different cover gets a different version`() {
        val a = bytes(1, 2, 3)
        assertEquals(artworkVersionOf(a), artworkVersionOf(bytes(1, 2, 3)))
        assertNotEquals(artworkVersionOf(a), artworkVersionOf(bytes(1, 2, 4)))
    }

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }
}
