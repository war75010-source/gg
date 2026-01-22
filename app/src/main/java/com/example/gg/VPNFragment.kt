package com.example.gg

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.google.android.material.textfield.TextInputEditText

class VPNFragment : Fragment() {

    private lateinit var etVpnServer: TextInputEditText
    private lateinit var etVpnPort: TextInputEditText
    private lateinit var prefs: SharedPreferences

    companion object {
        private const val PREFS = "gg_prefs"
        private const val KEY_VPN_SERVER = "vpn_server"
        private const val KEY_VPN_PORT = "vpn_port"
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_vpn, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        prefs = requireContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        etVpnServer = view.findViewById(R.id.etVpnServer)
        etVpnPort = view.findViewById(R.id.etVpnPort)

        // Загружаем сохраненные настройки
        val savedServer = prefs.getString(KEY_VPN_SERVER, null)
        val savedPort = prefs.getString(KEY_VPN_PORT, null)

        if (savedServer != null) {
            etVpnServer.setText(savedServer)
        }
        if (savedPort != null) {
            etVpnPort.setText(savedPort)
        }

        // Кнопка сохранения
        view.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnSaveVpn)
            .setOnClickListener {
                saveVpnSettings()
            }
    }

    private fun saveVpnSettings() {
        val server = etVpnServer.text?.toString()?.trim() ?: ""
        val port = etVpnPort.text?.toString()?.trim() ?: ""

        if (server.isNotEmpty() && port.isNotEmpty()) {
            prefs.edit()
                .putString(KEY_VPN_SERVER, server)
                .putString(KEY_VPN_PORT, port)
                .apply()

            Toast.makeText(requireContext(), getString(R.string.settings_saved), Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(requireContext(), "Заполните все поля", Toast.LENGTH_SHORT).show()
        }
    }
}

