package com.kailashkhatiwada.kazo

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.system.exitProcess

/**
 * Global crash catcher: if anything ever crashes, Kazo shows a simple
 * screen with the exact error + stack trace (screenshot it / tap Copy),
 * instead of silently dying. The trace is also saved to last_crash.txt.
 */
object CrashCatcher {
    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val writer = StringWriter()
                throwable.printStackTrace(PrintWriter(writer))
                val report = buildString {
                    appendLine("Kazo crash report")
                    appendLine("Thread: ${thread.name}")
                    appendLine("Error: ${throwable.javaClass.name}: ${throwable.message}")
                    appendLine()
                    append(writer.toString())
                }
                runCatching {
                    File(appContext.filesDir, "last_crash.txt").writeText(report)
                }
                val intent = Intent(appContext, CrashActivity::class.java).apply {
                    putExtra(CrashActivity.EXTRA_REPORT, report.take(12000))
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TASK
                    )
                }
                appContext.startActivity(intent)
            } catch (_: Throwable) {
                // Never let the crash catcher itself crash the crash path.
                previous?.uncaughtException(thread, throwable)
            } finally {
                Process.killProcess(Process.myPid())
                exitProcess(10)
            }
        }
    }
}

class CrashActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val report = intent.getStringExtra(EXTRA_REPORT)
            ?: runCatching {
                File(filesDir, "last_crash.txt").readText()
            }.getOrDefault("Unknown error")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 48)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        root.addView(TextView(this).apply {
            text = "Kazo hit an error"
            textSize = 24f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = "Screenshot this screen or tap Copy and send it to the developer. " +
                "Tap Restart Kazo to go back to Home."
            textSize = 15f
            setPadding(0, 16, 0, 24)
        })
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        scroll.addView(TextView(this).apply {
            text = report
            textSize = 12f
            setTextIsSelectable(true)
        })
        root.addView(scroll)
        root.addView(Button(this).apply {
            text = "Copy error"
            setOnClickListener {
                val clipboard =
                    getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Kazo crash", report))
                Toast.makeText(this@CrashActivity, "Copied", Toast.LENGTH_SHORT).show()
            }
        })
        root.addView(Button(this).apply {
            text = "Restart Kazo"
            setOnClickListener {
                val intent = Intent(this@CrashActivity, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TASK
                    )
                }
                startActivity(intent)
                finish()
            }
        })
        setContentView(root)
    }

    companion object {
        const val EXTRA_REPORT = "crash_report"
    }
}
