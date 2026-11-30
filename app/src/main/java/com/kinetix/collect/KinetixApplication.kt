package com.kinetix.collect

import android.app.Application
import com.kinetix.collect.data.local.AppDatabase
import com.kinetix.collect.data.local.OperatorPreferences
import com.kinetix.collect.data.repository.CollectRepository
import com.kinetix.collect.hardware.BleDeviceManager

class KinetixApplication : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val operatorPreferences: OperatorPreferences by lazy { OperatorPreferences(this) }
    val repository: CollectRepository by lazy {
        CollectRepository(
            taskDao = database.taskDao(),
            recordDao = database.recordDao(),
            deviceDao = database.deviceDao()
        )
    }
    val bleDeviceManager: BleDeviceManager by lazy { BleDeviceManager(this) }
}
