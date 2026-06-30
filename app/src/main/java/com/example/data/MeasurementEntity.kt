package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cotton_measurements")
data class MeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val timestamp: Long,
    val nitrogen: Double,
    val phosphorus: Double,
    val potassium: Double,
    val reflectanceString: String // Comma-separated list of reflectance values
) {
    fun getReflectanceList(): List<Double> {
        return if (reflectanceString.isBlank()) {
            emptyList()
        } else {
            reflectanceString.split(",").mapNotNull { it.toDoubleOrNull() }
        }
    }

    companion object {
        fun createReflectanceString(list: List<Double>): String {
            return list.joinToString(",")
        }
    }
}
