package com.gasperpintar.smokingtracker.ui.fragment

import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.widget.TextView
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.gasperpintar.smokingtracker.Application
import com.gasperpintar.smokingtracker.R
import com.gasperpintar.smokingtracker.MainActivity
import com.gasperpintar.smokingtracker.database.viewmodel.SettingsViewModel
import com.gasperpintar.smokingtracker.databinding.FragmentSettingsBinding
import com.gasperpintar.smokingtracker.di.ModelFactory
import com.gasperpintar.smokingtracker.provider.OnlyQuickAddWidget
import com.gasperpintar.smokingtracker.provider.QuickAddWidget
import com.gasperpintar.smokingtracker.provider.StatsQuickAddWidget
import com.gasperpintar.smokingtracker.provider.StatsWidget
import com.gasperpintar.smokingtracker.type.Widget
import com.gasperpintar.smokingtracker.ui.dialog.DialogManager
import com.gasperpintar.smokingtracker.utils.FileHelper
import com.gasperpintar.smokingtracker.utils.LocalizationHelper
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDateTime

class SettingsFragment : Base<FragmentSettingsBinding>(
    bindingInflater = FragmentSettingsBinding::inflate
) {

    private val viewModel: SettingsViewModel by viewModels {
        ModelFactory(container = (requireActivity().application as Application).container)
    }

    private lateinit var exportDocumentLauncher: ActivityResultLauncher<String>
    private lateinit var importDocumentLauncher: ActivityResultLauncher<Array<String>>

    private lateinit var selectedFile: TextView

    private val mimeType = "application/json"

    @Override
    override fun initialize() = binding.apply {
        setupDataManagement()
        setupLaunchers()

        aboutLayout.setOnClickListener {
            (requireActivity() as MainActivity).openSubFragment(fragment = AboutFragment())
        }

        viewLifecycleOwner.lifecycleScope.launch {
            setup()
            showContent()
        }
    }

    private suspend fun setup() = binding.apply {
        val state = viewModel.getState()

        themeLayout.setOnClickListener {
            (requireActivity() as MainActivity).openSubFragment(fragment = AppearanceFragment())
        }

        notificationsLayout.setOnClickListener {
            if (!NotificationManagerCompat.from(requireContext()).areNotificationsEnabled()) {
                startActivity(Intent("android.settings.APP_NOTIFICATION_SETTINGS").apply {
                    putExtra("android.provider.extra.APP_PACKAGE", requireContext().packageName)
                })
                return@setOnClickListener
            }

            DialogManager.showNotificationsDialog(
                context = requireActivity(),
                settings = state.settings,
                notificationsSettings = state.notificationsSettings
            ) { updatedSettings, updatedNotificationSettings ->
                viewLifecycleOwner.lifecycleScope.launch {
                    state.settings = updatedSettings
                    state.notificationsSettings = updatedNotificationSettings

                    viewModel.updateSettings(updatedSettings)
                    viewModel.updateNotificationSettings(updatedNotificationSettings)
                }
            }
        }

        trackingLayout.setOnClickListener {
            (requireActivity() as MainActivity).openSubFragment(fragment = TrackingFragment())
        }

        widgetsLayout.setOnClickListener {
            DialogManager.showWidgetsDialog(context = requireActivity()) { widget ->
                val appWidgetManager = AppWidgetManager.getInstance(requireContext())
                if (!appWidgetManager.isRequestPinAppWidgetSupported) return@showWidgetsDialog

                val provider = when (widget) {
                    Widget.ONLY_QUICK_ADD -> ComponentName(requireContext(), OnlyQuickAddWidget::class.java)
                    Widget.QUICK_ADD -> ComponentName(requireContext(), QuickAddWidget::class.java)
                    Widget.STATS -> ComponentName(requireContext(), StatsWidget::class.java)
                    Widget.STATS_QUICK_ADD -> ComponentName(requireContext(), StatsQuickAddWidget::class.java)
                }
                appWidgetManager.requestPinAppWidget(provider, null, null)
            }
        }
    }

    private fun setupDataManagement() = binding.apply {
        backupLayout.setOnClickListener {
            DialogManager.showBackupDialog(context = requireActivity()) {
                val fileName = "st_data_${LocalizationHelper.formatDateTime(dateTime = LocalDateTime.now())
                    .replace(Regex(pattern = "\\W+"), replacement = "_").trim(chars = charArrayOf('_'))}.json"
                try {
                    exportDocumentLauncher.launch(fileName)
                } catch (_: ActivityNotFoundException) {
                    exportViaShareIntent(fileName)
                }
            }
        }

        restoreLayout.setOnClickListener {
            DialogManager.showRestoreDialog(context = requireActivity()) { openFile, confirm, dismiss, textView ->
                when {
                    openFile != null -> importDocumentLauncher.launch(arrayOf(mimeType))
                    confirm != null -> restoreFile()
                    dismiss != null -> {
                        if (::selectedFile.isInitialized) {
                            selectedFile.text = getString(R.string.restore_popup_file_none)
                            selectedFile.tag = null
                        }
                    }
                    textView != null -> {
                        selectedFile = textView
                        selectedFile.text = getString(R.string.restore_popup_file_none)
                    }
                }
            }
        }
    }

    private fun setupLaunchers() {
        importDocumentLauncher = registerForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            uri ?: return@registerForActivityResult
            if (::selectedFile.isInitialized) {
                val fileName = FileHelper.getFileName(context = requireActivity(), uri)
                selectedFile.text = getString(R.string.restore_popup_file, fileName)
                selectedFile.tag = uri
            }
        }

        exportDocumentLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument(mimeType)) { uri ->
            uri?.let {
                exportFile(fileUri = it)
            }
        }
    }

    private fun restoreFile() {
        if (!::selectedFile.isInitialized) return
        val uri = selectedFile.tag as? Uri ?: return

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.restoreFile(
                context = requireActivity(),
                fileUri = uri,
                onFinished = {
                    requireActivity().recreate()
                },
                onError = {
                    DialogManager.showInfoDialog(
                        context = requireActivity(),
                        title = getString(R.string.notification_upload_failed_title),
                        message = getString(R.string.notification_upload_failed_content)
                    )
                }
            )
        }
    }

    private fun exportViaShareIntent(
        fileName: String
    ) {
        val context = requireContext()
        val cacheFile = File(context.cacheDir, fileName).apply {
            if (exists()) delete()
        }

        exportFile(fileUri = Uri.fromFile(cacheFile)) {
            val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.provider", cacheFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, getString(R.string.backup_popup)))
        }
    }

    private fun exportFile(
        fileUri: Uri,
        onFinished: () -> Unit = {}
    ) {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.exportFile(
                context = requireContext(),
                fileUri = fileUri,
                onFinished = { onFinished() },
                onError = {
                    DialogManager.showInfoDialog(
                        context = requireActivity(),
                        title = getString(R.string.notification_upload_failed_title),
                        message = getString(R.string.notification_upload_failed_content)
                    )
                }
            )
        }
    }
}