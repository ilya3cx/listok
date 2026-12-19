package com.listok.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Растение в локальной базе. Даты храним как epochDay — так проще считать календарные дни. */
@Entity(tableName = "plants")
data class PlantEntity(
    @PrimaryKey val id: String,
    val name: String,
    val species: String?,
    val location: String?,
    val note: String?,
    val photoPath: String?,
    val intervalDays: Int,
    val reminderHour: Int,
    val reminderMinute: Int,
    val nextWateringEpochDay: Long,
    val lastWateredEpochDay: Long?,
    val remindersEnabled: Boolean,
    val archived: Boolean = false,
    /** Растение отправлено в продажу; хранится отдельно от архива. */
    val sold: Boolean = false,
    /** Стоимость, указанная при отправке в продажу. */
    val salePrice: String? = null,
    /** Когда растение отправили в продажу (epoch millis). */
    val soldAt: Long? = null,
    val createdAt: Long,
)

/** Событие истории. Пока используются типы из [EventType]. */
@Entity(
    tableName = "events",
    foreignKeys = [
        ForeignKey(
            entity = PlantEntity::class,
            parentColumns = ["id"],
            childColumns = ["plantId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("plantId")],
)
data class WateringEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val plantId: String,
    val type: String,
    val timestamp: Long,
    val note: String? = null,
    /** Расписание до полива — нужно, чтобы отменить полив даже после перезапуска. */
    val previousLastWateredEpochDay: Long? = null,
    val previousNextWateringEpochDay: Long? = null,
)

object EventType {
    const val WATERED = "watered"
    const val ADDED = "added"
    const val NOTE = "note"
    const val SCHEDULE = "schedule"
    const val ARCHIVED = "archived"
    const val SOLD = "sold"
    const val POSTPONED = "postponed"
    const val RESTORED = "restored"
}

/** Строка истории вместе с именем растения (LEFT JOIN на plants). */
data class EventWithPlant(
    val id: Long,
    val plantId: String,
    val type: String,
    val timestamp: Long,
    val note: String?,
    val plantName: String?,
    val photoPath: String?,
)
