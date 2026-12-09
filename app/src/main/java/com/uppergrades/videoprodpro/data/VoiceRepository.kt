package com.uppergrades.videoprodpro.data

import android.content.Context
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class VoiceRepository(
    private val dbFile: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    constructor(
        context: Context,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(
        dbFile = File(context.filesDir, "script_voices.json"),
        ioDispatcher = ioDispatcher,
    )
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val mutex = Mutex()

    private var database = ScriptVoiceLibraryDatabase()

    private val _voices = MutableStateFlow(BuiltInScriptVoices.all)
    val voices: StateFlow<List<ScriptVoice>> = _voices.asStateFlow()

    suspend fun load() {
        mutex.withLock {
            val loaded = withContext(ioDispatcher) {
                if (!dbFile.exists()) return@withContext ScriptVoiceLibraryDatabase()
                runCatching {
                    json.decodeFromString<ScriptVoiceLibraryDatabase>(dbFile.readText())
                }.getOrDefault(ScriptVoiceLibraryDatabase())
            }
            database = loaded
            _voices.value = mergeWithBuiltIns(loaded)
        }
    }

    suspend fun saveVoice(voice: ScriptVoice): ScriptVoice {
        val trimmedName = voice.name.trim().ifBlank { "Custom Voice" }.take(40)
        val trimmedStyle = voice.stylePrompt.trim().take(400)
        val trimmedSummary = voice.shortSummary.trim()
            .ifBlank { trimmedStyle.take(72).ifBlank { "${voice.pacing.displayName} delivery voice." } }
            .take(90)
        val trimmedAvoid = voice.wordsToAvoid.trim().take(160)
        val trimmedSample = voice.samplePhrase.trim().take(140)

        val builtInDefault = BuiltInScriptVoices.findById(voice.id)
        val normalized = if (builtInDefault != null) {
            voice.copy(
                id = builtInDefault.id,
                name = trimmedName,
                shortSummary = trimmedSummary,
                stylePrompt = trimmedStyle.ifBlank { builtInDefault.stylePrompt },
                wordsToAvoid = trimmedAvoid,
                samplePhrase = trimmedSample,
                mappedToneName = if (voice.pacing == builtInDefault.pacing) {
                    builtInDefault.mappedToneName
                } else {
                    voice.pacing.defaultTone.name
                },
                isBuiltIn = true,
                isCustomized = true,
            )
        } else {
            val customId = voice.id.trim().ifBlank { "custom_${UUID.randomUUID().toString().take(8)}" }
            voice.copy(
                id = customId,
                name = trimmedName,
                shortSummary = trimmedSummary,
                stylePrompt = trimmedStyle.ifBlank { "Natural spoken delivery suited to the topic." },
                wordsToAvoid = trimmedAvoid,
                samplePhrase = trimmedSample,
                mappedToneName = voice.pacing.defaultTone.name,
                isBuiltIn = false,
                isCustomized = false,
            )
        }

        mutateAndPersist { current ->
            if (normalized.isBuiltIn) {
                val filtered = current.builtInOverrides.filterNot { it.id == normalized.id }
                current.copy(builtInOverrides = filtered + normalized)
            } else {
                val existingIdx = current.customVoices.indexOfFirst { it.id == normalized.id }
                val updatedCustom = if (existingIdx >= 0) {
                    current.customVoices.toMutableList().apply { set(existingIdx, normalized) }
                } else {
                    current.customVoices + normalized
                }
                current.copy(customVoices = updatedCustom)
            }
        }
        return normalized
    }

    suspend fun resetBuiltInVoice(voiceId: String) {
        if (BuiltInScriptVoices.findById(voiceId) == null) return
        mutateAndPersist { current ->
            current.copy(
                builtInOverrides = current.builtInOverrides.filterNot { it.id == voiceId },
            )
        }
    }

    suspend fun deleteCustomVoice(voiceId: String) {
        if (BuiltInScriptVoices.findById(voiceId) != null) return
        mutateAndPersist { current ->
            current.copy(
                customVoices = current.customVoices.filterNot { it.id == voiceId },
            )
        }
    }

    suspend fun duplicateVoice(voiceId: String): ScriptVoice? {
        val source = findById(voiceId) ?: return null
        val copy = source.copy(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = "${source.name.take(32)} Copy",
            isBuiltIn = false,
            isCustomized = false,
        )
        return saveVoice(copy)
    }

    fun findById(voiceId: String?): ScriptVoice? {
        val cleaned = voiceId?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return _voices.value.firstOrNull { it.id == cleaned }
    }

    fun resolveVoice(
        voiceId: String?,
        fallbackDefaultId: String = BuiltInScriptVoices.DEFAULT_ID,
    ): ScriptVoice {
        return findById(voiceId)
            ?: findById(fallbackDefaultId)
            ?: _voices.value.firstOrNull()
            ?: BuiltInScriptVoices.defaultVoice()
    }

    private fun mergeWithBuiltIns(db: ScriptVoiceLibraryDatabase): List<ScriptVoice> {
        val overridesById = db.builtInOverrides.associateBy { it.id }
        val builtIns = BuiltInScriptVoices.all.map { preset ->
            overridesById[preset.id]?.copy(isBuiltIn = true, isCustomized = true) ?: preset
        }
        val customs = db.customVoices
            .filter { BuiltInScriptVoices.findById(it.id) == null }
            .map { it.copy(isBuiltIn = false, isCustomized = false) }
        return builtIns + customs
    }

    private suspend fun mutateAndPersist(
        transform: (ScriptVoiceLibraryDatabase) -> ScriptVoiceLibraryDatabase,
    ) {
        mutex.withLock {
            val updated = transform(database)
            database = updated
            _voices.value = mergeWithBuiltIns(updated)
            withContext(ioDispatcher) {
                dbFile.parentFile?.mkdirs()
                val tmpFile = File(dbFile.parentFile, "${dbFile.name}.tmp")
                tmpFile.writeText(json.encodeToString(updated))
                if (!tmpFile.renameTo(dbFile)) {
                    dbFile.writeText(tmpFile.readText())
                    tmpFile.delete()
                }
            }
        }
    }
}
