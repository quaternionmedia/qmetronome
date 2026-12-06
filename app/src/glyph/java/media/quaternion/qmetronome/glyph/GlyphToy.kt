package media.quaternion.qmetronome.glyph

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.Toast

/** What the rest of the app may ask of the Glyph Toy. This is the build with the Glyph Matrix
 * SDK; `src/noglyph/` holds the same object for a build without it. */
object GlyphToy {
    const val AVAILABLE = true

    /** Opens the system's Glyph Toys manager, the Developer Kit's way to lead a user to enable
     * an installed toy. A device without it gets a toast. */
    fun openManager(context: Context) {
        val intent = Intent().apply {
            component = ComponentName(
                "com.nothing.thirdparty",
                "com.nothing.thirdparty.matrix.toys.manager.ToysManagerActivity",
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "Glyph Toys manager isn't available on this device", Toast.LENGTH_SHORT).show()
        }
    }
}
