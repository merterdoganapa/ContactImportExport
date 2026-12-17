package com.mea.contact_import_export.ui.screens.home

import com.mea.contact_import_export.data.ThemeSettings
import com.mea.contact_import_export.ui.theme.AppColors
import com.mea.contact_import_export.ui.theme.LocalDarkTheme

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mea.contact_import_export.R
import com.mea.contact_import_export.ui.screens.home.components.BackupsScreen
import com.mea.contact_import_export.data.model.Contact
import com.mea.contact_import_export.data.backup.AutoBackup
import com.mea.contact_import_export.ui.screens.home.components.ImportPreviewScreen
import com.mea.contact_import_export.ui.components.ConfirmDialog
import com.mea.contact_import_export.data.contacts.FileFormat
import com.mea.contact_import_export.data.contacts.Duplicates
import com.mea.contact_import_export.data.ImportHistoryPreference
import com.mea.contact_import_export.data.PurchaseResult
import com.mea.contact_import_export.data.RestoreResult
import com.mea.contact_import_export.ui.screens.exportcontacts.ExportContactsScreenViewModel
import com.mea.contact_import_export.ui.screens.home.components.ContactsScreen
import com.mea.contact_import_export.ui.screens.home.components.ExportScreen
import com.mea.contact_import_export.ui.screens.home.components.HomeBottomNavigationBar
import com.mea.contact_import_export.ui.screens.home.components.ImportHistoryScreen
import com.mea.contact_import_export.ui.screens.home.components.ImportScreen
import com.mea.contact_import_export.ui.screens.home.components.SettingsScreen
import com.mea.contact_import_export.ui.screens.importcontacts.ImportContactsScreenViewModel
import kotlinx.coroutines.launch

private const val IMPORT_HISTORY_ROUTE = "import_history"
private const val IMPORT_PREVIEW_ROUTE = "import_preview"
private const val BACKUPS_ROUTE = "backups"

private val IMPORT_MIME_TYPES = arrayOf(
    "text/x-vcard",
    "text/vcard",
    "text/directory",
    "text/csv",
    "text/comma-separated-values"
)

private enum class PermissionAction(vararg val required: String) {
    None,
    Sync(Manifest.permission.READ_CONTACTS),
    ImportPhone(Manifest.permission.READ_CONTACTS),
    SaveImport(Manifest.permission.WRITE_CONTACTS),
    Delete(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS),
    Merge(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS),
    Backup(Manifest.permission.READ_CONTACTS),
    AutoBackup(Manifest.permission.READ_CONTACTS);

    val permissions: Array<String> get() = arrayOf(*required)
}

private enum class PendingDialog { None, Delete, Merge }

