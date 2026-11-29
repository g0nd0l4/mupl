package org.mupl.app.i18n

import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Checks every translation in src/main/res/values-<code>/strings.xml against the English
 * default (values/strings.xml). Run with `gradlew testDebugUnitTest`.
 *
 * A translation may be partial (missing keys fall back to English), except for the
 * languages in [REQUIRED_COMPLETE], which the maintainers keep complete.
 */
class StringResourcesTest {

    private data class Res(
        val strings: Map<String, String>,
        val plurals: Map<String, Map<String, String>>,
        val untranslatable: Set<String>,
    )

    private val resDir: File = listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }

    private fun load(file: File): Res {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val strings = linkedMapOf<String, String>()
        val plurals = linkedMapOf<String, Map<String, String>>()
        val untranslatable = mutableSetOf<String>()
        val root = doc.documentElement
        for (i in 0 until root.childNodes.length) {
            val el = root.childNodes.item(i) as? Element ?: continue
            val name = el.getAttribute("name")
            if (el.getAttribute("translatable") == "false") untranslatable += name
            when (el.tagName) {
                "string" -> strings[name] = el.textContent
                "plurals" -> {
                    val items = linkedMapOf<String, String>()
                    val nodes = el.getElementsByTagName("item")
                    for (j in 0 until nodes.length) {
                        val item = nodes.item(j) as Element
                        items[item.getAttribute("quantity")] = item.textContent
                    }
                    plurals[name] = items
                }
            }
        }
        return Res(strings, plurals, untranslatable)
    }

    private val default = load(File(resDir, "values/strings.xml"))

    private val translations: Map<String, Res> = resDir.listFiles()!!
        .filter { it.isDirectory && it.name.startsWith("values-") && File(it, "strings.xml").isFile }
        .associate { it.name.removePrefix("values-") to load(File(it, "strings.xml")) }

    /** Format specifiers such as %1$s, %2$d, %d (not %%), sorted so order changes are allowed. */
    private fun specs(text: String): List<String> =
        Regex("""%(\d+\$)?[sdf]""").findAll(text.replace("%%", "")).map { it.value }.sorted().toList()

    @Test
    fun `at least one translation exists`() {
        assertTrue("expected values-ko", "ko" in translations)
    }

    @Test
    fun `translations only use keys that exist in English`() {
        val problems = translations.flatMap { (code, res) ->
            (res.strings.keys - default.strings.keys).map { "$code: unknown string '$it'" } +
                (res.plurals.keys - default.plurals.keys).map { "$code: unknown plurals '$it'" }
        }
        if (problems.isNotEmpty()) fail(problems.joinToString("\n"))
    }

    @Test
    fun `untranslatable keys are not translated`() {
        val problems = translations.flatMap { (code, res) ->
            (res.strings.keys intersect default.untranslatable).map { "$code: '$it' is translatable=\"false\" in values/" }
        }
        if (problems.isNotEmpty()) fail(problems.joinToString("\n"))
    }

    @Test
    fun `format arguments match English`() {
        val problems = mutableListOf<String>()
        translations.forEach { (code, res) ->
            res.strings.forEach { (key, text) ->
                val want = default.strings[key]?.let(::specs) ?: return@forEach
                if (specs(text) != want) problems += "$code: '$key' has ${specs(text)}, English has $want"
            }
            res.plurals.forEach { (key, items) ->
                val want = default.plurals[key]?.get("other")?.let(::specs) ?: return@forEach
                items.forEach { (q, text) ->
                    if (specs(text) != want) problems += "$code: plurals '$key' [$q] has ${specs(text)}, English has $want"
                }
            }
        }
        if (problems.isNotEmpty()) fail(problems.joinToString("\n"))
    }

    @Test
    fun `every plurals has an other item`() {
        val all = mapOf("en (values)" to default) + translations
        val problems = all.flatMap { (code, res) ->
            res.plurals.filterValues { "other" !in it }.keys.map { "$code: plurals '$it' has no quantity=\"other\"" }
        }
        if (problems.isNotEmpty()) fail(problems.joinToString("\n"))
    }

    @Test
    fun `required languages are complete`() {
        val translatable = default.strings.keys - default.untranslatable
        val problems = REQUIRED_COMPLETE.flatMap { code ->
            val res = translations[code] ?: return@flatMap listOf("$code: values-$code/strings.xml is missing")
            (translatable - res.strings.keys).map { "$code: missing string '$it'" } +
                (default.plurals.keys - res.plurals.keys).map { "$code: missing plurals '$it'" }
        }
        if (problems.isNotEmpty()) fail(problems.joinToString("\n"))
    }

    private companion object {
        /** Languages the maintainers keep 100% translated. Community languages may be partial. */
        val REQUIRED_COMPLETE = listOf("ko")
    }
}
