package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.local.HistoryArchiveCache
import com.example.data.repository.SchoolRepository
import com.example.data.sync.FirestoreSyncEngine
import com.example.data.sync.NetworkMonitor
import com.example.scanner.ExternalScannerManager
import com.google.firebase.firestore.FirebaseFirestore

class SchoolApplication : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val archiveCache: HistoryArchiveCache by lazy { HistoryArchiveCache(this) }
    val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(this) }
    val repository: SchoolRepository by lazy {
        val firestoreDb = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
        val syncEngine = FirestoreSyncEngine(this, firestoreDb, database.schoolDao(), archiveCache)
        SchoolRepository(database.schoolDao(), syncEngine, networkMonitor)
    }
    val scannerManager: ExternalScannerManager by lazy {
        ExternalScannerManager(this, repository)
    }
}
