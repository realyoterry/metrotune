package com.metrotune.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.metrotune.app.domain.MetronomeConfig
import com.metrotune.app.domain.Preset
import com.metrotune.app.domain.decodeAccents
import com.metrotune.app.domain.encode

@Entity(
    tableName = "presets",
    indices = [Index(value = ["name"], unique = true)],
)
data class PresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val bpm: Int,
    val beatsPerBar: Int,
    val noteValue: Int,
    /** Comma separated [com.metrotune.app.domain.AccentLevel] codes, one per beat. */
    val accents: String,
    val createdAt: Long,
    val updatedAt: Long,
)

fun PresetEntity.toDomain() = Preset(
    id = id,
    name = name,
    config = MetronomeConfig(
        bpm = bpm,
        noteValue = noteValue,
        accents = decodeAccents(accents, beatsPerBar),
    ),
    updatedAt = updatedAt,
)

fun MetronomeConfig.toEntity(id: Long, name: String, createdAt: Long, updatedAt: Long) = PresetEntity(
    id = id,
    name = name,
    bpm = bpm,
    beatsPerBar = beatsPerBar,
    noteValue = noteValue,
    accents = accents.encode(),
    createdAt = createdAt,
    updatedAt = updatedAt,
)
