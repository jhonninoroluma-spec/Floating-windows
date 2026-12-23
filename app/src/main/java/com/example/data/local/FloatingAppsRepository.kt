package com.example.data.local

import kotlinx.coroutines.flow.Flow

class FloatingAppsRepository(private val dao: FloatingAppDao) {
    val allApps: Flow<List<FloatingAppEntity>> = dao.observeAll()
    val enabledBubbles: Flow<List<FloatingAppEntity>> = dao.observeEnabledBubbles()

    suspend fun getByPackage(packageName: String): FloatingAppEntity? =
        dao.getByPackage(packageName)

    suspend fun addApp(
        packageName: String,
        label: String,
        compatibilityCode: String,
        defaultSlotIndex: Int,
    ) {
        val existing = dao.getByPackage(packageName)
        if (existing != null) return
        val ySlot = (0.20f + (defaultSlotIndex % 6) * 0.11f).coerceIn(0.16f, 0.78f)
        dao.upsert(
            FloatingAppEntity(
                packageName = packageName,
                appLabel = label,
                bubbleEnabled = true,
                bubbleXFraction = 0.96f,
                bubbleYFraction = ySlot,
                compatibilityCode = compatibilityCode,
            )
        )
    }

    suspend fun removeApp(packageName: String) {
        dao.deleteByPackage(packageName)
    }

    suspend fun setFavorite(packageName: String, favorite: Boolean) {
        dao.updateFavorite(packageName, favorite)
    }

    suspend fun setBubbleEnabled(packageName: String, enabled: Boolean) {
        dao.updateBubbleEnabled(packageName, enabled)
    }

    suspend fun saveBubblePosition(packageName: String, xFraction: Float, yFraction: Float) {
        dao.updateBubblePosition(
            packageName = packageName,
            xFraction = xFraction.coerceIn(0f, 1f),
            yFraction = yFraction.coerceIn(0f, 1f),
        )
    }

    suspend fun saveWindowBounds(
        packageName: String,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        dao.updateWindowBounds(packageName, left, top, right, bottom)
    }

    suspend fun markLaunched(packageName: String, timestamp: Long = System.currentTimeMillis()) {
        dao.updateLastLaunched(packageName, timestamp)
    }
}
