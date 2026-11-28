package ir.hozoor.app

import android.app.ActivityManager
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.os.PowerManager
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.hozoor.app.ui.screens.AttendanceScreen
import ir.hozoor.app.ui.state.AttendanceViewModel
import ir.hozoor.app.ui.theme.HozoorExpressiveTheme
import java.util.Locale

class MainActivity : ComponentActivity() {

    /** قفل ریشه‌ای زبان فارسی و جهت RTL در سطح سیستم‌عامل اندروید تا هیچ دیالوگی روی گوشی ARM32 پرش LTR->RTL نداشته باشد */
    override fun attachBaseContext(newBase: Context) {
        val faLocale = Locale("fa", "IR")
        Locale.setDefault(faLocale)
        val config = Configuration(newBase.resources.configuration).apply {
            setLocale(faLocale)
            setLayoutDirection(faLocale)
        }
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        enableEdgeToEdge()
        val app = application as HozoorApplication
        setContent {
            val reduceMotion = remember {
                val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                am.isLowRamDevice || pm.isPowerSaveMode
            }
            val vm: AttendanceViewModel = viewModel(factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = AttendanceViewModel(app.engine) as T
            })
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDark = when (uiState.themeMode) {
                "dark" -> true
                "light" -> false
                else -> systemDark
            }
            HozoorExpressiveTheme(darkTheme = useDark, dynamicColor = uiState.dynamicColorEnabled, reduceMotion = reduceMotion) {
                AttendanceScreen(viewModel = vm, isDarkTheme = useDark)
            }
        }
    }
}
