package ir.hozoor.app

import android.app.Application
import uniffi.hozoor_core.AttendanceEngine
import java.io.File
import java.util.Locale

class HozoorApplication : Application() {
    lateinit var engine: AttendanceEngine
        private set

    override fun onCreate() {
        super.onCreate()
        Locale.setDefault(Locale("fa", "IR"))
        engine = AttendanceEngine(File(filesDir, "hozoor_attendance.db").absolutePath)
    }
}
