package com.example.gg

import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.example.gg.ui.update.UpdateViewModel
import com.google.android.material.textfield.TextInputEditText
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class UpdateFragment : Fragment() {

    private val viewModel: UpdateViewModel by viewModels()
    private lateinit var etServerUrl: TextInputEditText
    private lateinit var tvCurrentVersion: TextView
    private lateinit var updateManager: UpdateManager

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_update, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Инициализируем UpdateManager через Hilt
        updateManager = (requireActivity().application as GGApplication).let { app ->
            UpdateManager(requireContext(), app.updateServerRepository)
        }

        etServerUrl = view.findViewById(R.id.etServerUrl)
        tvCurrentVersion = view.findViewById(R.id.tvCurrentVersion)

        // Отображаем текущую версию
        try {
            val packageInfo = requireContext().packageManager.getPackageInfo(requireContext().packageName, 0)
            tvCurrentVersion.text = packageInfo.versionName
        } catch (e: PackageManager.NameNotFoundException) {
            tvCurrentVersion.text = "Неизвестно"
        }

        // Observe ViewModel
        observeViewModel()

        // Кнопка проверки обновлений
        view.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnCheckUpdate)
            .setOnClickListener {
                checkForUpdates()
            }

        // Кнопка сохранения
        view.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnSave)
            .setOnClickListener {
                saveSettings()
            }
    }
    
    private fun observeViewModel() {
        viewModel.serverUrl.observe(viewLifecycleOwner) { url ->
            etServerUrl.setText(url)
        }
        
        viewModel.saveResult.observe(viewLifecycleOwner) { result ->
            result?.let {
                when (it) {
                    is UpdateViewModel.SaveResult.Success -> {
                        Toast.makeText(requireContext(), it.message, Toast.LENGTH_SHORT).show()
                        viewModel.clearSaveResult()
                    }
                    is UpdateViewModel.SaveResult.Error -> {
                        Toast.makeText(requireContext(), it.message, Toast.LENGTH_SHORT).show()
                        viewModel.clearSaveResult()
                    }
                }
            }
        }
    }

    private fun saveSettings() {
        val serverUrl = etServerUrl.text?.toString()?.trim() ?: ""
        if (serverUrl.isNotEmpty()) {
            viewModel.saveServerUrl(serverUrl)
        } else {
            Toast.makeText(requireContext(), "Введите URL сервера", Toast.LENGTH_SHORT).show()
        }
    }

    private fun checkForUpdates() {
        val serverUrl = etServerUrl.text?.toString()?.trim() ?: ""
        if (serverUrl.isEmpty()) {
            Toast.makeText(requireContext(), "Сначала укажите URL сервера", Toast.LENGTH_SHORT).show()
            return
        }

        // Валидируем URL перед проверкой
        val validation = viewModel.validateServerUrl(serverUrl)
        if (!validation.isValid) {
            Toast.makeText(requireContext(), validation.errorMessage ?: "Некорректный URL", Toast.LENGTH_SHORT).show()
            return
        }

        // Сохраняем URL перед проверкой и обновляем UpdateManager
        lifecycleScope.launch {
            viewModel.saveServerUrl(serverUrl)
            // Пересоздаем UpdateManager с новым URL
            updateManager = UpdateManager(requireContext(), (requireActivity().application as GGApplication).updateServerRepository)
            
            requireActivity().runOnUiThread {
                Toast.makeText(requireContext(), "Проверка обновлений...", Toast.LENGTH_SHORT).show()
                
                updateManager.checkForUpdates { updateInfo ->
                    activity?.runOnUiThread {
                        if (updateInfo != null) {
                            // Показываем диалог обновления
                            val dialog = UpdateDialog(updateInfo,
                                onUpdateClick = {
                                    downloadAndInstallUpdate(updateInfo)
                                },
                                onCancelClick = {
                                    // Пользователь отменил
                                }
                            )
                            dialog.show(parentFragmentManager, "UpdateDialog")
                        } else {
                            Toast.makeText(requireContext(), "Обновления не найдены", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }

    private fun downloadAndInstallUpdate(updateInfo: UpdateManager.UpdateInfo) {
        updateManager.downloadUpdate(
            updateInfo,
            onProgress = { progress ->
                // Прогресс будет отображаться в диалоге
            },
            onComplete = { apkFile ->
                activity?.runOnUiThread {
                    if (apkFile != null) {
                        updateManager.installApk(apkFile)
                    } else {
                        Toast.makeText(requireContext(), "Ошибка загрузки обновления", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}

