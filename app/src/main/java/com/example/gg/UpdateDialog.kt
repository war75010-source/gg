package com.example.gg

import android.app.AlertDialog
import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.DialogFragment

class UpdateDialog(
    private val updateInfo: UpdateManager.UpdateInfo,
    private val onUpdateClick: () -> Unit,
    private val onCancelClick: () -> Unit
) : DialogFragment() {

    private var progressBar: ProgressBar? = null
    private var tvProgress: TextView? = null
    private var btnUpdate: Button? = null
    private var btnCancel: Button? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val builder = AlertDialog.Builder(requireContext())
        val inflater = LayoutInflater.from(requireContext())
        val view = inflater.inflate(R.layout.dialog_update, null)

        val tvVersion = view.findViewById<TextView>(R.id.tvUpdateVersion)
        val tvDescription = view.findViewById<TextView>(R.id.tvUpdateDescription)
        progressBar = view.findViewById(R.id.progressBar)
        tvProgress = view.findViewById(R.id.tvProgress)
        btnUpdate = view.findViewById(R.id.btnUpdate)
        btnCancel = view.findViewById(R.id.btnCancel)

        tvVersion.text = "Версия: ${updateInfo.versionName}"
        tvDescription.text = updateInfo.description ?: "Доступна новая версия приложения"

        btnUpdate?.setOnClickListener {
            onUpdateClick()
            showProgress(true)
        }

        btnCancel?.setOnClickListener {
            if (updateInfo.forceUpdate) {
                // Принудительное обновление - не даем закрыть
                return@setOnClickListener
            }
            onCancelClick()
            dismiss()
        }

        // Если принудительное обновление, скрываем кнопку отмены
        if (updateInfo.forceUpdate) {
            btnCancel?.visibility = View.GONE
        }

        builder.setView(view)
        builder.setCancelable(!updateInfo.forceUpdate)
        
        return builder.create()
    }

    fun updateProgress(progress: Int) {
        progressBar?.progress = progress
        tvProgress?.text = "$progress%"
    }

    fun showProgress(show: Boolean) {
        progressBar?.visibility = if (show) View.VISIBLE else View.GONE
        tvProgress?.visibility = if (show) View.VISIBLE else View.GONE
        btnUpdate?.isEnabled = !show
    }
}

