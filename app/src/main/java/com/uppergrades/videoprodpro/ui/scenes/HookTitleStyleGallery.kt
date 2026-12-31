package com.uppergrades.videoprodpro.ui.scenes

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.uppergrades.videoprodpro.domain.HookStyleFilter
import com.uppergrades.videoprodpro.domain.HookTitleColorScheme
import com.uppergrades.videoprodpro.domain.HookTitleConfig
import com.uppergrades.videoprodpro.domain.HookTitleEntranceTransition
import com.uppergrades.videoprodpro.domain.HookTitleExitTransition
import com.uppergrades.videoprodpro.domain.HookTitleFont
import com.uppergrades.videoprodpro.domain.HookTitleGalleryStyle
import com.uppergrades.videoprodpro.domain.HookTitleLayoutMode
import com.uppergrades.videoprodpro.domain.HookTitlePosition
import com.uppergrades.videoprodpro.domain.HookTitleRenderer
import com.uppergrades.videoprodpro.domain.HookTitleStyle
import com.uppergrades.videoprodpro.domain.HookTitleStyleCatalog
import com.uppergrades.videoprodpro.domain.HookTitleStyleSearch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Favourites, recently used and saved looks for the style gallery (on this phone only). */
internal class HookStyleGalleryPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("hook_style_gallery", Context.MODE_PRIVATE)

    fun favourites(): Set<String> = prefs.getStringSet(KEY_FAVOURITES, emptySet()).orEmpty().toSet()

    fun setFavourite(key: String, favourite: Boolean) {
        val next = favourites().toMutableSet().apply { if (favourite) add(key) else remove(key) }
        prefs.edit().putStringSet(KEY_FAVOURITES, next).apply()
    }

    fun recents(): List<String> = prefs.getString(KEY_RECENTS, "").orEmpty().split(',').filter { it.isNotBlank() }

    fun addRecent(key: String) {
        val next = (listOf(key) + recents().filter { it != key }).take(MAX_RECENTS)
        prefs.edit().putString(KEY_RECENTS, next.joinToString(",")).apply()
    }

    fun savedLooks(): List<HookTitleGalleryStyle> {
        val raw = prefs.getString(KEY_SAVED, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i -> decodeLook(array.getJSONObject(i)) }
        }.getOrDefault(emptyList())
    }

    fun saveLook(config: HookTitleConfig): HookTitleGalleryStyle {
        val existing = savedLooks()
        val look = lookFrom(config, key = "saved_${System.currentTimeMillis()}", number = existing.size + 1)
        writeSaved(existing + look)
        return look
    }

    fun deleteLook(key: String) = writeSaved(savedLooks().filter { it.key != key })

    private fun writeSaved(looks: List<HookTitleGalleryStyle>) {
        val array = JSONArray()
        looks.forEach { array.put(encodeLook(it)) }
        prefs.edit().putString(KEY_SAVED, array.toString()).apply()
    }

    private fun encodeLook(look: HookTitleGalleryStyle) = JSONObject().apply {
        put("key", look.key)
        put("name", look.name)
        put("scheme", look.scheme.key)
        put("face", look.savedFace)
        look.savedSide?.let { put("side", it) }
        look.savedOutline?.let { put("outline", it) }
        look.savedShadow?.let { put("shadow", it) }
        put("font", look.font.key)
        put("style", look.style.key)
        put("layout", look.layoutMode.key)
        put("position", look.position.key)
        put("size", look.fontSizeScale.toDouble())
        put("entrance", look.entrance.key)
        put("exit", look.exit.key)
        put("behind", look.behindYou)
    }

    private fun decodeLook(o: JSONObject): HookTitleGalleryStyle? = runCatching {
        HookTitleGalleryStyle(
            key = o.getString("key"),
            name = o.getString("name"),
            description = "Saved on this phone",
            tags = setOf("saved", "mine"),
            scheme = HookTitleColorScheme.CLASSIC_CREAM,
            font = HookTitleFont.fromKey(o.optString("font")),
            style = HookTitleStyle.fromKey(o.optString("style")),
            layoutMode = HookTitleLayoutMode.fromKey(o.optString("layout")),
            position = HookTitlePosition.fromKey(o.optString("position")),
            fontSizeScale = o.optDouble("size", 1.65).toFloat(),
            entrance = HookTitleEntranceTransition.fromKey(o.optString("entrance")),
            exit = HookTitleExitTransition.fromKey(o.optString("exit")),
            behindYou = o.optBoolean("behind", false),
            savedFace = o.getLong("face"),
            savedSide = if (o.has("side")) o.getLong("side") else null,
            savedOutline = if (o.has("outline")) o.getLong("outline") else null,
            savedShadow = if (o.has("shadow")) o.getLong("shadow") else null,
            isSavedLook = true,
        )
    }.getOrNull()

    private companion object {
        const val KEY_FAVOURITES = "favourites"
        const val KEY_RECENTS = "recents"
        const val KEY_SAVED = "saved_looks"
        const val MAX_RECENTS = 8
    }
}

