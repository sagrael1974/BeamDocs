package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

import androidx.room.TypeConverters

@Database(
    entities = [DocumentEntity::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun documentsDao(): DocumentsDao
}
