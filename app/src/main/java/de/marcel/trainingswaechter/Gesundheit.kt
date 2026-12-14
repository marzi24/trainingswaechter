package de.marcel.trainingswaechter

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * Brücke zu Health Connect (Android-Gesundheitsdaten).
 *
 * Health Connect bietet nur Kotlin-Funktionen an, deshalb liegt dieser kleine Teil in Kotlin.
 * Alle Funktionen hier BLOCKIEREN – nur aus einem Hintergrund-Thread aufrufen
 * (außer status, anfragen und einstellungenOeffnen).
 *
 * Die Galaxy Watch schickt ihre Daten an Samsung Health, Samsung Health gibt sie an
 * Health Connect weiter, und von dort liest diese App sie – nur lesen, nie schreiben.
 */
object Gesundheit {

    /** Alle Leserechte, die die App braucht */
    private val RECHTE: Set<String> = setOf(
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
    )

    /** 0 = verfügbar, 1 = Health Connect muss aktualisiert werden, 2 = nicht verfügbar */
    @JvmStatic
    fun status(c: Context): Int = when (HealthConnectClient.getSdkStatus(c)) {
        HealthConnectClient.SDK_AVAILABLE -> 0
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> 1
        else -> 2
    }

    /** true, wenn alle Leserechte erteilt sind (blockiert) */
    @JvmStatic
    fun hatRechte(c: Context): Boolean = try {
        runBlocking {
            HealthConnectClient.getOrCreate(c).permissionController.getGrantedPermissions().containsAll(RECHTE)
        }
    } catch (e: Exception) {
        false
    }

    /**
     * Öffnet den Dialog „Zugriff erlauben“.
     * - Ab Android 14 gehört Health Connect zu Android selbst: Die Rechte werden wie normale
     *   App-Berechtigungen angefragt, das Ergebnis kommt in onRequestPermissionsResult.
     * - Bis Android 13 übernimmt die Health-Connect-App den Dialog, das Ergebnis kommt in onActivityResult.
     */
    @JvmStatic
    fun anfragen(a: Activity, requestCode: Int) {
        if (Build.VERSION.SDK_INT >= 34) {
            a.requestPermissions(RECHTE.toTypedArray(), requestCode)
        } else {
            val vertrag = PermissionController.createRequestPermissionResultContract()
            a.startActivityForResult(vertrag.createIntent(a, RECHTE), requestCode)
        }
    }

    /** Ergebnis ab Android 14: true, wenn mindestens das Lesen von Trainings erlaubt wurde */
    @JvmStatic
    fun ergebnisBerechtigung(rechte: Array<String>, ergebnisse: IntArray): Boolean {
        val training = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
        for (i in rechte.indices) {
            if (rechte[i] == training && i < ergebnisse.size && ergebnisse[i] == PackageManager.PERMISSION_GRANTED) return true
        }
        return false
    }

