package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "floating_apps")
data class FloatingAppEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val isFavorite: Boolean = false,
    val bubbleEnabled: Boolean = true,
    val bubbleXFraction: Float = 0.92f,
    val bubbleYFraction: Float = 0.30f,
    val windowLeft: Int = 0,
    val windowTop: Int = 0,
    val windowRight: Int = 0,
    val windowBottom: Int = 0,
    val hasSavedBounds: Boolean = false,
    val compatibilityCode: String = "UNKNOWN",
    val lastLaunchedAt: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
)
