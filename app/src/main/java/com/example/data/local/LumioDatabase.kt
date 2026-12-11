package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.LumioImageUrls
import com.example.model.WidgetAccent
import com.example.model.WidgetSize
import com.example.model.WidgetSurfaceTheme
import com.example.model.WidgetType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(entities = [SavedWidgetEntity::class], version = 1, exportSchema = false)
abstract class LumioDatabase : RoomDatabase() {
    abstract fun widgetDao(): WidgetDao

    companion object {
        @Volatile
        private var INSTANCE: LumioDatabase? = null

        fun getInstance(context: Context): LumioDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): LumioDatabase {
            return Room.databaseBuilder(
                appContext,
                LumioDatabase::class.java,
                "lumio_widgets.db",
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialWidgets(getInstance(appContext).widgetDao())
                        }
                    }
                })
                .build()
        }

        private suspend fun seedInitialWidgets(dao: WidgetDao) {
            val now = System.currentTimeMillis()
            val seeds = listOf(
                SavedWidgetEntity(
                    customTitle = "Music Compact",
                    widgetType = WidgetType.MUSIC_GLASS.name,
                    widgetSize = WidgetSize.SIZE_2X2.name,
                    surfaceTheme = WidgetSurfaceTheme.DARK.name,
                    accentColor = WidgetAccent.EMERALD.name,
                    cornerRadiusDp = 24,
                    surfaceOpacityPercent = 90,
                    thumbnailUrl = LumioImageUrls.ALBUM_MIDNIGHT_GLASS,
                    updatedAt = now + 4000,
                ),
                SavedWidgetEntity(
                    customTitle = "Seoul Weather",
                    widgetType = WidgetType.WEATHER_PREMIUM.name,
                    widgetSize = WidgetSize.SIZE_4X4.name,
                    surfaceTheme = WidgetSurfaceTheme.TONAL.name,
                    accentColor = WidgetAccent.EMERALD.name,
                    cornerRadiusDp = 24,
                    surfaceOpacityPercent = 95,
                    thumbnailUrl = LumioImageUrls.WEATHER_SEOUL_SKY,
                    updatedAt = now + 3000,
                ),
                SavedWidgetEntity(
                    customTitle = "Kyoto Trip",
                    widgetType = WidgetType.COUNTDOWN.name,
                    widgetSize = WidgetSize.SIZE_2X2.name,
                    surfaceTheme = WidgetSurfaceTheme.LIGHT.name,
                    accentColor = WidgetAccent.AMBER.name,
                    cornerRadiusDp = 24,
                    surfaceOpacityPercent = 100,
                    thumbnailUrl = LumioImageUrls.TRAVEL_KYOTO_AUTUMN,
                    updatedAt = now + 2000,
                ),
                SavedWidgetEntity(
                    customTitle = "Buds3 Pro",
                    widgetType = WidgetType.BATTERY.name,
                    widgetSize = WidgetSize.SIZE_4X2.name,
                    surfaceTheme = WidgetSurfaceTheme.GLASS.name,
                    accentColor = WidgetAccent.INDIGO.name,
                    cornerRadiusDp = 24,
                    surfaceOpacityPercent = 85,
                    thumbnailUrl = LumioImageUrls.DEVICE_BUDS_STUDIO,
                    updatedAt = now + 1000,
                ),
            )
            seeds.forEach { dao.insert(it) }
        }
    }
}
