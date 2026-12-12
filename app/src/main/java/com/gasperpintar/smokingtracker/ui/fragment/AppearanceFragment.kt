package com.gasperpintar.smokingtracker.ui.fragment

import android.widget.AutoCompleteTextView
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.gasperpintar.smokingtracker.Application
import com.gasperpintar.smokingtracker.R
import com.gasperpintar.smokingtracker.database.viewmodel.SettingsViewModel
import com.gasperpintar.smokingtracker.database.viewmodel.state.SettingsState
import com.gasperpintar.smokingtracker.databinding.FragmentAppearanceBinding
import com.gasperpintar.smokingtracker.di.ModelFactory
import com.gasperpintar.smokingtracker.type.Appearance
import com.gasperpintar.smokingtracker.type.Graph
import com.gasperpintar.smokingtracker.ui.dialog.DialogManager
import kotlinx.coroutines.launch

class AppearanceFragment : Base<FragmentAppearanceBinding>(
    bindingInflater = FragmentAppearanceBinding::inflate
) {

    private val viewModel: SettingsViewModel by viewModels {
        ModelFactory(container = (requireActivity().application as Application).container)
    }

    @Override
    override fun initialize() = binding.apply {
        buttonBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            setup()
            showContent()
        }
    }

    private suspend fun setup() {
        val state = viewModel.getState()

        setupDropdown(
            dropdown = binding.themeDropdown,
            options = R.array.appearance_theme_options,
            selectedIndex = state.settings.theme
        ) { selectTheme(state, theme = it) }

        setupDropdown(
            dropdown = binding.schemeDropdown,
            options = R.array.appearance_scheme_options,
            selectedIndex = Appearance.ColorScheme.entries.indexOf(state.settings.colorScheme)
        ) { position ->
            Appearance.ColorScheme.entries.getOrNull(index = position)?.let {
                if (state.settings.colorScheme == it) return@let
                viewLifecycleOwner.lifecycleScope.launch {
                    state.settings = state.settings.copy(colorScheme = it)
                    viewModel.updateSettings(state.settings)
                    requireActivity().recreate()
                }
            }
        }

        setupDropdown(
            dropdown = binding.startPageDropdown,
            options = R.array.appearance_start_page_options,
            selectedIndex = Appearance.StartPage.entries.indexOf(state.settings.startPage)
        ) { position ->
            Appearance.StartPage.entries.getOrNull(index = position)?.let {
                if (state.settings.startPage == it) return@let
                viewLifecycleOwner.lifecycleScope.launch {
                    state.settings = state.settings.copy(startPage = it)
                    viewModel.updateSettings(state.settings)
                }
            }
        }

        binding.languageService.text = resources.getStringArray(R.array.language_names)
            .getOrElse(index = resources.getStringArray(R.array.language_values)
                .indexOf(state.settings.language)
            ) { "system" }

        binding.languageLayout.setOnClickListener {
            DialogManager.showLanguageDialog(context = requireActivity(), selectedLanguage = state.settings.language) { language ->
                viewLifecycleOwner.lifecycleScope.launch {
                    state.settings = state.settings.copy(language = language)
                    viewModel.updateSettings(state.settings)
                    requireActivity().recreate()
                }
            }
        }

        binding.intervalLabelsSwitch.apply {
            setOnCheckedChangeListener(null)
            isChecked = state.settings.showIntervalLabel
            jumpDrawablesToCurrentState()
            setOnCheckedChangeListener { _, isChecked ->
                if (state.settings.showIntervalLabel == isChecked) return@setOnCheckedChangeListener
                viewLifecycleOwner.lifecycleScope.launch {
                    state.settings = state.settings.copy(showIntervalLabel = isChecked)
                    viewModel.updateSettings(state.settings)
                }
            }
        }

        setupDropdown(
            dropdown = binding.graphDropdown,
            options = R.array.appearance_graph_style_options,
            selectedIndex = Graph.View.entries.indexOf(state.settings.graphStyle)
        ) { position ->
            Graph.View.entries.getOrNull(index = position)?.let {
                if (state.settings.graphStyle == it) return@let
                viewLifecycleOwner.lifecycleScope.launch {
                    state.settings = state.settings.copy(graphStyle = it)
                    viewModel.updateSettings(state.settings)
                }
            }
        }

        binding.graphAnimateSwitch.apply {
            setOnCheckedChangeListener(null)
            isChecked = state.settings.animateGraph
            jumpDrawablesToCurrentState()
            setOnCheckedChangeListener { _, isChecked ->
                if (state.settings.animateGraph == isChecked) return@setOnCheckedChangeListener
                viewLifecycleOwner.lifecycleScope.launch {
                    state.settings = state.settings.copy(animateGraph = isChecked)
                    viewModel.updateSettings(state.settings)
                }
            }
        }

        binding.graphZeroValues.apply {
            setOnCheckedChangeListener(null)
            isChecked = state.settings.zeroValuesGraph
            jumpDrawablesToCurrentState()
            setOnCheckedChangeListener { _, isChecked ->
                if (state.settings.zeroValuesGraph == isChecked) return@setOnCheckedChangeListener
                viewLifecycleOwner.lifecycleScope.launch {
                    state.settings = state.settings.copy(zeroValuesGraph = isChecked)
                    viewModel.updateSettings(state.settings)
                }
            }
        }
    }

    private fun setupDropdown(
        dropdown: AutoCompleteTextView,
        options: Int,
        selectedIndex: Int,
        onSelected: (Int) -> Unit
    ) {
        val items = resources.getStringArray(options)
        dropdown.apply {
            setText(items[selectedIndex.coerceIn(range = items.indices)], false)
            setOnItemClickListener { _, _, position, _ ->
                onSelected(position)
            }
        }
    }

    private fun selectTheme(
        state: SettingsState,
        theme: Int
    ) {
        if (state.settings.theme == theme) return
        viewLifecycleOwner.lifecycleScope.launch {
            state.settings = state.settings.copy(theme = theme)
            viewModel.updateSettings(state.settings)
            (requireActivity().application as Application).applyTheme(themeId = theme)
        }
    }
}