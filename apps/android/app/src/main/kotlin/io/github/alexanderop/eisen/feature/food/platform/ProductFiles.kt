package io.github.alexanderop.eisen.feature.food.platform

import java.io.File
import java.io.IOException

/** One file per barcode, independent of diary saves and the 16 MiB backup. */
internal class ProductFiles(files: File) {
    private val directory = File(files, "off-products")
    private fun file(code: String): File? =
        if (code.matches(Regex("[0-9]{8,14}"))) File(directory, "$code.json") else null

    fun read(code: String): String? = try {
        file(code)?.takeIf { it.isFile }?.readText()
    } catch (_: IOException) {
        null
    }

    fun save(code: String, json: String) {
        val target = file(code) ?: return
        try {
            directory.mkdirs()
            val temp = File.createTempFile("off", ".tmp", directory)
            try {
                temp.writeText(json)
                temp.renameTo(target)
            } finally {
                temp.delete()
            }
        } catch (_: IOException) {
            // A full disk must not prevent logging the food. Retry on the next cache miss.
        }
    }
}
