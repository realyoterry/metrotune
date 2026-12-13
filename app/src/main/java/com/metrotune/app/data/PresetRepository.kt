package com.metrotune.app.data

import com.metrotune.app.domain.MetronomeConfig
import com.metrotune.app.domain.Preset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PresetRepository(private val dao: PresetDao) {

    val presets: Flow<List<Preset>> = dao.observeAll().map { list -> list.map(PresetEntity::toDomain) }

    suspend fun get(id: Long): Preset? = dao.getById(id)?.toDomain()

    /** Creates a preset, or replaces the one with the same name (case-insensitive). */
    suspend fun save(name: String, config: MetronomeConfig): Preset {
        val cleanName = name.trim()
        val now = System.currentTimeMillis()
        val existing = dao.getByName(cleanName)
        return if (existing != null) {
            val updated = config.toEntity(existing.id, cleanName, existing.createdAt, now)
            dao.update(updated)
            updated.toDomain()
        } else {
            val id = dao.insert(config.toEntity(0, cleanName, now, now))
            Preset(id, cleanName, config, now)
        }
    }

    /** Returns false when the name is empty, taken by another preset, or the preset no longer exists. */
    suspend fun rename(id: Long, newName: String): Boolean {
        val cleanName = newName.trim()
        if (cleanName.isEmpty()) return false
        val clash = dao.getByName(cleanName)
        if (clash != null && clash.id != id) return false
        val current = dao.getById(id) ?: return false
        dao.update(current.copy(name = cleanName, updatedAt = System.currentTimeMillis()))
        return true
    }

    suspend fun delete(id: Long) = dao.deleteById(id)

    /** Re-inserts a deleted preset under its original id (used by "Undo"). */
    suspend fun restore(preset: Preset): Boolean = runCatching {
        dao.insert(preset.config.toEntity(preset.id, preset.name, preset.updatedAt, preset.updatedAt))
    }.isSuccess
}
