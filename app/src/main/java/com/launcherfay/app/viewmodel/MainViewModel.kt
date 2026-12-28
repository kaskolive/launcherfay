package com.launcherfay.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.launcherfay.app.NotificationHelper
import com.launcherfay.app.model.AppLink
import com.launcherfay.app.model.InstalledApp
import com.launcherfay.app.model.RecentAppEntry
import com.launcherfay.app.model.Space
import com.launcherfay.app.model.loadInstalledApps
import com.launcherfay.app.repository.SpaceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: SpaceRepository = SpaceRepository(application)

    private val _selectedSpaceId = MutableStateFlow<Long?>(null)
    val selectedSpaceId: StateFlow<Long?> = _selectedSpaceId.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installedApps.asStateFlow()

    private val _recentAppsBySpace = MutableStateFlow<Map<Long, List<RecentAppEntry>>>(emptyMap())
    val recentAppsBySpace: StateFlow<Map<Long, List<RecentAppEntry>>> = _recentAppsBySpace.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _showCreateDialog = MutableStateFlow(false)
    val showCreateDialog: StateFlow<Boolean> = _showCreateDialog.asStateFlow()

    private val _showEditDialog = MutableStateFlow(false)
    val showEditDialog: StateFlow<Boolean> = _showEditDialog.asStateFlow()

    private val _selectedSpaceForEdit = MutableStateFlow<Space?>(null)
    val selectedSpaceForEdit: StateFlow<Space?> = _selectedSpaceForEdit.asStateFlow()

    private val _showDeleteConfirmation = MutableStateFlow(false)
    val showDeleteConfirmation: StateFlow<Boolean> = _showDeleteConfirmation.asStateFlow()

    private val _spaceToDelete = MutableStateFlow<Long?>(null)
    val spaceToDelete: StateFlow<Long?> = _spaceToDelete.asStateFlow()

    val spaces: StateFlow<List<Space>> = repository.getAllSpaces()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.initializeDefaultSpaces()
        }
        viewModelScope.launch {
            loadRecentApps()
        }
        refreshInstalledApps()
    }

    private fun loadRecentApps() {
        viewModelScope.launch {
            // Load recent apps for all known spaces
            val spacesList = repository.getAllSpacesOnce()
            val map = mutableMapOf<Long, List<RecentAppEntry>>()
            spacesList.forEach { space ->
                val apps = repository.getRecentAppsForSpaceOnce(space.id)
                map[space.id] = apps
            }
            _recentAppsBySpace.value = map
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                loadInstalledApps(getApplication())
            }
            _installedApps.value = apps
        }
    }

    fun selectSpace(spaceId: Long?) {
        _selectedSpaceId.value = spaceId

        val notificationHelper = NotificationHelper.getInstance(getApplication())
        if (spaceId != null) {
            val spaceName = spaces.value.find { it.id == spaceId }?.name ?: spaceId.toString()
            notificationHelper.showActiveSpace(spaceId, spaceName)
        } else {
            notificationHelper.cancel()
        }
    }

    fun recordAppLaunch(packageName: String, label: String, space: Space) {
        val appLink = space.apps.find { it.packageName == packageName }
        val entry = RecentAppEntry(
            packageName = packageName,
            label = label,
            spaceId = space.id,
            spaceName = space.name,
            annotation = appLink?.annotation
        )
        viewModelScope.launch {
            repository.recordAppLaunch(space.id, packageName, label, appLink?.annotation)
            val apps = repository.getRecentAppsForSpaceOnce(space.id)
            val currentMap = _recentAppsBySpace.value
            _recentAppsBySpace.value = currentMap + (space.id to apps)
        }
    }

    fun removeFromRecent(spaceId: Long, packageName: String) {
        viewModelScope.launch {
            repository.removeFromRecent(spaceId, packageName)
            val apps = repository.getRecentAppsForSpaceOnce(spaceId)
            val currentMap = _recentAppsBySpace.value
            _recentAppsBySpace.value = if (apps.isEmpty()) {
                currentMap - spaceId
            } else {
                currentMap + (spaceId to apps)
            }
        }
    }

    fun openCreateDialog() {
        refreshInstalledApps()
        _showCreateDialog.value = true
    }

    fun closeCreateDialog() {
        _showCreateDialog.value = false
    }

    fun openEditDialog(space: Space) {
        refreshInstalledApps()
        _selectedSpaceForEdit.value = space
        _showEditDialog.value = true
    }

    fun closeEditDialog() {
        _showEditDialog.value = false
        _selectedSpaceForEdit.value = null
    }

    fun openDeleteConfirmation(spaceId: Long) {
        _spaceToDelete.value = spaceId
        _showDeleteConfirmation.value = true
    }

    fun closeDeleteConfirmation() {
        _showDeleteConfirmation.value = false
        _spaceToDelete.value = null
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun createSpace(name: String, order: Int, apps: List<AppLink>) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return
        viewModelScope.launch {
            val newSpace = Space(
                id = 0,
                name = trimmedName,
                order = order,
                apps = apps
            )
            repository.insertSpaceWithApps(newSpace, apps)
            closeCreateDialog()
        }
    }

    fun updateSpace(space: Space, apps: List<AppLink>) {
        val trimmedName = space.name.trim()
        if (trimmedName.isEmpty()) return
        viewModelScope.launch {
            repository.updateSpaceWithApps(space.copy(name = trimmedName), apps)
            closeEditDialog()
        }
    }

    fun deleteSpace(spaceId: Long) {
        viewModelScope.launch {
            repository.deleteSpace(spaceId)
            if (_selectedSpaceId.value == spaceId) {
                _selectedSpaceId.value = null
            }
            _recentAppsBySpace.value = _recentAppsBySpace.value - spaceId
            closeDeleteConfirmation()
        }
    }

    val filteredSpaces: StateFlow<List<Space>> = combine(spaces, searchQuery) { spaces, query ->
        val q = query.lowercase()
        spaces.filter { space ->
            q.isEmpty() || space.name.lowercase().contains(q)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun moveSpaceUp(space: Space) {
        val current = spaces.value
        val index = current.indexOfFirst { it.id == space.id }
        if (index > 0) {
            val prevId = current[index - 1].id
            viewModelScope.launch {
                repository.swapSpaceOrder(space.id, prevId)
            }
        }
    }

    fun moveSpaceDown(space: Space) {
        val current = spaces.value
        val index = current.indexOfFirst { it.id == space.id }
        if (index != -1 && index < current.size - 1) {
            val nextId = current[index + 1].id
            viewModelScope.launch {
                repository.swapSpaceOrder(space.id, nextId)
            }
        }
    }

    private companion object {
        const val MAX_RECENT_APPS = 8
    }
}
