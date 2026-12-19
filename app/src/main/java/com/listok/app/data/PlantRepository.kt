package com.listok.app.data

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.room.withTransaction
import com.listok.app.notification.NotificationHelper
import com.listok.app.notification.ReminderScheduler
import com.listok.app.ui.garden.PlantUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Тип события истории. */
enum class HistoryType { WATERED, ADDED, NOTE, SCHEDULE, ARCHIVED, SOLD, POSTPONED, RESTORED, UNKNOWN }

data class HistoryEntry(
    val id: Long,
    val plantId: String,
    val plantName: String,
    val type: HistoryType,
    val timestamp: Long,
    val note: String?,
    val photoPath: String? = null,
) {
    val moment: Instant get() = Instant.ofEpochMilli(timestamp)
}

/**
 * Единая точка работы с сохранёнными растениями и историей.
 * UI получает Flow, а все изменения проходят через этот класс.
 */
class PlantRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db = ListokDatabase.get(appContext)
    private val plantDao = db.plants()
    private val eventDao = db.events()
    private val scheduler = ReminderScheduler(appContext)

    /** Порядок добавления: карточки не перескакивают при поливе. */
    val plants: Flow<List<PlantUi>> = plantDao.observePlants().map { entities ->
        entities.map { it.toUi() }
    }

    val history: Flow<List<HistoryEntry>> = eventDao.observeRecent().map { events ->
        events.map { it.toHistoryEntry() }
    }

    /** Архивные растения: напоминания выключены, история сохранена. */
    val archivedPlants: Flow<List<PlantUi>> = plantDao.observeArchived().map { entities ->
        entities.map { it.toUi() }
    }

    /** Растения, отправленные в продажу, со стоимостью. */
    val soldPlants: Flow<List<PlantUi>> = plantDao.observeSold().map { entities ->
        entities.map { it.toUi() }
    }

    /** История одного растения для страницы растения. */
    fun historyForPlant(plantId: String): Flow<List<HistoryEntry>> =
        eventDao.observeForPlant(plantId).map { events -> events.map { it.toHistoryEntry() } }

    suspend fun addPlant(plant: PlantUi) {
        val now = System.currentTimeMillis()
        val entity = plant.toEntity(photoPath = plant.photoPath, createdAt = now)
        db.withTransaction {
            plantDao.upsert(entity)
            eventDao.insert(
                WateringEventEntity(
                    plantId = plant.id,
                    type = EventType.ADDED,
                    timestamp = now,
                ),
            )
            plant.lastWatered?.let { last ->
                eventDao.insert(
                    WateringEventEntity(
                        plantId = plant.id,
                        type = EventType.WATERED,
                        timestamp = last.toMillis(plant.reminderHour, plant.reminderMinute),
                    ),
                )
            }
        }
        scheduler.schedule(entity)
    }

    /** Добавляет растение сразу в продажи: без сада и без напоминаний. */
    suspend fun addSoldPlant(plant: PlantUi) {
        val now = System.currentTimeMillis()
        val soldAt = plant.soldAt ?: now
        val price = plant.salePrice?.trim()?.ifBlank { null }
        val entity = plant.toEntity(photoPath = plant.photoPath, createdAt = now).copy(
            archived = false,
            sold = true,
            salePrice = price,
            soldAt = soldAt,
        )
        db.withTransaction {
            plantDao.upsert(entity)
            eventDao.insert(
                WateringEventEntity(
                    plantId = entity.id,
                    type = EventType.ADDED,
                    timestamp = soldAt,
                ),
            )
            eventDao.insert(
                WateringEventEntity(
                    plantId = entity.id,
                    type = EventType.SOLD,
                    timestamp = soldAt,
                    note = price,
                ),
            )
        }
    }

    /** Сохраняет изменения карточки, не трогая дату добавления и историю. */
    suspend fun updatePlant(plant: PlantUi) {
        val existing = plantDao.byId(plant.id) ?: return
        val entity = existing.copy(
            name = plant.name,
            species = plant.species,
            location = plant.location,
            note = plant.note,
            photoPath = plant.photoPath,
            intervalDays = plant.intervalDays,
            reminderHour = plant.reminderHour,
            reminderMinute = plant.reminderMinute,
            nextWateringEpochDay = plant.nextWatering.toEpochDay(),
            lastWateredEpochDay = plant.lastWatered?.toEpochDay(),
            remindersEnabled = plant.remindersEnabled,
        )
        plantDao.upsert(entity)
        scheduler.schedule(entity)
        NotificationHelper.refresh(appContext)
    }

    /** Убирает растение из сада, не удаляя историю и фотографию. */
    suspend fun archivePlant(plantId: String) {
        val archived = db.withTransaction {
            val entity = plantDao.byId(plantId) ?: return@withTransaction false
            if (entity.archived && !entity.sold) return@withTransaction false
            val now = System.currentTimeMillis()
            plantDao.upsert(
                entity.copy(
                    archived = true,
                    sold = false,
                    salePrice = null,
                    soldAt = null,
                ),
            )
            eventDao.insert(
                WateringEventEntity(
                    plantId = plantId,
                    type = EventType.ARCHIVED,
                    timestamp = now,
                ),
            )
            true
        }
        if (archived) {
            scheduler.cancel(plantId)
            NotificationHelper.refresh(appContext)
        }
    }

    /** Отправляет растение в продажу с указанной стоимостью и выключает напоминания. */
    suspend fun sellPlant(
        plantId: String,
        price: String,
        soldAt: Long = System.currentTimeMillis(),
    ) {
        val trimmedPrice = price.trim()
        val sold = db.withTransaction {
            val entity = plantDao.byId(plantId) ?: return@withTransaction false
            plantDao.upsert(
                entity.copy(
                    sold = true,
                    archived = false,
                    salePrice = trimmedPrice,
                    soldAt = soldAt,
                ),
            )
            eventDao.insert(
                WateringEventEntity(
                    plantId = plantId,
                    type = EventType.SOLD,
                    timestamp = soldAt,
                    note = trimmedPrice,
                ),
            )
            true
        }
        if (sold) {
            scheduler.cancel(plantId)
            NotificationHelper.refresh(appContext)
        }
    }

    /** Возвращает растение из архива или продажи и снова ставит напоминания. */
    suspend fun restorePlant(plantId: String) {
        val restored = db.withTransaction {
            val entity = plantDao.byId(plantId) ?: return@withTransaction null
            val updated = entity.copy(
                archived = false,
                sold = false,
                salePrice = null,
                soldAt = null,
            )
            plantDao.upsert(updated)
            if (entity.archived || entity.sold) {
                eventDao.insert(
                    WateringEventEntity(
                        plantId = plantId,
                        type = EventType.RESTORED,
                        timestamp = System.currentTimeMillis(),
                    ),
                )
            }
            updated
        }
        if (restored != null) {
            scheduler.schedule(restored)
            NotificationHelper.refresh(appContext)
        }
    }

    /** Полностью удаляет растение: события уходят каскадом, фото — с диска. */
    suspend fun deletePlant(plantId: String) {
        val entity = plantDao.byId(plantId) ?: return
        plantDao.delete(plantId)
        scheduler.cancel(plantId)
        NotificationHelper.refresh(appContext)

        entity.photoPath?.let { path ->
            val file = File(path)
            if (file.absolutePath.startsWith(appContext.filesDir.absolutePath)) {
                runCatching { file.delete() }
            }
        }
    }

    /**
     * Откладывает полив на указанное число дней. Если растение уже просрочено,
     * отсчёт идёт от сегодняшнего дня, иначе — от запланированной даты.
     * Напоминание переносится на новую дату, а после полива обычный интервал
     * продолжает действовать от фактического дня полива.
     */
    suspend fun postponePlants(
        plantIds: Collection<String>,
        days: Int,
    ): Map<String, LocalDate> {
        if (days !in 1..365) return emptyMap()
        val today = LocalDate.now()
        val now = System.currentTimeMillis()
        val shifted = mutableMapOf<String, LocalDate>()

        db.withTransaction {
            plantIds.distinct().forEach { plantId ->
                val entity = plantDao.byId(plantId) ?: return@forEach
                if (!entity.remindersEnabled || entity.archived || entity.sold) return@forEach
                val planned = LocalDate.ofEpochDay(entity.nextWateringEpochDay)
                val base = if (planned.isBefore(today)) today else planned
                val target = base.plusDays(days.toLong())
                plantDao.upsert(entity.copy(nextWateringEpochDay = target.toEpochDay()))
                eventDao.insert(
                    WateringEventEntity(
                        plantId = plantId,
                        type = EventType.POSTPONED,
                        timestamp = now,
                        note = target.toEpochDay().toString(),
                    ),
                )
                shifted[plantId] = target
            }
        }

        if (shifted.isNotEmpty()) {
            NotificationHelper.clearSnooze(appContext, shifted.keys)
            shifted.keys.forEach { plantId ->
                plantDao.byId(plantId)?.let(scheduler::schedule)
            }
            NotificationHelper.refresh(appContext)
        }
        return shifted
    }

    /**
     * Отмечает полив: пишет событие в историю и сдвигает следующий полив
     * на полный интервал от сегодняшнего дня. В событии сохраняется прежнее
     * расписание, чтобы полив можно было отменить даже после перезапуска.
     */
    suspend fun water(plantId: String): Boolean {
        val watered = db.withTransaction {
            val entity = plantDao.byId(plantId) ?: return@withTransaction false
            val today = LocalDate.now()
            val next = today.plusDays(entity.intervalDays.toLong())

            eventDao.insert(
                WateringEventEntity(
                    plantId = entity.id,
                    type = EventType.WATERED,
                    timestamp = System.currentTimeMillis(),
                    previousLastWateredEpochDay = entity.lastWateredEpochDay,
                    previousNextWateringEpochDay = entity.nextWateringEpochDay,
                ),
            )

            plantDao.upsert(
                entity.copy(
                    lastWateredEpochDay = today.toEpochDay(),
                    nextWateringEpochDay = next.toEpochDay(),
                ),
            )
            true
        }

        if (watered) {
            plantDao.byId(plantId)?.let(scheduler::schedule)
            NotificationHelper.refresh(appContext)
        }
        return watered
    }

    /**
     * Можно ли отменить последний полив: для него сохранён снимок расписания,
     * а более поздних событий (например, переноса полива) нет.
     */
    suspend fun canUndoWatering(plantId: String): Boolean {
        val latest = eventDao.latestForPlant(plantId) ?: return false
        return latest.type == EventType.WATERED &&
            latest.previousNextWateringEpochDay != null
    }

    /**
     * Отменяет последний полив: возвращает прежнее расписание и удаляет
     * событие WATERED, чтобы история не врала.
     */
    suspend fun undoLastWatering(plantId: String): Boolean {
        val undone = db.withTransaction {
            val entity = plantDao.byId(plantId) ?: return@withTransaction false
            val event = eventDao.latestForPlant(plantId)
                ?.takeIf { it.type == EventType.WATERED }
                ?: return@withTransaction false
            val previousNext = event.previousNextWateringEpochDay
                ?: return@withTransaction false

            plantDao.upsert(
                entity.copy(
                    lastWateredEpochDay = event.previousLastWateredEpochDay,
                    nextWateringEpochDay = previousNext,
                ),
            )
            eventDao.delete(event.id)
            true
        }

        if (undone) {
            plantDao.byId(plantId)?.let(scheduler::schedule)
            NotificationHelper.refresh(appContext)
        }
        return undone
    }

    /**
     * Сохраняет весь сад (растения, историю и фотографии) в ZIP-архив.
     * Возвращает количество сохранённых растений.
     */
    suspend fun writeBackup(output: OutputStream): Int = withContext(Dispatchers.IO) {
        val plants = plantDao.all()
        val events = eventDao.all()
        val photoEntries = mutableMapOf<String, String>()

        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            plants.mapNotNull { it.photoPath }.distinct().forEachIndexed { index, path ->
                val file = File(path)
                if (!file.isFile) return@forEachIndexed
                val entryName = "photos/$index-${file.name}"
                zip.putNextEntry(ZipEntry(entryName))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
                photoEntries[path] = entryName
            }

            val root = JSONObject().apply {
                put("format", BACKUP_FORMAT)
                put("version", BACKUP_VERSION)
                put("createdAt", System.currentTimeMillis())

                put("plants", JSONArray().apply {
                    plants.forEach { plant ->
                        put(JSONObject().apply {
                            put("id", plant.id)
                            put("name", plant.name)
                            put("species", plant.species ?: JSONObject.NULL)
                            put("location", plant.location ?: JSONObject.NULL)
                            put("note", plant.note ?: JSONObject.NULL)
                            put("photo", plant.photoPath?.let { photoEntries[it] } ?: JSONObject.NULL)
                            put("intervalDays", plant.intervalDays)
                            put("reminderHour", plant.reminderHour)
                            put("reminderMinute", plant.reminderMinute)
                            put("nextWateringEpochDay", plant.nextWateringEpochDay)
                            put("lastWateredEpochDay", plant.lastWateredEpochDay ?: JSONObject.NULL)
                            put("remindersEnabled", plant.remindersEnabled)
                            put("archived", plant.archived)
                            put("sold", plant.sold)
                            put("salePrice", plant.salePrice ?: JSONObject.NULL)
                            put("soldAt", plant.soldAt ?: JSONObject.NULL)
                            put("createdAt", plant.createdAt)
                        })
                    }
                })

                put("events", JSONArray().apply {
                    events.forEach { event ->
                        put(JSONObject().apply {
                            put("id", event.id)
                            put("plantId", event.plantId)
                            put("type", event.type)
                            put("timestamp", event.timestamp)
                            put("note", event.note ?: JSONObject.NULL)
                            put(
                                "previousLastWateredEpochDay",
                                event.previousLastWateredEpochDay ?: JSONObject.NULL,
                            )
                            put(
                                "previousNextWateringEpochDay",
                                event.previousNextWateringEpochDay ?: JSONObject.NULL,
                            )
                        })
                    }
                })
            }

            zip.putNextEntry(ZipEntry(BACKUP_JSON))
            zip.write(root.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }

        plants.size
    }

    /**
     * Заменяет текущий сад данными из ZIP-архива. Возвращает количество
     * восстановленных растений. При ошибке старые данные не трогаются.
     */
    suspend fun restoreBackup(input: InputStream): Int = withContext(Dispatchers.IO) {
        val tempDir = File(appContext.cacheDir, "listok-restore-${System.currentTimeMillis()}")
            .apply { mkdirs() }
        val createdPhotos = mutableListOf<File>()

        try {
            val photoFiles = mutableMapOf<String, File>()
            var json: String? = null

            ZipInputStream(BufferedInputStream(input)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (!entry.isDirectory) {
                        when {
                            entry.name == BACKUP_JSON ->
                                json = zip.readBytes().toString(Charsets.UTF_8)

                            entry.name.startsWith("photos/") -> {
                                val target = File(tempDir, entry.name.removePrefix("photos/"))
                                target.parentFile?.mkdirs()
                                target.outputStream().use { zip.copyTo(it) }
                                photoFiles[entry.name] = target
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }

            val root = JSONObject(json ?: throw IllegalArgumentException("В копии нет данных"))
            require(root.optString("format") == BACKUP_FORMAT) { "Это не копия «Листка»" }
            require(root.optInt("version", 0) <= BACKUP_VERSION) {
                "Копия создана более новой версией приложения"
            }

            val plantsJson = root.getJSONArray("plants")
            val plants = buildList {
                for (i in 0 until plantsJson.length()) {
                    val o = plantsJson.getJSONObject(i)
                    add(
                        PlantEntity(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            species = o.stringOrNull("species"),
                            location = o.stringOrNull("location"),
                            note = o.stringOrNull("note"),
                            photoPath = o.stringOrNull("photo"),
                            intervalDays = o.getInt("intervalDays"),
                            reminderHour = o.getInt("reminderHour"),
                            reminderMinute = o.getInt("reminderMinute"),
                            nextWateringEpochDay = o.getLong("nextWateringEpochDay"),
                            lastWateredEpochDay = o.longOrNull("lastWateredEpochDay"),
                            remindersEnabled = o.optBoolean("remindersEnabled", true),
                            archived = o.optBoolean("archived", false) &&
                                !o.optBoolean("sold", false),
                            sold = o.optBoolean("sold", false),
                            salePrice = o.stringOrNull("salePrice"),
                            soldAt = o.longOrNull("soldAt"),
                            createdAt = o.getLong("createdAt"),
                        ),
                    )
                }
            }

            val eventsJson = root.optJSONArray("events") ?: JSONArray()
            val events = buildList {
                for (i in 0 until eventsJson.length()) {
                    val o = eventsJson.getJSONObject(i)
                    add(
                        WateringEventEntity(
                            id = o.optLong("id", 0),
                            plantId = o.getString("plantId"),
                            type = o.getString("type"),
                            timestamp = o.getLong("timestamp"),
                            note = o.stringOrNull("note"),
                            previousLastWateredEpochDay =
                                o.longOrNull("previousLastWateredEpochDay"),
                            previousNextWateringEpochDay =
                                o.longOrNull("previousNextWateringEpochDay"),
                        ),
                    )
                }
            }

            val oldEntities = plantDao.all()
            val photosDir = File(appContext.filesDir, "plants").apply { mkdirs() }
            val restoredPlants = plants.map { plant ->
                val entry = plant.photoPath
                val source = entry?.let { photoFiles[it] }
                if (source == null) {
                    plant.copy(photoPath = null)
                } else {
                    val extension = source.extension.ifBlank { "jpg" }
                    val target = File(photosDir, "restore_${UUID.randomUUID()}.$extension")
                    source.copyTo(target, overwrite = true)
                    createdPhotos += target
                    plant.copy(photoPath = target.absolutePath)
                }
            }

            db.withTransaction {
                plantDao.deleteAll()
                eventDao.deleteAll()
                restoredPlants.forEach { plantDao.upsert(it) }
                events.forEach { eventDao.insert(it) }
            }

            oldEntities.forEach { old ->
                scheduler.cancel(old.id)
                NotificationHelper.cancelLegacy(appContext, old.id)
            }

            // Удаляем фотографии, которые не вошли в резервную копию.
            val kept = restoredPlants.mapNotNull { it.photoPath }.toSet()
            photosDir.listFiles()?.forEach { file ->
                if (file.absolutePath !in kept) runCatching { file.delete() }
            }

            rescheduleAllReminders()
            NotificationHelper.refresh(appContext)
            restoredPlants.size
        } catch (t: Throwable) {
            createdPhotos.forEach { runCatching { it.delete() } }
            throw t
        } finally {
            tempDir.deleteRecursively()
        }
    }

    /** Восстанавливает будильники после перезагрузки или обновления приложения. */
    suspend fun rescheduleAllReminders() {
        plantDao.allActive().forEach(scheduler::schedule)
    }

    private fun PlantEntity.toUi(): PlantUi = PlantUi(
        id = id,
        name = name,
        species = species,
        photoRes = null,
        photoPath = photoPath,
        location = location,
        note = note,
        placeholderColors = placeholderColors(id),
        intervalDays = intervalDays,
        reminderHour = reminderHour,
        reminderMinute = reminderMinute,
        nextWatering = LocalDate.ofEpochDay(nextWateringEpochDay),
        lastWatered = lastWateredEpochDay?.let(LocalDate::ofEpochDay),
        remindersEnabled = remindersEnabled,
        archived = archived,
        sold = sold,
        salePrice = salePrice,
        soldAt = soldAt,
    )

    private fun PlantUi.toEntity(photoPath: String?, createdAt: Long): PlantEntity =
        PlantEntity(
            id = id,
            name = name,
            species = species,
            location = location,
            note = note,
            photoPath = photoPath,
            intervalDays = intervalDays,
            reminderHour = reminderHour,
            reminderMinute = reminderMinute,
            nextWateringEpochDay = nextWatering.toEpochDay(),
            lastWateredEpochDay = lastWatered?.toEpochDay(),
            remindersEnabled = remindersEnabled,
            archived = false,
            sold = false,
            salePrice = null,
            soldAt = null,
            createdAt = createdAt,
        )

    private fun EventWithPlant.toHistoryEntry(): HistoryEntry = HistoryEntry(
        id = id,
        plantId = plantId,
        plantName = plantName ?: "Растение",
        type = when (type) {
            EventType.WATERED -> HistoryType.WATERED
            EventType.ADDED -> HistoryType.ADDED
            EventType.NOTE -> HistoryType.NOTE
            EventType.SCHEDULE -> HistoryType.SCHEDULE
            EventType.ARCHIVED -> HistoryType.ARCHIVED
            EventType.SOLD -> HistoryType.SOLD
            EventType.POSTPONED -> HistoryType.POSTPONED
            EventType.RESTORED -> HistoryType.RESTORED
            else -> HistoryType.UNKNOWN
        },
        timestamp = timestamp,
        note = note,
        photoPath = photoPath,
    )

    private fun LocalDate.toMillis(hour: Int, minute: Int): Long =
        atTime(LocalTime.of(hour, minute))
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    private companion object {
        const val BACKUP_FORMAT = "listok-backup"
        const val BACKUP_VERSION = 3
        const val BACKUP_JSON = "backup.json"

        val gradients = listOf(
            listOf(Color(0xFF24351D), Color(0xFF111A0F)),
            listOf(Color(0xFF2A3A24), Color(0xFF141D12)),
            listOf(Color(0xFF2C3322), Color(0xFF151A11)),
            listOf(Color(0xFF22301F), Color(0xFF10170E)),
            listOf(Color(0xFF26331F), Color(0xFF121A0F)),
        )

        fun placeholderColors(id: String): List<Color> =
            gradients[(id.hashCode() and 0x7fffffff) % gradients.size]
    }
}

private fun JSONObject.stringOrNull(key: String): String? =
    if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

private fun JSONObject.longOrNull(key: String): Long? =
    if (isNull(key)) null else optLong(key)
