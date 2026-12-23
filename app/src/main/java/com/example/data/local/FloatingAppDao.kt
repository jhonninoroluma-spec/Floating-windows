package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FloatingAppDao {
    @Query("SELECT * FROM floating_apps ORDER BY isFavorite DESC, appLabel COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<FloatingAppEntity>>

    @Query("SELECT * FROM floating_apps WHERE bubbleEnabled = 1 ORDER BY isFavorite DESC, addedAt ASC")
    fun observeEnabledBubbles(): Flow<List<FloatingAppEntity>>

    @Query("SELECT * FROM floating_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): FloatingAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: FloatingAppEntity)

    @Query("DELETE FROM floating_apps WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)

    @Query("UPDATE floating_apps SET isFavorite = :isFavorite WHERE packageName = :packageName")
    suspend fun updateFavorite(packageName: String, isFavorite: Boolean)

    @Query("UPDATE floating_apps SET bubbleEnabled = :enabled WHERE packageName = :packageName")
    suspend fun updateBubbleEnabled(packageName: String, enabled: Boolean)

    @Query(
        "UPDATE floating_apps SET bubbleXFraction = :xFraction, bubbleYFraction = :yFraction " +
            "WHERE packageName = :packageName"
    )
    suspend fun updateBubblePosition(packageName: String, xFraction: Float, yFraction: Float)

    @Query(
        "UPDATE floating_apps SET windowLeft = :left, windowTop = :top, windowRight = :right, " +
            "windowBottom = :bottom, hasSavedBounds = 1 WHERE packageName = :packageName"
    )
    suspend fun updateWindowBounds(
        packageName: String,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    )

    @Query("UPDATE floating_apps SET lastLaunchedAt = :timestamp WHERE packageName = :packageName")
    suspend fun updateLastLaunched(packageName: String, timestamp: Long)
}