/** Builds a gallery entry from the title's current look, for "Save my current look". */
internal fun lookFrom(config: HookTitleConfig, key: String, number: Int) = HookTitleGalleryStyle(
    key = key,
    name = "My look $number",
    description = "Saved on this phone",
    tags = setOf("saved", "mine"),
    scheme = HookTitleColorScheme.CLASSIC_CREAM,
    font = config.font,
    style = config.style,
    layoutMode = config.layoutMode,
    position = config.position,
    fontSizeScale = config.fontSizeScale,
    entrance = config.entranceTransition,
    exit = config.exitTransition,
    behindYou = config.placeBehindPerson,
    savedFace = config.textColorArgb,
    savedSide = config.sideColorArgb,
    savedOutline = config.outlineColorArgb,
    savedShadow = config.shadowColorArgb,
    isSavedLook = true,
)

private object GalleryPreviewCache {
    val bitmaps = LruCache<String, Bitmap>(64)
    /** Two renders at a time keeps scrolling smooth on mid-range phones. */
    val renderSlots = Semaphore(2)
}

private enum class GalleryShelf(val label: String) { ALL("All"), FAVOURITES("Favourites"), RECENT("Recent"), SAVED("My looks") }

/**
 * Full-screen gallery of complete title looks. Tapping a card applies it straight away (the
 * card behind the dialog updates too); Undo puts back the look from before the gallery opened.
 */
