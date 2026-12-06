package media.quaternion.qmetronome.glyph

import android.content.Context

/** What the rest of the app may ask of the Glyph Toy. This is the build without the Glyph Matrix
 * SDK, which has no toy; `src/glyph/` holds the same object for a build with it. */
object GlyphToy {
    const val AVAILABLE = false

    fun openManager(context: Context) = Unit
}
