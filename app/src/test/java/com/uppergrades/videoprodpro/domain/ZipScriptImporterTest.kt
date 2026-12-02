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

    @Test
    fun importTextFileAndZip_expandMultiShotSceneFilesIntoSequentialDrafts() {
        val multiShotMd = """
            ---
            title: Binary Addition
            output: binary-addition.mp4
            camera: front
            ---
            <shot id="1" title="Hook" zoom="1.0x">
              <dir when="start">Look into lens</dir>
              Never write two for one plus one in binary.
              <look-off role="exit" dir="left" />
            </shot>
            <shot id="2" title="Rule" zoom="1.5x">
              <look-off role="entry" dir="left" />
              Write zero and carry the one.
              <hold sec="0.5" end="true" />
            </shot>
        """.trimIndent()

        // Single-file import expands into 2 sequential shots
        val singleFileDrafts = ZipScriptImporter.importTextFile("01_binary_addition.md", multiShotMd)
        assertThat(singleFileDrafts).hasSize(2)
        assertThat(singleFileDrafts[0].parentSceneTitle).isEqualTo("Binary Addition")
        assertThat(singleFileDrafts[0].shotNumber).isEqualTo(1)
        assertThat(singleFileDrafts[0].totalShotsInScene).isEqualTo(2)
        assertThat(singleFileDrafts[0].parsedScript.targetFileName).isEqualTo("binary-addition-shot-01.mp4")
        assertThat(singleFileDrafts[1].shotNumber).isEqualTo(2)
        assertThat(singleFileDrafts[1].parsedScript.targetFileName).isEqualTo("binary-addition-shot-02.mp4")

        // ZIP import containing a multi-shot scene + a normal single-shot scene preserves order
        val zipBytes = buildZip(
            mapOf(
                "01_binary_addition.md" to multiShotMd,
                "02_outro.md" to "# Outro\nSubscribe for more GCSE CS tips.",
            ),
        )
        val zipDrafts = ZipScriptImporter.importFromZip(ByteArrayInputStream(zipBytes))
        assertThat(zipDrafts).hasSize(3)
        assertThat(zipDrafts.map { it.title }).containsExactly(
            "Binary Addition · Shot 1: Hook",
            "Binary Addition · Shot 2: Rule",
            "Outro",
        ).inOrder()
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
