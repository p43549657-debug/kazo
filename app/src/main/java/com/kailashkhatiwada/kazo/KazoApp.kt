package com.kailashkhatiwada.kazo

import android.app.Application
import android.content.Intent
import com.kailashkhatiwada.kazo.data.ExtractorRepo
import com.kailashkhatiwada.kazo.player.PlayerController
import java.io.PrintWriter
import java.io.StringWriter

class KazoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        installCrashCatcher()
        ExtractorRepo.init(this)
        PlayerController.init(this)
    }

    /** Show the full stack trace on screen so errors can be copied and
     *  reported, instead of the app just disappearing. */
    private fun installCrashCatcher() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val intent = Intent(this, CrashActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK,
                    )
                    putExtra(CrashActivity.EXTRA_TRACE, sw.toString())
                }
                startActivity(intent)
            } catch (e: Exception) {
                previous?.uncaughtException(thread, throwable)
            } finally {
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }
    }
}
