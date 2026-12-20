package com.garajsaya.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.garajsaya.app.data.FuelRecord
import com.garajsaya.app.data.MaintenanceCategory
import com.garajsaya.app.data.MaintenanceRecord
import com.garajsaya.app.data.Reminder
import com.garajsaya.app.data.Vehicle
import com.garajsaya.app.data.VehicleType
import com.garajsaya.app.util.Dates
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
class AppTourTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Before fun seed(): Unit = runBlocking {
        com.garajsaya.app.util.I18n.set(ApplicationProvider.getApplicationContext(), com.garajsaya.app.util.Lang.MS)
        val app = ApplicationProvider.getApplicationContext<GarajApp>()
        val repo = app.repository
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.garajsaya.app.data.AppDatabase.get(app).clearAllTables() }
        val t = Dates.today()
        val myvi = repo.saveVehicle(Vehicle(name = "Myvi Saya", plateNumber = "VKA 2345", brand = "Perodua", model = "Myvi 1.5 AV",
            year = 2021, color = "Merah", mileage = 48210, roadTaxExpiry = t + 12, insuranceExpiry = t + 12,
            insuranceCompany = "Takaful", nextServiceDate = t + 40, nextServiceMileage = 50000, accent = 1))
        val city = repo.saveVehicle(Vehicle(name = "City Isteri", plateNumber = "WXY 8812", brand = "Honda", model = "City V",
            year = 2019, type = VehicleType.CAR.name, color = "Putih", mileage = 91500, roadTaxExpiry = t - 3, insuranceExpiry = t + 200, accent = 8))
        repo.saveVehicle(Vehicle(name = "Y15ZR", plateNumber = "JRT 77", brand = "Yamaha", model = "Y15ZR",
            type = VehicleType.MOTORCYCLE.name, mileage = 22040, roadTaxExpiry = t + 150, insuranceExpiry = t + 150, accent = 2))
        listOf(
            MaintenanceRecord(vehicleId = myvi, date = t - 5, category = MaintenanceCategory.SERVICE.name, title = "Servis 40,000 km", mileage = 48000, cost = 285.0, workshop = "Perodua Service Centre"),
            MaintenanceRecord(vehicleId = myvi, date = t - 70, category = MaintenanceCategory.TYRE.name, title = "Tukar 4 tayar", mileage = 45500, cost = 760.0, workshop = "Kedai Tayar Ah Seng"),
            MaintenanceRecord(vehicleId = city, date = t - 20, category = MaintenanceCategory.BATTERY.name, title = "Bateri baru", mileage = 91200, cost = 230.0),
            MaintenanceRecord(vehicleId = city, date = t - 100, category = MaintenanceCategory.AIRCOND.name, title = "Servis aircond", cost = 180.0),
            MaintenanceRecord(vehicleId = myvi, date = t - 150, category = MaintenanceCategory.BRAKE.name, title = "Pad brek depan", cost = 150.0),
        ).forEach { repo.saveMaintenance(it) }
        listOf(
            FuelRecord(vehicleId = myvi, date = t - 30, liters = 30.0, cost = 61.5, mileage = 47500),
            FuelRecord(vehicleId = myvi, date = t - 15, liters = 32.0, cost = 65.6, mileage = 47900),
            FuelRecord(vehicleId = myvi, date = t - 2, liters = 25.0, cost = 51.25, mileage = 48210),
        ).forEach { repo.saveFuel(it) }
        repo.saveReminder(Reminder(vehicleId = city, title = "Pemeriksaan Puspakom", date = t + 25))
    }

    private fun waitFor(text: String) = rule.waitUntil(10_000) {
        rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("../screenshots/$name.png")
    }

    /** Writes a real Android backup so the iPhone web app can be tested against it. */
    @Test fun exportSampleForWeb(): Unit = runBlocking {
        val (json, _) = com.garajsaya.app.data.Backup.export(com.garajsaya.app.data.AppDatabase.get(ApplicationProvider.getApplicationContext()))
        java.io.File("build/android-backup.json").writeText(json)
    }

    @Test fun tour() {
        waitFor("Perlu Perhatian")
        shot("01_utama")

        rule.onNodeWithTag("tab_vehicles").performClick()
        waitFor("3 kenderaan berdaftar")
        shot("02_kenderaan")

        rule.onNodeWithText("Myvi Saya").performClick()
        waitFor("Servis Seterusnya")
        shot("03_butiran")

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor("3 kenderaan berdaftar")
        rule.onNodeWithText("Tambah", useUnmergedTree = true).performClick()
        waitFor("Maklumat Asas")
        shot("04_tambah_kenderaan")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

        rule.onNodeWithTag("tab_records").performClick()
        waitFor("Sejarah servis & isian minyak")
        shot("05_rekod")

        rule.onNodeWithTag("tab_stats").performClick()
        waitFor("Mengikut Kategori")
        shot("06_statistik")

        rule.onNodeWithTag("tab_dashboard").performClick()
        waitFor("Perlu Perhatian")
        rule.onNodeWithText("Servis").performClick()
        waitFor("Kategori")
        shot("07_rekod_servis")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

        waitFor("Sandarkan data anda")
        rule.onNodeWithText("Sandarkan data anda").performClick()
        waitFor("Sandaran terakhir")
        shot("08_tetapan")

        // Switch to English from Settings and check screens update live
        rule.onNodeWithText("English", useUnmergedTree = true).performClick()
        waitFor("Settings")
        shot("09_settings_en")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor("Needs Attention")
        shot("10_home_en")
        rule.onNodeWithTag("tab_vehicles").performClick()
        waitFor("3 registered vehicles")
        rule.onNodeWithText("Myvi Saya").performClick()
        waitFor("Next Service")
        shot("11_detail_en")
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithTag("tab_stats").performClick()
        waitFor("By Category")
        shot("12_stats_en")

        // and back to Malay
        com.garajsaya.app.util.I18n.set(rule.activity, com.garajsaya.app.util.Lang.MS)
        waitFor("Mengikut Kategori")
    }
}
