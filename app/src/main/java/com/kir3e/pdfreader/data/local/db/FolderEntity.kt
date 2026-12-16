package com.kir3e.pdfreader.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.kir3e.pdfreader.domain.model.Folder

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
) {
    fun toDomain(): Folder = Folder(
        id = id,
        name = name,
        createdAt = createdAt
    )
}
