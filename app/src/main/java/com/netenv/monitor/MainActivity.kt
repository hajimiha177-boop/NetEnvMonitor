package com.netenv.monitor

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.netenv.monitor.ui.NetEnvScreen
import com.netenv.monitor.ui.NetEnvViewModel
import com.netenv.monitor.ui.theme.NetEnvTheme

class MainActivity : ComponentActivity() {
    private val viewModel: NetEnvViewModel by viewModels()

    private val phonePermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshLocalOnly()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        maybeRequestPhonePermission()
        setContent {
            NetEnvTheme {
                NetEnvScreen(
                    viewModel = viewModel,
                    onCopyReport = { text ->
                        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("网境通检测报告", text))
                        viewModel.markCopied()
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshLocalOnly()
    }

    private fun maybeRequestPhonePermission() {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            phonePermission.launch(Manifest.permission.READ_PHONE_STATE)
        }
    }
}
