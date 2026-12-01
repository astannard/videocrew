package com.uppergrades.videoprodpro.domain

import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class ZipScriptImporterTest {

    @Test
    fun importFromZip_sortsNaturallyFiltersUnsupportedAndParsesDirections() {
        val zipBytes = buildZip(
            mapOf(
                "__MACOSX/._01_intro.md" to "junk",
                ".DS_Store" to "junk",
                "README.md" to "# Index of all scripts\n| 01 | intro |",
                "../evil.txt" to "blocked",
                "image.png" to "not-text",
                "10_outro.txt" to "[START: Look right]\nSee you next week!\n[END: Wave]",
                "2_demo.md" to "# Live Demo\nCheck out the slider.",
                "1_intro.md" to "[START: Look left]\nHello world!",
            ),
        )

        val drafts = ZipScriptImporter.importFromZip(ByteArrayInputStream(zipBytes))

        assertThat(drafts).hasSize(3)
        assertThat(drafts.map { it.title }).containsExactly(
            "intro",
            "Live Demo",
            "outro",
        ).inOrder()

        assertThat(drafts[0].parsedScript.startDirections).containsExactly("Look left")
        assertThat(drafts[0].parsedScript.spokenScript).isEqualTo("Hello world!")
        assertThat(drafts[2].parsedScript.endDirections).containsExactly("Wave")
    }

    private fun buildZip(entries: Map<String, String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            entries.forEach { (name, content) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }
}