@Composable
fun AppContent(
    importContactsViewModel: ImportContactsScreenViewModel = hiltViewModel(),
    exportContactsViewModel: ExportContactsScreenViewModel = hiltViewModel(),
    premiumViewModel: PremiumViewModel = hiltViewModel(),
    adViewModel: AdViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val activity = context as? Activity
    val exportUiState by exportContactsViewModel.uiState.collectAsState()
    val premiumUiState by premiumViewModel.uiState.collectAsState()
    val recentImports by ImportHistoryPreference.recentImportsFlow(context).collectAsState(initial = emptyList())
    val navController = rememberNavController()
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route
    val titleBarRoutes = remember {
        setOf(
            MainTab.Import.route,
            MainTab.Export.route,
            MainTab.Settings.route,
            IMPORT_HISTORY_ROUTE,
            BACKUPS_ROUTE,
            IMPORT_PREVIEW_ROUTE
        )
    }
    val selectedMainTab = MainTab.fromRoute(currentRoute)
    val showBottomBar = selectedMainTab != null
    val systemBarColor = if (currentRoute in titleBarRoutes) AppColors.surface else AppColors.themed(0xFFF3F5F8, 0xFF0E1319)
    val navigationBarColor = if (showBottomBar) AppColors.surface else AppColors.themed(0xFFF3F5F8, 0xFF0E1319)
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var isPhoneImporting by remember { mutableStateOf(false) }
    var pendingPermissionAction by rememberSaveable { mutableStateOf(PermissionAction.None) }
    var pendingDialog by remember { mutableStateOf(PendingDialog.None) }
    val importUiState by importContactsViewModel.uiState.collectAsState()
    val privacyOptionsRequired by adViewModel.ads.privacyOptionsRequired.collectAsState()
    var actionBehindAd by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun showMessage(message: String) {
        coroutineScope.launch { snackbarHostState.showSnackbar(message) }
    }

    var defaultExportContactGroup by rememberSaveable { mutableStateOf(ExportContactGroup.All) }

    val darkTheme = LocalDarkTheme.current
    SideEffect {
        val window = activity?.window ?: return@SideEffect
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        window.statusBarColor = systemBarColor.toArgb()
        window.navigationBarColor = navigationBarColor.toArgb()
        controller.isAppearanceLightStatusBars = !darkTheme
        controller.isAppearanceLightNavigationBars = !darkTheme
    }

    /** Runs the action, first asking free users whether they want to watch an ad for it. */
    fun afterAd(action: () -> Unit) {
        if (activity != null && adViewModel.ads.shouldOfferAd()) actionBehindAd = action else action()
    }

    LaunchedEffect(Unit) {
        if (activity != null) adViewModel.ads.start(activity)
    }

    actionBehindAd?.let { action ->
        ConfirmDialog(
            title = stringResource(R.string.ad_policy_title),
            message = stringResource(R.string.ad_policy_message),
            confirmLabel = stringResource(R.string.watch_ad),
            onConfirm = {
                actionBehindAd = null
                if (activity != null) {
                    adViewModel.ads.showRewardedAd(
                        activity,
                        onGranted = action,
                        onNotEarned = { showMessage(context.getString(R.string.ad_not_completed)) }
                    )
                }
            },
            onDismiss = { actionBehindAd = null }
        )
    }

    fun hasPermission(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun importFromPhone() {
        isPhoneImporting = true
        exportContactsViewModel.loadContacts { count ->
            isPhoneImporting = false
            if (count == null) {
                showMessage(context.getString(R.string.contacts_load_failed))
                return@loadContacts
            }
            navController.navigate(MainTab.Contacts.route) { launchSingleTop = true }
            coroutineScope.launch {
                ImportHistoryPreference.addRecentImport(context, ImportHistoryPreference.SOURCE_PHONE, count)
            }
            showMessage(
                context.getString(
                    if (count == 0) R.string.no_phone_contacts_found else R.string.phone_import_completed
                )
            )
        }
    }

    fun saveImport() {
        importContactsViewModel.saveSelected { saved, total ->
            navController.popBackStack()
            coroutineScope.launch {
                ImportHistoryPreference.addRecentImport(context, ImportHistoryPreference.SOURCE_VCF, saved)
            }
            if (hasPermission(Manifest.permission.READ_CONTACTS)) exportContactsViewModel.loadContacts()
            showMessage(context.getString(R.string.contacts_saved_count, saved, total))
        }
    }

    fun backupNow() {
        exportContactsViewModel.backupAll { success ->
            showMessage(
                context.getString(if (success) R.string.backup_created else R.string.operation_failed)
            )
        }
    }

    fun enableAutoBackup() = AutoBackup.setEnabled(context, true)

    var pendingSave by remember { mutableStateOf<Pair<List<Contact>, FileFormat>?>(null) }
    fun onFileCreated(uri: Uri?) {
        val request = pendingSave
        pendingSave = null
        if (uri == null || request == null) return
        exportContactsViewModel.save(uri, request.first, request.second) { success ->
            showMessage(context.getString(if (success) R.string.file_saved else R.string.operation_failed))
        }
    }
    val createVcfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(FileFormat.Vcf.mimeType), ::onFileCreated
    )
    val createCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(FileFormat.Csv.mimeType), ::onFileCreated
    )

    fun openPreview(uri: Uri) {
        importContactsViewModel.readFile(uri) { count ->
            if (count == null || count == 0) {
                showMessage(context.getString(R.string.file_no_contacts))
            } else {
                navController.navigate(IMPORT_PREVIEW_ROUTE) { launchSingleTop = true }
            }
        }
    }

    fun runPermitted(action: PermissionAction) {
        when (action) {
            PermissionAction.None -> Unit
            PermissionAction.Sync -> exportContactsViewModel.loadContacts()
            PermissionAction.ImportPhone -> importFromPhone()
            PermissionAction.SaveImport -> afterAd(::saveImport)
            PermissionAction.Delete -> pendingDialog = PendingDialog.Delete
            PermissionAction.Merge -> pendingDialog = PendingDialog.Merge
            PermissionAction.Backup -> backupNow()
            PermissionAction.AutoBackup -> enableAutoBackup()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val action = pendingPermissionAction
        pendingPermissionAction = PermissionAction.None
        if (results.isNotEmpty() && results.values.all { it }) {
            runPermitted(action)
        } else {
            showMessage(context.getString(R.string.phone_import_permission_required))
        }
    }

    fun withPermissions(action: PermissionAction) {
        val required = action.permissions
        if (required.all(::hasPermission)) {
            runPermitted(action)
        } else {
            pendingPermissionAction = action
            permissionLauncher.launch(required)
        }
    }

    val importFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) openPreview(uri)
    }

    // True until the first load finishes, so the empty state doesn't flash while contacts are read.
    var initialLoadPending by remember { mutableStateOf(hasPermission(Manifest.permission.READ_CONTACTS)) }
    LaunchedEffect(Unit) {
        if (hasPermission(Manifest.permission.READ_CONTACTS)) {
            exportContactsViewModel.loadContacts { initialLoadPending = false }
        }
    }

    when (pendingDialog) {
        PendingDialog.None -> Unit
        PendingDialog.Delete -> ConfirmDialog(
            title = stringResource(R.string.delete_label),
            message = stringResource(R.string.delete_confirm_message, exportUiState.selectedContacts.size),
            confirmLabel = stringResource(R.string.delete_label),
            onConfirm = {
                pendingDialog = PendingDialog.None
                exportContactsViewModel.deleteSelected { count ->
                    showMessage(
                        if (count == null) context.getString(R.string.operation_failed)
                        else context.getString(R.string.contacts_deleted_count, count)
                    )
                }
            },
            onDismiss = { pendingDialog = PendingDialog.None }
        )

        PendingDialog.Merge -> {
            val selected = exportUiState.selectedContacts
            val groups = remember(selected) { Duplicates.find(selected).ifEmpty { listOf(selected) } }
            ConfirmDialog(
                title = stringResource(R.string.merge_label),
                message = stringResource(R.string.merge_confirm_message, groups.sumOf { it.size }, groups.size),
                confirmLabel = stringResource(R.string.merge_label),
                onConfirm = {
                    pendingDialog = PendingDialog.None
                    exportContactsViewModel.linkContacts(groups) { count ->
                        showMessage(
                            if (count == null || count == 0) context.getString(R.string.operation_failed)
                            else context.getString(R.string.contacts_merged_count, count)
                        )
                    }
                },
                onDismiss = { pendingDialog = PendingDialog.None }
            )
        }
    }

    Scaffold(
        containerColor = AppColors.themed(0xFFF3F5F8, 0xFF0E1319),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                HomeBottomNavigationBar(
                    selectedMainTab = selectedMainTab,
                    onTabSelected = { tab ->
                        if (tab == MainTab.Export) {
                            defaultExportContactGroup = ExportContactGroup.All
                        }
                        if (currentRoute != tab.route) {
                            navController.navigate(tab.route) {
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = MainTab.Contacts.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(MainTab.Contacts.route) {
                ContactsScreen(
                    isLoading = exportUiState.isLoading || initialLoadPending,
                    contacts = exportUiState.allContacts,
                    searchText = exportUiState.searchText,
                    selectedContacts = exportUiState.selectedContacts,
                    onSearchTextChange = exportContactsViewModel::searchContacts,
                    onSync = { withPermissions(PermissionAction.Sync) },
                    onContactClick = exportContactsViewModel::toggleSelection,
                    onSelectContacts = exportContactsViewModel::setSelection,
                    onImportContacts = {
                        if (currentRoute != MainTab.Import.route) {
                            navController.navigate(MainTab.Import.route) {
                                launchSingleTop = true
                            }
                        }
                    },
                    onExportSelected = {
                        defaultExportContactGroup = if (exportUiState.selectedContacts.isNotEmpty()) {
                            ExportContactGroup.Selected
                        } else {
                            ExportContactGroup.All
                        }
                        if (currentRoute != MainTab.Export.route) {
                            navController.navigate(MainTab.Export.route) {
                                launchSingleTop = true
                            }
                        }
                    },
                    onDeleteSelected = { withPermissions(PermissionAction.Delete) },
                    onMergeSelected = { withPermissions(PermissionAction.Merge) }
                )
            }
            composable(MainTab.Import.route) {
                ImportScreen(
                    onImportPhone = { withPermissions(PermissionAction.ImportPhone) },
                    isImportingPhone = isPhoneImporting || importUiState.isWorking,
                    onImportVcf = { importFilePickerLauncher.launch(IMPORT_MIME_TYPES) },
                    onViewAllRecentImports = {
                        if (currentRoute != IMPORT_HISTORY_ROUTE) {
                            navController.navigate(IMPORT_HISTORY_ROUTE) {
                                launchSingleTop = true
                            }
                        }
                    },
                    recentImports = recentImports
                )
            }
            composable(IMPORT_HISTORY_ROUTE) {
                ImportHistoryScreen(
                    history = recentImports,
                    onBack = { navController.popBackStack() },
                    onClearAll = {
                        coroutineScope.launch {
                            ImportHistoryPreference.clearRecentImports(context)
                            snackbarHostState.showSnackbar(context.getString(R.string.recent_imports_cleared))
                        }
                    }
                )
            }
            composable(MainTab.Export.route) {
                ExportScreen(
                    defaultExportContactGroup = defaultExportContactGroup,
                    allContacts = exportUiState.allContacts,
                    selectedContacts = exportUiState.selectedContacts,
                    onExportRequest = { contacts, format, toDevice ->
                        if (format == FileFormat.Csv && !premiumUiState.isProUser) {
                            showMessage(context.getString(R.string.csv_pro_required))
                        } else if (contacts.isEmpty()) {
                            showMessage(context.getString(R.string.no_contacts_to_export_now))
                        } else {
                            afterAd {
                                if (toDevice) {
                                    pendingSave = contacts to format
                                    val launcher =
                                        if (format == FileFormat.Csv) createCsvLauncher else createVcfLauncher
                                    launcher.launch("contacts.${format.extension}")
                                } else {
                                    exportContactsViewModel.share(contacts, format) { intent ->
                                        if (intent == null) showMessage(context.getString(R.string.operation_failed))
                                        else context.startActivity(intent)
                                    }
                                }
                            }
                        }
                    }
                )
            }
            composable(BACKUPS_ROUTE) {
                val backups by exportContactsViewModel.backups.collectAsState()
                val autoBackup by remember { AutoBackup.isEnabled(context) }.collectAsState(initial = false)
                LaunchedEffect(Unit) { exportContactsViewModel.loadBackups() }
                BackupsScreen(
                    backups = backups,
                    autoBackupEnabled = autoBackup,
                    onAutoBackupChange = { enabled ->
                        if (enabled) withPermissions(PermissionAction.AutoBackup)
                        else AutoBackup.setEnabled(context, false)
                    },
                    onBackupNow = { withPermissions(PermissionAction.Backup) },
                    onRestore = { openPreview(it.uri) },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(IMPORT_PREVIEW_ROUTE) {
                ImportPreviewScreen(
                    state = importUiState,
                    onBack = { navController.popBackStack() },
                    onToggle = importContactsViewModel::toggle,
                    onSelectAll = importContactsViewModel::setAllSelected,
                    onCountryCodeChange = importContactsViewModel::setCountryCode,
                    onSave = { withPermissions(PermissionAction.SaveImport) }
                )
            }
            composable(MainTab.Settings.route) {
                SettingsScreen(
                    isProUser = premiumUiState.isProUser,
                    isPurchaseLoading = premiumUiState.isPurchaseLoading,
                    isRestoreLoading = premiumUiState.isRestoreLoading,
                    revenueCatAppUserId = premiumUiState.revenueCatAppUserId,
                    darkMode = LocalDarkTheme.current,
                    onDarkModeChange = { ThemeSettings.set(context, it) },
                    onBuyProClick = {
                        if (activity != null) {
                            premiumViewModel.buyPro(activity) { result ->
                                val messageRes = when (result) {
                                    PurchaseResult.Success -> R.string.purchase_success
                                    PurchaseResult.AlreadyPro -> R.string.already_pro
                                    PurchaseResult.NotActive -> R.string.purchase_not_active
                                    PurchaseResult.Cancelled -> R.string.purchase_cancelled
                                    is PurchaseResult.Error -> R.string.purchase_failed
                                }
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(context.getString(messageRes))
                                }
                            }
                        } else {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(context.getString(R.string.purchase_failed))
                            }
                        }
                    },
                    onRestorePurchasesClick = {
                        premiumViewModel.restorePurchases { result ->
                            val messageRes = when (result) {
                                RestoreResult.Success -> R.string.restore_success
                                RestoreResult.NotFound -> R.string.restore_not_found
                                is RestoreResult.Error -> R.string.restore_failed
                            }
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(context.getString(messageRes))
                            }
                        }
                    },
                    onRevenueCatIdClick = {
                        val appUserId = premiumUiState.revenueCatAppUserId
                        if (appUserId.isNotBlank()) {
                            clipboardManager.setText(AnnotatedString(appUserId))
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.settings_account_id_copied)
                                )
                            }
                        }
                    },
                    onBackupsClick = { navController.navigate(BACKUPS_ROUTE) { launchSingleTop = true } },
                    showAdPrivacyOptions = privacyOptionsRequired && !premiumUiState.isProUser,
                    onAdPrivacyOptionsClick = {
                        if (activity != null) adViewModel.ads.showPrivacyOptions(activity)
                    },
                    onPrivacyPolicyClick = {
                        val privacyIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://merterdoganapa.com/contactimportexport/privacy/")
                        )
                        try {
                            context.startActivity(privacyIntent)
                        } catch (_: ActivityNotFoundException) {
                        }
                    },
                    onContactUsClick = {
                        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:kokoappsinfo@gmail.com")
                            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.settings_contact_subject))
                        }
                        try {
                            context.startActivity(emailIntent)
                        } catch (_: ActivityNotFoundException) {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(context.getString(R.string.settings_no_email_app))
                            }
                        }
                    },
                    onRateUsClick = {
                        val packageName = context.packageName
                        val marketIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("market://details?id=$packageName")
                        )
                        val webIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
                        )
                        try {
                            context.startActivity(marketIntent)
                        } catch (_: ActivityNotFoundException) {
                            runCatching { context.startActivity(webIntent) }
                        }
                    }
                )
            }
        }
    }
}