@Composable
internal fun HookTitleStyleGalleryScreen(
    config: HookTitleConfig,
    onClose: () -> Unit,
    onEdit: ((HookTitleConfig) -> HookTitleConfig) -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { HookStyleGalleryPrefs(context) }
    var query by rememberSaveable { mutableStateOf("") }
    var shelf by rememberSaveable { mutableStateOf(GalleryShelf.ALL) }
    var activeFilters by remember { mutableStateOf(emptySet<HookStyleFilter>()) }
    var favourites by remember { mutableStateOf(prefs.favourites()) }
    var recents by remember { mutableStateOf(prefs.recents()) }
    var savedLooks by remember { mutableStateOf(prefs.savedLooks()) }
    val lookBeforeGallery = remember { config }
    var appliedName by remember { mutableStateOf<String?>(null) }

    val catalog = remember(savedLooks) { savedLooks + HookTitleStyleCatalog.all }
    val shelfStyles = when (shelf) {
        GalleryShelf.ALL -> HookTitleStyleCatalog.all + savedLooks
        GalleryShelf.FAVOURITES -> catalog.filter { it.key in favourites }
        GalleryShelf.RECENT -> recents.mapNotNull { key -> catalog.firstOrNull { it.key == key } }
        GalleryShelf.SAVED -> savedLooks
    }
    val results = HookTitleStyleSearch.search(query, shelfStyles)
        .filter { style -> activeFilters.all { it in style.filters } }
    val current = catalog.firstOrNull { it.matches(config) }
    val previewText = config.trimmedText.ifBlank { "Your hook title" }

    fun apply(style: HookTitleGalleryStyle) {
        onEdit { style.applyTo(it) }
        prefs.addRecent(style.key)
        recents = prefs.recents()
        appliedName = style.name
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    Text(
                        text = "Style gallery",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onClose) { Text("Done") }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Search: bold red, calm, teacher, neon…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, contentDescription = "Clear search") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    items(GalleryShelf.entries) { s ->
                        FilterChip(selected = shelf == s, onClick = { shelf = s }, label = { Text(s.label) })
                    }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 6.dp),
                ) {
                    items(HookStyleFilter.entries) { f ->
                        val on = f in activeFilters
                        FilterChip(
                            selected = on,
                            onClick = { activeFilters = if (on) activeFilters - f else activeFilters + f },
                            label = { Text(f.label) },
                            leadingIcon = if (on) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else {
                                null
                            },
                        )
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (shelf == GalleryShelf.SAVED || shelf == GalleryShelf.ALL) {
                        item(span = { GridItemSpan(2) }) {
                            TextButton(onClick = {
                                val look = prefs.saveLook(config)
                                savedLooks = prefs.savedLooks()
                                appliedName = "Saved as ${look.name}"
                            }) { Text("Save my current look") }
                        }
                    }
                    if (results.isEmpty()) {
                        item(span = { GridItemSpan(2) }) {
                            Text(
                                text = when {
                                    shelf == GalleryShelf.FAVOURITES && favourites.isEmpty() -> "Tap the heart on a style to keep it here."
                                    shelf == GalleryShelf.RECENT && recents.isEmpty() -> "Styles you use will show here."
                                    shelf == GalleryShelf.SAVED && savedLooks.isEmpty() -> "Save your current look to reuse it on other videos."
                                    else -> "No styles match. Try fewer words or clear a filter."
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp),
                            )
                        }
                    }
                    items(results, key = { it.key }) { style ->
                        GalleryStyleCard(
                            style = style,
                            previewText = previewText,
                            selected = style == current,
                            favourite = style.key in favourites,
                            onApply = { apply(style) },
                            onToggleFavourite = {
                                prefs.setFavourite(style.key, style.key !in favourites)
                                favourites = prefs.favourites()
                            },
                            onDelete = if (style.isSavedLook) {
                                {
                                    prefs.deleteLook(style.key)
                                    savedLooks = prefs.savedLooks()
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
                appliedName?.let { name ->
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (name.startsWith("Saved as")) name else "Applied $name",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!name.startsWith("Saved as")) {
                                TextButton(onClick = {
                                    onEdit { now -> lookBeforeGallery.copy(enabled = now.enabled, text = now.text) }
                                    appliedName = null
                                }) { Text("Undo") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryStyleCard(
    style: HookTitleGalleryStyle,
    previewText: String,
    selected: Boolean,
    favourite: Boolean,
    onApply: () -> Unit,
    onToggleFavourite: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onApply),
    ) {
        Column {
            GalleryPreview(style = style, previewText = previewText)
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = style.name,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = style.font.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete saved look") }
                }
                IconButton(onClick = onToggleFavourite) {
                    Icon(
                        imageVector = if (favourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (favourite) "Remove from favourites" else "Add to favourites",
                        tint = if (favourite) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Small cached render of the person's own title in this style, on a neutral outdoor backdrop. */
@Composable
private fun GalleryPreview(style: HookTitleGalleryStyle, previewText: String) {
    val cacheKey = "${style.key}|${style.savedFace}|${style.font.key}|$previewText"
    val bitmap by produceState(initialValue = GalleryPreviewCache.bitmaps.get(cacheKey), cacheKey) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.Default) {
            GalleryPreviewCache.renderSlots.withPermit {
                runCatching {
                    val previewConfig = style.applyTo(HookTitleConfig()).copy(
                        enabled = true,
                        text = previewText,
                        matchRoomLighting = false,
                        placeBehindPerson = false,
                    )
                    HookTitleRenderer.renderBitmap(previewConfig, 540, 960)
                }.getOrNull()
            }
        }?.also { GalleryPreviewCache.bitmaps.put(cacheKey, it) }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.25f)
            .background(Brush.verticalGradient(listOf(Color(0xFF6B8FB5), Color(0xFF3E5A3A), Color(0xFF3B2F25)))),
        contentAlignment = Alignment.Center,
    ) {
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = "${style.name} preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(8.dp),
            )
        } ?: CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        if (style.behindYou) {
            Text(
                text = "Behind you",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .background(Color(0x99000000), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}
