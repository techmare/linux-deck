package dev.linuxdeck

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.atomic.AtomicInteger

object Termux {
    const val PKG = "com.termux"
    const val X11_PKG = "com.termux.x11"
    const val PERMISSION = "com.termux.permission.RUN_COMMAND"
    private const val BASH = "/data/data/com.termux/files/usr/bin/bash"
    private const val HOME = "/data/data/com.termux/files/home"

    /** One-liner the user pastes into Termux once so other apps may send it commands. */
    const val ENABLE_CMD =
        "mkdir -p ~/.termux && (grep -q '^allow-external-apps' ~/.termux/termux.properties 2>/dev/null " +
            "&& sed -i 's/^allow-external-apps.*/allow-external-apps = true/' ~/.termux/termux.properties " +
            "|| echo 'allow-external-apps = true' >> ~/.termux/termux.properties) && termux-reload-settings && echo OK"

    /**
     * Writes the script to ~/.linuxdeck/bin/<name>.sh then exec's it, so the running
     * process command line is just the file path (keeps pkill/pgrep from matching itself).
     */
    private const val BOOT =
        "d=\"\$HOME/.linuxdeck/bin\"; mkdir -p \"\$d\"; printf '%s' \"\$2\" > \"\$d/\$1.sh\"; " +
            "chmod +x \"\$d/\$1.sh\"; n=\"\$1\"; shift 2; exec bash \"\$d/\$n.sh\" \"\$@\""

    /** Results of background commands, by request id. */
    val results = MutableStateFlow<Map<Int, Result>>(emptyMap())
    private val ids = AtomicInteger(100)

    data class Result(val stdout: String, val stderr: String, val exitCode: Int, val error: String?)

    fun installed(ctx: Context, pkg: String): Boolean = try {
        ctx.packageManager.getPackageInfo(pkg, 0); true
    } catch (e: PackageManager.NameNotFoundException) { false }

    fun hasPermission(ctx: Context) =
        ctx.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    /**
     * Runs an asset script in Termux.
     * @param background true = hidden task (result comes back); false = opens a Termux session.
     * @return request id for background runs, or -1 when it failed to send.
     */
    fun run(ctx: Context, script: String, args: List<String> = emptyList(), background: Boolean): Int {
        val text = ctx.assets.open("$script.sh").bufferedReader().use { it.readText() }
        val id = ids.incrementAndGet()
        val intent = Intent("com.termux.RUN_COMMAND").apply {
            component = ComponentName(PKG, "com.termux.app.RunCommandService")
            putExtra("com.termux.RUN_COMMAND_PATH", BASH)
            putExtra(
                "com.termux.RUN_COMMAND_ARGUMENTS",
                (listOf("-c", BOOT, "linuxdeck", script, text) + args).toTypedArray()
            )
            putExtra("com.termux.RUN_COMMAND_WORKDIR", HOME)
            putExtra("com.termux.RUN_COMMAND_BACKGROUND", background)
            putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0")
            putExtra("com.termux.RUN_COMMAND_COMMAND_LABEL", "Linux Deck: $script")
            if (background) {
                val back = Intent(ctx, ResultReceiver::class.java).putExtra(ResultReceiver.EXTRA_ID, id)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                putExtra(
                    "com.termux.RUN_COMMAND_PENDING_INTENT",
                    PendingIntent.getBroadcast(ctx, id, back, flags)
                )
            }
        }
        return try {
            try {
                ctx.startService(intent)
            } catch (e: IllegalStateException) {
                ctx.startForegroundService(intent)
            }
            id
        } catch (e: Exception) {
            -1
        }
    }

    fun openTermux(ctx: Context) = launch(ctx, PKG)
    fun openX11(ctx: Context) = launch(ctx, X11_PKG)

    private fun launch(ctx: Context, pkg: String): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        return true
    }
}