    /** Öffnet die Health-Connect-Seite mit den Rechten genau dieser App (zum Erlauben von Hand). */
    @JvmStatic
    fun rechteSeiteOeffnen(a: Activity) {
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                a.startActivity(
                    Intent("android.health.connect.action.MANAGE_HEALTH_PERMISSIONS")
                        .putExtra(Intent.EXTRA_PACKAGE_NAME, a.packageName)
                )
                return
            } catch (e: Exception) {
                // weiter mit der allgemeinen Seite
            }
        }
        einstellungenOeffnen(a)
    }

    /** Wertet das Ergebnis des Dialogs aus: true, wenn mindestens das Lesen von Trainings erlaubt ist */
    @JvmStatic
    fun ergebnis(resultCode: Int, data: Intent?): Boolean {
        val erteilt = PermissionController.createRequestPermissionResultContract().parseResult(resultCode, data)
        return erteilt.contains(HealthPermission.getReadPermission(ExerciseSessionRecord::class))
    }

    @JvmStatic
    fun einstellungenOeffnen(a: Activity) {
        try {
            a.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))
        } catch (e: Exception) {
            // Health Connect nicht vorhanden
        }
    }

    /**
     * Liest alle Trainings-Sitzungen im Zeitraum (blockiert) als JSON-Liste:
     * [{id, typNr, typ, ausdauer, start, ende, km, pulsAvg, pulsMax, kcal, app}]
     */
    @JvmStatic
    fun sitzungen(c: Context, vonMs: Long, bisMs: Long): String = runBlocking {
        val client = HealthConnectClient.getOrCreate(c)
        val antwort = client.readRecords(
            ReadRecordsRequest(
                ExerciseSessionRecord::class,
                timeRangeFilter = TimeRangeFilter.between(Instant.ofEpochMilli(vonMs), Instant.ofEpochMilli(bisMs))
            )
        )
        val liste = JSONArray()
        for (s in antwort.records) {
            if (s.metadata.dataOrigin.packageName == c.packageName) continue
            val o = JSONObject()
            o.put("id", s.metadata.id)
            o.put("typNr", s.exerciseType)
            o.put("typ", typName(s.exerciseType, s.title))
            o.put("ausdauer", istAusdauer(s.exerciseType))
            o.put("start", s.startTime.toEpochMilli())
            o.put("ende", s.endTime.toEpochMilli())
            o.put("app", s.metadata.dataOrigin.packageName)
            werteEintragen(client, s.startTime, s.endTime, o)
            liste.put(o)
        }
        liste.toString()
    }

    /** Puls und Kalorien für einen Zeitraum (z. B. ein Gym-Training in der App), blockiert. */
    @JvmStatic
    fun werte(c: Context, vonMs: Long, bisMs: Long): String = runBlocking {
        val o = JSONObject()
        werteEintragen(HealthConnectClient.getOrCreate(c), Instant.ofEpochMilli(vonMs), Instant.ofEpochMilli(bisMs), o)
        o.toString()
    }

    private suspend fun werteEintragen(client: HealthConnectClient, von: Instant, bis: Instant, o: JSONObject) {
        val zeitraum = TimeRangeFilter.between(von, bis)
        // Jede Größe einzeln abfragen: fehlt ein einzelnes Recht, klappen die anderen trotzdem
        try {
            val r = client.aggregate(AggregateRequest(setOf(DistanceRecord.DISTANCE_TOTAL), zeitraum))
            r[DistanceRecord.DISTANCE_TOTAL]?.let { o.put("km", it.inMeters / 1000.0) }
        } catch (e: Exception) { }
        try {
            val r = client.aggregate(AggregateRequest(setOf(HeartRateRecord.BPM_AVG, HeartRateRecord.BPM_MAX), zeitraum))
            r[HeartRateRecord.BPM_AVG]?.let { o.put("pulsAvg", it) }
            r[HeartRateRecord.BPM_MAX]?.let { o.put("pulsMax", it) }
        } catch (e: Exception) { }
        try {
            val r = client.aggregate(AggregateRequest(setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL), zeitraum))
            r[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.let { o.put("kcal", it.inKilocalories) }
        } catch (e: Exception) { }
        if (!o.has("kcal") || o.optDouble("kcal", 0.0) <= 0.0) {
            try {
                val r = client.aggregate(AggregateRequest(setOf(TotalCaloriesBurnedRecord.ENERGY_TOTAL), zeitraum))
                r[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.let { o.put("kcal", it.inKilocalories) }
            } catch (e: Exception) { }
        }
    }

    private fun istAusdauer(typ: Int): Boolean = when (typ) {
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL,
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY,
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING,
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING,
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER,
        ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL,
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> true
        else -> false
    }

    private fun typName(typ: Int, titel: String?): String = when (typ) {
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "Laufen"
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Laufband"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Radfahren"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Ergometer"
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Gehen"
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Wandern"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL -> "Schwimmen (Becken)"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Schwimmen (Freiwasser)"
        ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> "Crosstrainer"
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> "Rudergerät"
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING -> "Krafttraining"
        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "Gewichtheben"
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
        else -> if (!titel.isNullOrBlank()) titel else "Training (Uhr)"
    }
}
