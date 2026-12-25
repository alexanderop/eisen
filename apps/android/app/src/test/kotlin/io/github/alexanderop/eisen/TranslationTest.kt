package io.github.alexanderop.eisen

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

internal fun labels(directory: String, catalog: String): Map<String, String> {
    val parser = DocumentBuilderFactory.newInstance().newDocumentBuilder()
    val strings = parser.parse(File("src/main/res/$directory/$catalog.xml")).getElementsByTagName("string")
    return (0 until strings.length).associate { index ->
        val node = strings.item(index)
        node.attributes.getNamedItem("name").nodeValue to node.textContent.trim('"').replace("\\'", "'")
    }
}

class TranslationTest {
    @Test fun `shared and screen messages have matching German translations and arguments`() {
        val argument = Regex("""%[0-9]+[$][a-zA-Z]""")
        fun arguments(text: String) = argument.findAll(text).map { it.value }.sorted().toList()
        val seen = mutableMapOf<Pair<String, String>, String>()
        for (catalog in listOf("shared", "interface")) {
            val english = labels("values", catalog)
            val german = labels("values-de", catalog)
            assertEquals(catalog, english.keys, german.keys)
            for ((key, text) in english) {
                val translation = german.getValue(key)
                assertEquals("Use shared_ keys only in shared.xml: $key", catalog == "shared", key.startsWith("shared_"))
                assertTrue(key, translation.isNotBlank())
                assertEquals(key, arguments(text), arguments(translation))
                val previous = seen.put(text to translation, key)
                assertTrue("$key duplicates $previous. Reuse the message in shared.xml.", previous == null)
            }
        }
    }

    @Test fun `messages used in several screens are discoverable in shared resources`() {
        val reference = Regex("""\bR\.string\.(ui_\w+)""")
        val users = mutableMapOf<String, MutableSet<String>>()
        File("src/main/kotlin").walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            reference.findAll(file.readText()).forEach {
                users.getOrPut(it.groupValues[1]) { mutableSetOf() }.add(file.path)
            }
        }
        val repeated = users.filterValues { it.size > 1 }
        assertTrue("Move to shared.xml and rename with shared_: $repeated", repeated.isEmpty())
    }
}
