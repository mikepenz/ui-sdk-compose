package com.mikepenz.uisdk.components.fileinput

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle

/** Invisible host of the system picker, so that the app's own activity needs no wiring. */
internal class FilePickerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return
        @Suppress("DEPRECATION")
        val pick = intent.getParcelableExtra<Intent>(PICK)
        try {
            startActivityForResult(checkNotNull(pick), 1)
        } catch (_: android.content.ActivityNotFoundException) {
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        // The callback is gone after process death; the pick is then dropped.
        if (resultCode == RESULT_OK && data != null) pending?.invoke(data)
        pending = null
        finish()
    }

    companion object {
        private const val PICK = "pick"
        private var pending: ((Intent) -> Unit)? = null

        fun start(context: Context, pick: Intent, onResult: (Intent) -> Unit) {
            pending = onResult
            val host = Intent(context, FilePickerActivity::class.java).putExtra(PICK, pick)
            if (context.activity() == null) host.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(host)
        }
    }
}
