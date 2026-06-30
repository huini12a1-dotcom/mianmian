package com.example.data

import kotlinx.coroutines.flow.Flow

class MeasurementRepository(private val measurementDao: MeasurementDao) {
    val allMeasurements: Flow<List<MeasurementEntity>> = measurementDao.getAllMeasurements()

    suspend fun insert(measurement: MeasurementEntity) {
        measurementDao.insertMeasurement(measurement)
    }

    suspend fun delete(id: Int) {
        measurementDao.deleteMeasurement(id)
    }

    suspend fun clearAll() {
        measurementDao.clearAll()
    }
}
