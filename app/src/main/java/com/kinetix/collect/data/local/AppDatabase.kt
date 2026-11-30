package com.kinetix.collect.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter fun fromTaskStatus(v: TaskStatus): String = v.name
    @TypeConverter fun toTaskStatus(v: String): TaskStatus = TaskStatus.valueOf(v)

    @TypeConverter fun fromTaskSource(v: TaskSource): String = v.name
    @TypeConverter fun toTaskSource(v: String): TaskSource = TaskSource.valueOf(v)

    @TypeConverter fun fromDataMode(v: DataMode): String = v.name
    @TypeConverter fun toDataMode(v: String): DataMode = DataMode.valueOf(v)

    @TypeConverter fun fromDeviceProtocol(v: DeviceProtocol): String = v.name
    @TypeConverter fun toDeviceProtocol(v: String): DeviceProtocol = DeviceProtocol.valueOf(v)
}

@Database(
    entities = [TaskEntity::class, CollectionRecordEntity::class, SavedDeviceEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun recordDao(): RecordDao
    abstract fun deviceDao(): DeviceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "kinetix_collect.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
