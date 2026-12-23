package com.uppergrades.videoprodpro.domain

/**
 * Splits a single shot's VPML into what a person edits — plain spoken text — and filming cues
 * (stage directions, zooms, pauses, transitions) that the editor shows as cards instead of raw
 * markup. The YAML frontmatter is kept untouched and hidden.
 *
 * Multi-shot documents (containing `<shot>` blocks) are not handled: [parse] returns null and the
 * caller falls back to its raw editor.
 */
object ShotScriptBlocks {
    sealed interface Block
    data class Text(val text: String) : Block
    data class Cue(val markup: String) : Block

    data class Doc(val header: String, val blocks: List<Block>)

    private val frontmatterRegex = Regex("""\A\s*(---\r?\n[\s\S]*?\r?\n---)[ \t]*(?:\r?\n|\z)""")
    private val cueRegex = Regex(
        """<dir\b[^>]*>[\s\S]*?</dir\s*>|<([a-zA-Z][\w-]*)\b[^<>]*?/>|<([a-zA-Z][\w-]*)\b[^<>]*>[\s\S]*?</\2\s*>""",
        RegexOption.IGNORE_CASE,
    )
    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)')""")
    private val tagNameRegex = Regex("""^<\s*([a-zA-Z][\w-]*)""")

    fun parse(raw: String): Doc? {
        if (Regex("""<shot\b""", RegexOption.IGNORE_CASE).containsMatchIn(raw)) return null
        val fm = frontmatterRegex.find(raw)
        val header = fm?.groupValues?.get(1).orEmpty()
        val body = if (fm != null) raw.substring(fm.range.last + 1) else raw
        val blocks = mutableListOf<Block>()
        var cursor = 0
        fun addText(chunk: String) {
            val t = chunk.trim()
            if (t.isEmpty()) return
            val last = blocks.lastOrNull()
            if (last is Text) blocks[blocks.lastIndex] = Text(last.text + "\n\n" + t) else blocks += Text(t)
        }
        for (m in cueRegex.findAll(body)) {
            addText(body.substring(cursor, m.range.first))
            blocks += Cue(m.value.trim())
            cursor = m.range.last + 1
        }
        addText(body.substring(cursor))
        return Doc(header, blocks)
    }

    fun serialize(doc: Doc): String {
        val body = doc.blocks
            .mapNotNull { b ->
                when (b) {
                    is Text -> b.text.trim().takeIf { it.isNotEmpty() }
                    is Cue -> b.markup.trim()
                }
            }
            .joinToString("\n\n")
        return if (doc.header.isBlank()) body else "${doc.header}\n\n$body\n"
    }

    /** Where [caretInBlock] inside text block [blockIndex] lands in [serialize]'s output. */
    fun rawOffsetOf(doc: Doc, blockIndex: Int, caretInBlock: Int): Int {
        var offset = if (doc.header.isBlank()) 0 else doc.header.length + 2
        var first = true
        doc.blocks.forEachIndexed { i, b ->
            val piece = when (b) {
                is Text -> b.text.trim().takeIf { it.isNotEmpty() }
                is Cue -> b.markup.trim()
            }
            if (i == blockIndex && b is Text) {
                if (!first) offset += 2
                val lead = b.text.length - b.text.trimStart().length
                return offset + (caretInBlock - lead).coerceIn(0, piece?.length ?: 0)
            }
            if (piece != null) {
                if (!first) offset += 2
                offset += piece.length
                first = false
            }
        }
        return offset
    }

    // ---- Friendly descriptions ------------------------------------------------------------

    enum class CueKind { DIRECTION, ZOOM, PAUSE, MOVE, OTHER }

    data class CueInfo(
        val kind: CueKind,
        val title: String,
        val detail: String?,
        /** Text the person can edit: the stage direction text, or the cue's note. */
        val editableText: String,
        val tagName: String,
    )

    fun attributes(markup: String): Map<String, String> =
        attrRegex.findAll(markup.substringBefore('>')).associate { m ->
            m.groupValues[1].lowercase() to (m.groupValues[2].ifEmpty { m.groupValues[3] })
        }

    fun describe(markup: String): CueInfo {
        val tag = tagNameRegex.find(markup.trim())?.groupValues?.get(1)?.lowercase().orEmpty()
        val attrs = attributes(markup)
        val note = attrs["note"]?.trim().orEmpty()
        fun side(): String? = attrs["dir"]?.takeIf { it.isNotBlank() }?.let { "to your $it" }
        fun role(): String? = when (attrs["role"]?.lowercase()) {
            "exit" -> "at the end of this shot"
            "entry" -> "at the start of this shot"
            else -> null
        }
        return when (tag) {
            "dir" -> {
                val inner = markup.substringAfter('>').substringBeforeLast("</").trim()
                    .replace(Regex("\\s+"), " ")
                val atEnd = attrs["when"]?.lowercase() == "end"
                CueInfo(
                    kind = CueKind.DIRECTION,
                    title = if (atEnd) "Stage direction (end)" else "Stage direction",
                    detail = listOfNotNull(inner.ifBlank { null }, attrs["tone"]?.let { "Tone: $it" }).joinToString(" · ").ifBlank { null },
                    editableText = inner,
                    tagName = tag,
                )
            }
            "hold" -> {
                val sec = attrs["sec"] ?: "0.5"
                val atEnd = attrs["end"]?.lowercase() == "true"
                CueInfo(
                    kind = CueKind.PAUSE,
                    title = if (atEnd) "Hold ${sec}s at the end" else "Pause ${sec}s",
                    detail = note.ifBlank { null },
                    editableText = note,
                    tagName = tag,
                )
            }
            "zoom" -> CueInfo(CueKind.ZOOM, "Zoom to ${attrs["to"] ?: attrs["level"] ?: ""}".trim(), note.ifBlank { null }, note, tag)
            else -> {
                val t = ScriptMarkupParser.builtInTransitionForTag(tag)
                val base = t?.title?.removePrefix("The ") ?: tag.replace('-', ' ').replaceFirstChar { it.uppercase() }
                val title = listOfNotNull(base, attrs["to"]?.let { "($it)" }).joinToString(" ")
                val kind = when (tag) {
                    "punch-in", "pull-back", "step-in" -> CueKind.ZOOM
                    else -> if (t != null) CueKind.MOVE else CueKind.OTHER
                }
                val how = when (attrs["role"]?.lowercase()) {
                    "exit" -> t?.exitCue
                    "entry" -> t?.entryCue
                    else -> null
                }
                CueInfo(
                    kind = kind,
                    title = title,
                    detail = listOfNotNull(
                        listOfNotNull(role(), side()).joinToString(", ").ifBlank { null }?.replaceFirstChar { it.uppercase() },
                        note.ifBlank { null } ?: how,
                    ).joinToString(" · ").ifBlank { null },
                    editableText = note,
                    tagName = tag,
                )
            }
        }
    }

    /** Returns [markup] with its person-editable text (direction text or note) replaced. */
    fun withEditableText(markup: String, newText: String): String {
        val clean = newText.trim().replace("\"", "'")
        val tag = tagNameRegex.find(markup.trim())?.groupValues?.get(1)?.lowercase().orEmpty()
        if (tag == "dir") {
            val open = markup.substringBefore('>') + ">"
            return "$open$clean</dir>"
        }
        val noteRegex = Regex("""\snote\s*=\s*("[^"]*"|'[^']*')""", RegexOption.IGNORE_CASE)
        val stripped = markup.replace(noteRegex, "")
        if (clean.isEmpty()) return stripped
        return if (stripped.trimEnd().endsWith("/>")) {
            stripped.trimEnd().removeSuffix("/>").trimEnd() + " note=\"$clean\" />"
        } else {
            val idx = stripped.indexOf('>')
            stripped.substring(0, idx) + " note=\"$clean\"" + stripped.substring(idx)
        }
    }

    /** Returns [markup] with attribute [name] set (added if missing). */
    fun withAttribute(markup: String, name: String, value: String): String {
        val regex = Regex("""(\s$name\s*=\s*)("[^"]*"|'[^']*')""", RegexOption.IGNORE_CASE)
        if (regex.containsMatchIn(markup)) return markup.replace(regex) { "${it.groupValues[1]}\"$value\"" }
        val idx = markup.indexOf('>').let { if (markup[it - 1] == '/') it - 1 else it }
        return markup.substring(0, idx).trimEnd() + " $name=\"$value\"" + (if (markup[idx] == '/') " " else "") + markup.substring(idx)
    }
}
