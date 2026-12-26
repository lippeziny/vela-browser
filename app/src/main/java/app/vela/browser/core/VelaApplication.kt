// language: Kotlin, file: VelaApplication.kt
package app.vela.browser.core

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class VelaApplication : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        Diagnostics.installCrashHandler(this)
        Diagnostics.dumpPreviousExit(this)
        Diagnostics.log(this, "Application.onCreate start")
        graph = AppGraph(this)
        Diagnostics.log(this, "AppGraph created")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(
                NotificationChannel("vela_media", "Reprodução de mídia", NotificationManager.IMPORTANCE_LOW)
            )
            nm?.createNotificationChannel(
                NotificationChannel("vela_downloads", "Downloads", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }
}
