package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.WidgetAccent
import com.example.model.WidgetSize
import com.example.model.WidgetSurfaceTheme
import com.example.model.WidgetType

@Entity(tableName = "saved_widgets")
data class SavedWidgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val customTitle: String,
    val widgetType: String,
    val widgetSize: String,
    val surfaceTheme: String,
    val accentColor: String,
    val cornerRadiusDp: Int = 24,
    val surfaceOpacityPercent: Int = 85,
    val thumbnailUrl: String,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun resolvedType(): WidgetType =
        runCatching { WidgetType.valueOf(widgetType) }.getOrDefault(WidgetType.MUSIC_GLASS)

    fun resolvedSize(): WidgetSize =
        runCatching { WidgetSize.valueOf(widgetSize) }.getOrDefault(WidgetSize.SIZE_4X2)

    fun resolvedSurfaceTheme(): WidgetSurfaceTheme =
        runCatching { WidgetSurfaceTheme.valueOf(surfaceTheme) }.getOrDefault(WidgetSurfaceTheme.LIGHT)

    fun resolvedAccent(): WidgetAccent =
        runCatching { WidgetAccent.valueOf(accentColor) }.getOrDefault(WidgetAccent.EMERALD)
}
