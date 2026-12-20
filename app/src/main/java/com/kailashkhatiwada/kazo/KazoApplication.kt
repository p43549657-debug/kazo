package com.kailashkhatiwada.kazo

import android.app.Application
import androidx.room.Room
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.kailashkhatiwada.kazo.data.account.YouTubeAccountSession
import com.kailashkhatiwada.kazo.data.db.AppDatabase
import com.kailashkhatiwada.kazo.data.local.SettingsDataStore
import com.kailashkhatiwada.kazo.data.repository.MusicRepository

import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.first

class KazoApplication : Application(), ImageLoaderFactory {
    lateinit var database: AppDatabase
    lateinit var container: AppContainer

    val settingsDataStore by lazy { SettingsDataStore(this) }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(250L * 1024 * 1024) // 250 MB ceiling for artwork
                    .build()
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        CrashCatcher.install(this)
        instance = this
        database = try {
            Room.databaseBuilder(
                applicationContext,
                AppDatabase::class.java,
                "kazo-db"
            )
            .addMigrations(
                AppDatabase.MIGRATION_10_11,
                AppDatabase.MIGRATION_11_12,
                AppDatabase.MIGRATION_12_13,
                AppDatabase.MIGRATION_13_14,
                AppDatabase.MIGRATION_14_15,
                AppDatabase.MIGRATION_15_16
            )
            .fallbackToDestructiveMigration()
            .build()
        } catch (e: Exception) {
            android.util.Log.e("KazoApp", "Database creation failed, using destructive fallback", e)
            Room.databaseBuilder(
                applicationContext,
                AppDatabase::class.java,
                "kazo-db"
            )
            .fallbackToDestructiveMigration()
            .build()
        }
        container = AppContainer(database, applicationContext)

        // Pre-initialize hardware locale synchronously so first network calls carry detected region
        try {
            com.kailashkhatiwada.kazo.data.region.RegionManager.applyLocale(
                com.kailashkhatiwada.kazo.data.region.RegionManager.detectHardwareCountry(this),
                com.kailashkhatiwada.kazo.data.region.RegionManager.detectSystemLanguage()
            )
        } catch (e: Exception) {
            android.util.Log.e("KazoApp", "Early RegionManager init failed", e)
        }

        bluetoothDeviceManager = com.kailashkhatiwada.kazo.data.local.BluetoothDeviceManager(applicationContext)

        MainScope().launch(Dispatchers.IO) {
            try {
                com.kailashkhatiwada.kazo.data.region.RegionManager.init(this@KazoApplication, settingsDataStore)
            } catch (e: Exception) {
                android.util.Log.e("KazoApp", "RegionManager settings init failed", e)
            }
            try {
                bluetoothDeviceManager.start()
            } catch (e: Exception) {
                android.util.Log.e("KazoApp", "Bluetooth device manager start failed", e)
            }
            try {
                com.kailashkhatiwada.kazo.service.YouTubeMusicExtractor.getInstance()
            } catch (e: Exception) {
                android.util.Log.e("KazoApp", "NewPipe extractor init failed", e)
            }
            try {
                YouTubeAccountSession.ensureBootstrapped(SettingsDataStore(applicationContext))
            } catch (e: Exception) {
                android.util.Log.e("KazoApp", "YouTube account bootstrap failed", e)
            }
            try {
                val settings = settingsDataStore
                val hifiUrl = settings.hifiApiUrl.first()
                if (!hifiUrl.isNullOrBlank()) {
                    com.kailashkhatiwada.kazo.player.flac.HifiApiClient.customInstanceUrl = hifiUrl
                }
                if (!settings.kazoUserEmail.first().isNullOrBlank()) {
                    com.kailashkhatiwada.kazo.data.account.KazoDriveSyncWorker.triggerImmediate(applicationContext)
                }
            } catch (e: Exception) {
                android.util.Log.e("KazoApp", "HifiApi bootstrap failed", e)
            }
        }
    }

    companion object {
        lateinit var instance: KazoApplication
            private set
    }

    lateinit var bluetoothDeviceManager: com.kailashkhatiwada.kazo.data.local.BluetoothDeviceManager
        private set
}

// Simple manual DI container
class AppContainer(private val database: AppDatabase, private val context: android.content.Context) {
    val musicRepository by lazy {
        MusicRepository(database, context)
    }
}
