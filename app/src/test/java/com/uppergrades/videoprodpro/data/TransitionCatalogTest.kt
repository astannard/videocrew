package com.uppergrades.videoprodpro.data

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

class TransitionCatalogTest {

    private fun loadBundledCatalog(): TransitionCatalog {
        val candidates = listOf(
            File("src/main/assets/${TransitionCatalog.ASSET_FILE_NAME}"),
            File("app/src/main/assets/${TransitionCatalog.ASSET_FILE_NAME}"),
        )
        val assetFile = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate ${TransitionCatalog.ASSET_FILE_NAME} in ${candidates.map { it.absolutePath }}")
        return TransitionCatalog.fromJson(assetFile.readText())
    }

    @Test
    fun bundledTransitionsJsonParsesAllCategoriesAndHtmlLikeTags() {
        val catalog = loadBundledCatalog()

        assertThat(catalog.version).isEqualTo(1)
        assertThat(catalog.markupFormat).isEqualTo("<tag />")
        assertThat(catalog.categories).hasSize(4)
        assertThat(catalog.allTransitions).hasSize(15)

        val ids = catalog.allTransitions.map { it.id }
        val tags = catalog.allTransitions.map { it.tag }
        assertThat(ids).containsNoDuplicates()
        assertThat(tags).containsNoDuplicates()

        catalog.allTransitions.forEach { t ->
            assertThat(t.title).isNotEmpty()
            assertThat(t.tag).matches("^[a-z0-9-]+$")
            assertThat(t.markupTag).isEqualTo("<${t.tag} />")
            assertThat(t.exitCue).isNotEmpty()
            assertThat(t.entryCue).isNotEmpty()
            assertThat(t.bestUsedFor).isNotEmpty()
        }
    }

    @Test
    fun findsTransitionsByHtmlTagAttributesTitleAndAliases() {
        val catalog = loadBundledCatalog()

        assertThat(catalog.findByMarkup("<punch-in />")?.title).isEqualTo("The 20% Punch-In")
        assertThat(catalog.findByMarkup("punch-in")?.id).isEqualTo("punch-in")
        assertThat(catalog.findByMarkup("<look-off dir=\"left\" />")?.tag).isEqualTo("look-off")
        assertThat(catalog.findByMarkup("Lens Wipe")?.tag).isEqualTo("hand-wipe")
        assertThat(catalog.findByMarkup("<tilt-up />")?.title).isEqualTo("Tilt-to-Sky / Ceiling")
        assertThat(catalog.findByMarkup("<unknown />")).isNull()
    }
}
