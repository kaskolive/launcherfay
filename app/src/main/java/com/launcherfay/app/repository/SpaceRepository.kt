package com.launcherfay.app.repository

import android.content.Context
import com.launcherfay.app.data.SpaceDao
import com.launcherfay.app.data.SpaceDatabase
import com.launcherfay.app.data.SpaceWithApps
import com.launcherfay.app.model.AppLink
import com.launcherfay.app.model.Space
import com.launcherfay.app.model.createDefaultSpaces
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SpaceRepository(context: Context) {
    private val spaceDao: SpaceDao = SpaceDatabase.getDatabase(context).spaceDao()

    fun getAllSpaces(): Flow<List<Space>> {
        return spaceDao.getAllSpaces().map { spaces ->
            spaces.sortedBy { it.order }
        }
    }

    suspend fun getSpaceById(spaceId: Long): Space? {
        return spaceDao.getSpaceById(spaceId)
    }

    suspend fun getSpaceWithApps(spaceId: Long): SpaceWithApps? {
        return spaceDao.getSpaceWithApps(spaceId)
    }

    suspend fun getSpaceByName(name: String): Space? {
        return spaceDao.getSpaceByName(name)
    }

    suspend fun insertSpace(space: Space) {
        spaceDao.insertSpace(space)
    }

    suspend fun updateSpace(space: Space) {
        spaceDao.updateSpace(space)
    }

    suspend fun deleteSpace(spaceId: Long) {
        spaceDao.deleteSpace(spaceId)
    }

    suspend fun deleteAllSpaces() {
        spaceDao.deleteAllSpaces()
    }

    suspend fun insertSpaceWithApps(space: Space, apps: List<AppLink>) {
        spaceDao.insertSpaceWithApps(space, apps)
    }

    suspend fun updateSpaceWithApps(space: Space, apps: List<AppLink>) {
        spaceDao.updateSpaceWithApps(space, apps)
    }

    suspend fun initializeDefaultSpaces() {
        val existingSpaces = spaceDao.getAllSpacesOnce()
        if (existingSpaces.isEmpty()) {
            val defaultSpaces = createDefaultSpaces()
            defaultSpaces.forEach { space ->
                val apps = space.apps.filter { it.enabled }
                spaceDao.insertSpaceWithApps(space, apps)
            }
        }
    }

    suspend fun swapSpaceOrder(spaceId1: Long, spaceId2: Long) {
        val s1 = spaceDao.getSpaceById(spaceId1) ?: return
        val s2 = spaceDao.getSpaceById(spaceId2) ?: return
        spaceDao.updateSpace(s1.copy(order = s2.order))
        spaceDao.updateSpace(s2.copy(order = s1.order))
    }



    suspend fun getBestolkovkaSpace(): Space? {
        return getSpaceByName("Бестолковка")
    }
}
