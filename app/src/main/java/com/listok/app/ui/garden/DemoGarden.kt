package com.listok.app.ui.garden

import androidx.compose.ui.graphics.Color
import com.listok.app.R
import java.time.LocalDate

/** Временные демо-данные, пока не подключены Room и реальные фотографии. */
object DemoGarden {

    val plants: List<PlantUi> = run {
        val today = LocalDate.now()
        listOf(
            PlantUi(
                id = "monstera",
                name = "Монстера",
                species = "Monstera deliciosa",
                photoRes = R.drawable.plant_monstera,
                placeholderColors = listOf(Color(0xFF24351D), Color(0xFF111A0F)),
                intervalDays = 7,
                reminderHour = 12,
                reminderMinute = 0,
                nextWatering = today.minusDays(2),
                lastWatered = today.minusDays(9),
            ),
            PlantUi(
                id = "monstera_adansonii",
                name = "Монстера Адансона",
                species = "Monstera adansonii",
                photoRes = R.drawable.plant_monstera_adansonii,
                placeholderColors = listOf(Color(0xFF2A3A24), Color(0xFF141D12)),
                intervalDays = 7,
                reminderHour = 12,
                reminderMinute = 0,
                nextWatering = today,
                lastWatered = today.minusDays(7),
            ),
            PlantUi(
                id = "monstera_albo",
                name = "Монстера Албо",
                species = "Monstera variegata",
                photoRes = R.drawable.plant_monstera_albo,
                placeholderColors = listOf(Color(0xFF2C3322), Color(0xFF151A11)),
                intervalDays = 5,
                reminderHour = 12,
                reminderMinute = 0,
                nextWatering = today.plusDays(3),
                lastWatered = today.minusDays(2),
            ),
            PlantUi(
                id = "sansevieria",
                name = "Сансевиерия",
                species = "Sansevieria trifasciata",
                photoRes = R.drawable.plant_sansevieria,
                placeholderColors = listOf(Color(0xFF22301F), Color(0xFF10170E)),
                intervalDays = 10,
                reminderHour = 12,
                reminderMinute = 0,
                nextWatering = today.plusDays(5),
                lastWatered = today.minusDays(5),
            ),
            PlantUi(
                id = "ficus",
                name = "Фикус",
                species = "Ficus microcarpa",
                photoRes = R.drawable.plant_ficus,
                placeholderColors = listOf(Color(0xFF26331F), Color(0xFF121A0F)),
                intervalDays = 14,
                reminderHour = 12,
                reminderMinute = 0,
                nextWatering = today.plusDays(9),
                lastWatered = today.minusDays(5),
            ),
        )
    }
}
