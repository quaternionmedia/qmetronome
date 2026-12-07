package media.quaternion.qmetronome

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * The backup rules name each settings file the app writes, and nothing else. A section with an
 * include backs up only what it includes, so a settings file added without a rule builds, runs
 * and is silently missing after a restore.
 */
class BackupRulesTest {

    private val rules: Element = DocumentBuilderFactory.newInstance()
        .newDocumentBuilder()
        .parse(File("src/main/res/xml/data_extraction_rules.xml"))
        .documentElement

    /** Every SharedPreferences file name declared in the app's source, as the file on disk. */
    private val settingsFiles: Set<String> = File("src/main/java").walkTopDown()
        .filter { it.extension == "kt" }
        .flatMap { Regex("""const val PREFS_NAME = "([^"]+)"""").findAll(it.readText()) }
        .map { it.groupValues[1] + ".xml" }
        .toSet()

    private fun included(section: String): Set<String> {
        val sections = rules.getElementsByTagName(section)
        assertEquals("$section sections", 1, sections.length)
        val element = sections.item(0) as Element
        assertEquals("$section excludes", 0, element.getElementsByTagName("exclude").length)
        val includes = element.getElementsByTagName("include")
        return (0 until includes.length).map { includes.item(it) as Element }
            .onEach { assertEquals("sharedpref", it.getAttribute("domain")) }
            .map { it.getAttribute("path") }
            .toSet()
    }

    @Test
    fun `cloud backup and device transfer carry the settings files and nothing else`() {
        assertTrue("no settings file found; this test reads the wrong directory", settingsFiles.size >= 2)
        assertEquals(settingsFiles, included("cloud-backup"))
        assertEquals(settingsFiles, included("device-transfer"))
    }

    @Test
    fun `every settings file is opened under its declared name`() {
        // The rule above reads PREFS_NAME constants, so a file opened under a literal would escape it.
        val literal = File("src/main/java").walkTopDown()
            .filter { it.extension == "kt" }
            .filter { Regex("""getSharedPreferences\(\s*"""").containsMatchIn(it.readText()) }
            .map { it.name }
            .toList()
        assertEquals(emptyList<String>(), literal)
    }
}
