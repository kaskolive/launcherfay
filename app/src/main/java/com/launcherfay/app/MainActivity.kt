package com.launcherfay.app

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.launcherfay.app.model.Space
import com.launcherfay.app.ui.ActiveSpaceScreen
import com.launcherfay.app.ui.DeleteSpaceDialog
import com.launcherfay.app.ui.RecentStackBar
import com.launcherfay.app.ui.SpaceEditorDialog
import com.launcherfay.app.ui.SpaceListScreen
import com.launcherfay.app.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var isLauncherInForeground: Boolean = false
    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                Toast.makeText(this, "Уведомления отключены — активное пространство не будет показываться в шторке", Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Запрашиваем разрешение на уведомления для Android 13+
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        // Принудительно показываем статус-бар (не полноэкранный режим)
        window.addFlags(WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN)
        window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        setContent {
            MaterialTheme {
                // Отступ под статус-бар, чтобы контент не заходил под серую шторку
                val spaces by viewModel.spaces.collectAsStateWithLifecycle()
                val filteredSpaces by viewModel.filteredSpaces.collectAsStateWithLifecycle()
                val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
                val selectedSpaceId by viewModel.selectedSpaceId.collectAsStateWithLifecycle()
                val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
                val recentAppsBySpace by viewModel.recentAppsBySpace.collectAsStateWithLifecycle()
                val showCreateDialog by viewModel.showCreateDialog.collectAsStateWithLifecycle()
                val showEditDialog by viewModel.showEditDialog.collectAsStateWithLifecycle()
                val selectedSpaceForEdit by viewModel.selectedSpaceForEdit.collectAsStateWithLifecycle()
                val showDeleteConfirmation by viewModel.showDeleteConfirmation.collectAsStateWithLifecycle()
                val spaceToDeleteId by viewModel.spaceToDelete.collectAsStateWithLifecycle()

                val activeSpace = remember(spaces, selectedSpaceId) {
                    spaces.find { it.id == selectedSpaceId }
                }
                val activeSpaceRecentApps = remember(recentAppsBySpace, activeSpace) {
                    if (activeSpace != null) {
                        recentAppsBySpace[activeSpace.id].orEmpty()
                    } else {
                        emptyList()
                    }
                }
                val appLabelsByPackage = remember(installedApps) {
                    installedApps.associate { it.packageName to it.label }
                }
                val appIconsByPackage = remember(installedApps) {
                    installedApps.associate { it.packageName to loadAppIconToBitmap(it.packageName) }
                }
                val installedPackageNames = remember(installedApps) {
                    installedApps.map { it.packageName }.toSet()
                }
                val appInstalledByPackage = remember(installedPackageNames) {
                    installedPackageNames.associateWith { true }
                }

                BackHandler(enabled = activeSpace != null) {
                    viewModel.selectSpace(null)
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(16.dp)
                            .padding(top = 24.dp)
                    ) {
                        if (activeSpace == null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.headlineMedium
                                    )
                                    Text(
                                        text = stringResource(R.string.action_prostranstvo),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FilledTonalIconButton(onClick = { viewModel.openCreateDialog() }) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Create space"
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { viewModel.setSearchQuery(it) },
                                label = { Text("Search spaces") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            SpaceListScreen(
                                spaces = filteredSpaces,
                                modifier = Modifier.weight(1f),
                                onSpaceClick = { space -> viewModel.selectSpace(space.id) },
                                onEditClick = { space -> viewModel.openEditDialog(space) },
                                onDeleteClick = { space -> viewModel.openDeleteConfirmation(space.id) },
                                onMoveUp = { space -> viewModel.moveSpaceUp(space) },
                                onMoveDown = { space -> viewModel.moveSpaceDown(space) }
                            )
                        } else {
                            ActiveSpaceScreen(
                                space = activeSpace,
                                appLabelsByPackage = appLabelsByPackage,
                                appIconsByPackage = appIconsByPackage,
                                appInstalledByPackage = appInstalledByPackage,
                                modifier = Modifier.weight(1f),
                                onBackToAllSpaces = { viewModel.selectSpace(null) },
                                onEditSpace = { viewModel.openEditDialog(activeSpace) },
                                onAppClick = { appLink, label ->
                                    launchApp(appLink.packageName, label, activeSpace)
                                }
                            )

                            if (activeSpaceRecentApps.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                RecentStackBar(
                                    recentApps = activeSpaceRecentApps,
                                    onEntryClick = { entry ->
                                        launchApp(entry.packageName, entry.label, activeSpace)
                                    },
                                    onDismissEntry = { pkg ->
                                        viewModel.removeFromRecent(activeSpace.id, pkg)
                                    }
                                )
                            }
                        }
                    }
                }

                if (showCreateDialog) {
                    SpaceEditorDialog(
                        initialSpace = null,
                        installedApps = installedApps,
                        appInstalledByPackage = appInstalledByPackage,
                        onSave = { name, apps ->
                            viewModel.createSpace(name = name, order = spaces.size, apps = apps)
                        },
                        onDismiss = { viewModel.closeCreateDialog() }
                    )
                }

                val spaceForEdit = selectedSpaceForEdit
                if (showEditDialog && spaceForEdit != null) {
                    SpaceEditorDialog(
                        initialSpace = spaceForEdit,
                        installedApps = installedApps,
                        appInstalledByPackage = appInstalledByPackage,
                        onSave = { name, apps ->
                            viewModel.updateSpace(spaceForEdit.copy(name = name), apps)
                        },
                        onDismiss = { viewModel.closeEditDialog() }
                    )
                }

                val deleteTarget = spaces.find { it.id == spaceToDeleteId }
                if (showDeleteConfirmation && deleteTarget != null) {
                    DeleteSpaceDialog(
                        spaceName = deleteTarget.name,
                        onConfirm = { viewModel.deleteSpace(deleteTarget.id) },
                        onDismiss = { viewModel.closeDeleteConfirmation() }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isLauncherInForeground = true
    }



    override fun onPause() {
        isLauncherInForeground = false
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME) && isLauncherInForeground) {
            viewModel.selectSpace(null)
        }
    }

    private fun launchApp(packageName: String, label: String, space: Space) {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            viewModel.recordAppLaunch(packageName = packageName, label = label, space = space)
            startActivity(intent)
        } else {
            // App not installed - open Play Market via web link
            val webIntent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
            }
            startActivity(webIntent)
        }
    }

    private fun loadAppIconToBitmap(packageName: String): ImageBitmap? {
        return try {
            val drawable: Drawable = packageManager.getApplicationIcon(packageName)
            val width = drawable.intrinsicWidth.coerceAtLeast(1)
            val height = drawable.intrinsicHeight.coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
}
