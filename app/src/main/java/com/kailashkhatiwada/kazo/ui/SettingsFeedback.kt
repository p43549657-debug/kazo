package com.kailashkhatiwada.kazo.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.kailashkhatiwada.kazo.BuildConfig

internal fun launchFeedbackEmail(context: Context) {
    runCatching {
        context.startActivity(
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://github.com/p43549657-debug/kazo/issues")
            ).apply {
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "Kazo feedback (v${BuildConfig.VERSION_NAME})"
                )
            }
        )
    }.onFailure {
        Toast.makeText(context, "No email app found", Toast.LENGTH_SHORT).show()
    }
}
