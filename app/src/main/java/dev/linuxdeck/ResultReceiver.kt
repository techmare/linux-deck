package dev.linuxdeck

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Receives the output of background Termux commands. */
class ResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_ID, -1)
        val b = intent.getBundleExtra("result") ?: return
        val err = b.getInt("err", -1)
        val result = Termux.Result(
            stdout = b.getString("stdout", "") ?: "",
            stderr = b.getString("stderr", "") ?: "",
            exitCode = b.getInt("exitCode", -1),
            error = if (err != -1) b.getString("errmsg") else null
        )
        Termux.results.value = Termux.results.value + (id to result)
    }

    companion object { const val EXTRA_ID = "dev.linuxdeck.ID" }
}
