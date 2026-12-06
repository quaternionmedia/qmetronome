package media.quaternion.qmetronome

import android.content.pm.PackageManager
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * The parts of the source manifest that Google Play's review reads by name. A misspelt property
 * or permission name builds and runs: the platform ignores a property it does not know, so the
 * only symptom is a declaration Play cannot find.
 */
class PlayPolicyManifestTest {

    private val androidNs = "http://schemas.android.com/apk/res/android"

    private val manifest: Element = DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        .parse(File("src/main/AndroidManifest.xml"))
        .documentElement

    private fun elements(tag: String): List<Element> {
        val nodes = manifest.getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    @Test
    fun `every specialUse foreground service names its subtype under the platform's property`() {
        val specialUse = elements("service")
            .filter { it.getAttributeNS(androidNs, "foregroundServiceType").split('|').contains("specialUse") }
        assertTrue("no specialUse service found; this test reads the wrong file", specialUse.isNotEmpty())
        for (service in specialUse) {
            val properties = service.getElementsByTagName("property")
            val names = (0 until properties.length).map {
                (properties.item(it) as Element).getAttributeNS(androidNs, "name")
            }
            assertEquals(
                "${service.getAttributeNS(androidNs, "name")} property names",
                listOf(PackageManager.PROPERTY_SPECIAL_USE_FGS_SUBTYPE),
                names,
            )
        }
    }

    @Test
    fun `the main manifest names nothing of the Glyph Matrix SDK`() {
        // src/glyph/AndroidManifest.xml holds those entries, so a build without the SDK has none.
        val text = File("src/main/AndroidManifest.xml").readText()
        assertTrue("the manifest is empty; this test reads the wrong file", text.contains("<application"))
        assertFalse(text.contains("com.nothing"))
        assertFalse(text.contains("NothingKey"))
    }

    @Test
    fun `the battery-optimization exemption is never requested directly`() {
        val permissions = elements("uses-permission").map { it.getAttributeNS(androidNs, "name") }
        assertTrue("no permissions found; this test reads the wrong file", permissions.isNotEmpty())
        assertFalse(permissions.contains("android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"))
    }
}
