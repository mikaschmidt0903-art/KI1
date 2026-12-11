package de.kiapp_1

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : Activity() {
    private lateinit var log: TextView
    private val component = "com.android.egg/.neko.NekoTile"
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == 1001) {
            if (grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED) activate()
            else append("Shizuku-Berechtigung abgelehnt.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 48, 32, 24) }
        root.addView(TextView(this).apply { text = "KI1 – Android-Komponenten"; textSize = 24f })
        root.addView(TextView(this).apply {
            text = "Versucht, die Neko-Kachel der Android-Easter-Egg-App zu aktivieren. Die Google-APK wird nicht verändert."
            textSize = 16f; setPadding(0, 20, 0, 24)
        })
        root.addView(Button(this).apply { text = "Shizuku-Status prüfen"; setOnClickListener { checkStatus() } })
        root.addView(Button(this).apply { text = "Neko-Kachel aktivieren"; setOnClickListener { requestOrActivate() } })
        root.addView(Button(this).apply { text = "Änderung rückgängig machen"; setOnClickListener { runShell("pm disable-user --user 0 $component") } })
        log = TextView(this).apply { textSize = 14f; setPadding(0, 20, 0, 0) }
        root.addView(log)
        setContentView(ScrollView(this).apply { addView(root) })
        checkStatus()
    }

    private fun append(message: String) { runOnUiThread { log.append("\n$message") } }

    private fun checkStatus() {
        val installed = try { packageManager.getPackageInfo("com.android.egg", 0); true } catch (_: Exception) { false }
        append("Easter Egg installiert: $installed")
        append("Shizuku verfügbar: ${Shizuku.pingBinder()}")
        if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED)
            runShell("pm list packages -d")
        else append("Shizuku starten und KI1 die Berechtigung erteilen.")
    }

    private fun requestOrActivate() {
        if (!Shizuku.pingBinder()) { append("Shizuku läuft nicht. Bitte starten."); return }
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) Shizuku.requestPermission(1001)
        else activate()
    }

    private fun activate() { runShell("pm enable --user 0 $component") }

    private fun runShell(command: String) {
        Thread {
            try {
                val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
                val output = BufferedReader(InputStreamReader(process.inputStream)).readText()
                val error = BufferedReader(InputStreamReader(process.errorStream)).readText()
                val code = process.waitFor()
                append("Befehl: $command\nExit-Code: $code\n$output$error")
                if (code == 0) append("Befehl erfolgreich. Kachel anschließend in den Schnelleinstellungen prüfen.")
            } catch (e: Exception) { append("Fehler: ${e.message}") }
        }.start()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        super.onDestroy()
    }
}
