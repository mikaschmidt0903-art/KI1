package de.kiapp_1

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import rikka.shizuku.Shizuku

class MainActivity : Activity() {
    private lateinit var log: TextView
    private val component = "com.android.egg/.neko.NekoTile"
    private val shizukuPackage = "moe.shizuku.privileged.api"
    private var commandService: ICommandService? = null
    private var serviceBound = false
    private var pendingCommand: String? = null
    private var autoPermissionAttempted = false
    private var setupOpenedAutomatically = false

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(this, CommandService::class.java))
            .daemon(false)
            .tag("KI1CommandServiceV2")
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            commandService = ICommandService.Stub.asInterface(service)
            serviceBound = true
            append("Shizuku-Befehlsdienst verbunden.")
            executePending()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            commandService = null
            serviceBound = false
            append("Shizuku-Verbindung getrennt.")
        }
    }

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == 1001) {
            if (grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                append("Shizuku-Berechtigung erteilt.")
                append("Du kannst jetzt die Neko-Kachel-Aktion starten.")
            } else {
                append("Berechtigung nicht erteilt. Du kannst sie über „Berechtigung erneut anfordern“ nochmals aufrufen.")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 40, 32, 28)
        }

        root.addView(TextView(this).apply {
            text = "KI1 – Android-Assistent"
            textSize = 25f
        })

        root.addView(TextView(this).apply {
            text = "Was ist Shizuku?\nShizuku ist eine zusätzliche Android-App. Sie ermöglicht anderen Apps nach deiner ausdrücklichen Freigabe, bestimmte Systembefehle mit ADB-Berechtigungen auszuführen. Dafür ist kein Root nötig. Shizuku muss aber zuerst gestartet werden – normalerweise über „Drahtloses Debugging“ in den Entwickleroptionen. Nach einem Neustart kann ein erneuter Start nötig sein.\n\nKI1 verändert nicht die Google-Easter-Egg-APK und fordert die Shizuku-Freigabe nur für die hier angezeigten Funktionen an."
            textSize = 16f
            setPadding(0, 18, 0, 18)
        })

        root.addView(Button(this).apply {
            text = "Shizuku öffnen / Einrichtung starten"
            setOnClickListener { openShizukuSetup() }
        })

        root.addView(Button(this).apply {
            text = "Berechtigung für KI1 anfordern"
            setOnClickListener { requestShizukuPermission(manual = true) }
        })

        root.addView(Button(this).apply {
            text = "Entwickleroptionen öffnen"
            setOnClickListener { openDeveloperSettings() }
        })

        root.addView(Button(this).apply {
            text = "Shizuku-Status prüfen"
            setOnClickListener { checkStatus() }
        })

        root.addView(TextView(this).apply {
            text = "Neko-Kachel"
            textSize = 20f
            setPadding(0, 24, 0, 8)
        })

        root.addView(TextView(this).apply {
            text = "Wenn Shizuku läuft und KI1 freigegeben ist, kann KI1 versuchen, die Neko-Komponente der Easter-Egg-App zu aktivieren. Ob diese Komponente auf deinem Android-System vorhanden ist, wird erst beim Ausführen bestätigt."
            textSize = 14f
            setPadding(0, 0, 0, 12)
        })

        root.addView(Button(this).apply {
            text = "Neko-Kachel aktivieren"
            setOnClickListener { requestShizukuPermission(manual = true, thenActivate = true) }
        })

        root.addView(Button(this).apply {
            text = "Änderung rückgängig machen"
            setOnClickListener { runShell("pm disable --user 0 $component") }
        })

        log = TextView(this).apply {
            textSize = 14f
            setPadding(0, 20, 0, 0)
        }
        root.addView(log)
        setContentView(ScrollView(this).apply { addView(root) })

        checkStatus()
        if (!Shizuku.pingBinder() && !setupOpenedAutomatically) {
            setupOpenedAutomatically = true
            append("Shizuku ist noch nicht gestartet. Öffne Shizuku zur Einrichtung …")
            openShizukuSetup()
        }
    }

    override fun onResume() {
        super.onResume()
        if (Shizuku.pingBinder()) {
            append("Shizuku ist verbunden.")
            requestShizukuPermission(manual = false)
        }
    }

    private fun append(message: String) {
        runOnUiThread { log.append("\n$message") }
    }

    private fun checkStatus() {
        val installed = try {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo("com.android.egg", 0)
            true
        } catch (_: Exception) {
            false
        }
        append("Google-Easter-Egg installiert: $installed")
        append("Shizuku verbunden: ${Shizuku.pingBinder()}")
        if (Shizuku.pingBinder()) {
            val granted = Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
            append("KI1-Berechtigung erteilt: $granted")
            if (!granted) append("Die Shizuku-Freigabe wird angefordert.")
        } else {
            append("Shizuku läuft nicht. Bitte in Shizuku den Start über Drahtloses Debugging abschließen.")
        }
    }

    private fun requestShizukuPermission(manual: Boolean, thenActivate: Boolean = false) {
        if (!Shizuku.pingBinder()) {
            append("Shizuku ist noch nicht verbunden. Shizuku wird geöffnet.")
            openShizukuSetup()
            return
        }

        if (Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            append("KI1 besitzt bereits die Shizuku-Freigabe.")
            if (thenActivate) activate()
            return
        }

        if (manual || !autoPermissionAttempted) {
            autoPermissionAttempted = true
            try {
                append("Öffne die Shizuku-Berechtigungsabfrage …")
                Shizuku.requestPermission(1001)
                if (thenActivate) append("Nach der Freigabe bitte „Neko-Kachel aktivieren“ erneut antippen.")
            } catch (e: Exception) {
                append("Berechtigungsabfrage fehlgeschlagen: ${e.message}")
            }
        }
    }

    private fun openShizukuSetup() {
        try {
            val launchIntent = packageManager.getLaunchIntentForPackage(shizukuPackage)
            if (launchIntent != null) {
                startActivity(launchIntent)
            } else {
                append("Shizuku ist nicht installiert. Öffne die offizielle Projektseite.")
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/")))
            }
        } catch (e: Exception) {
            append("Shizuku konnte nicht geöffnet werden: ${e.message}")
        }
    }

    private fun openDeveloperSettings() {
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun activate() {
        runShell("pm enable --user 0 $component")
    }

    private fun runShell(command: String) {
        if (!Shizuku.pingBinder()) {
            append("Shizuku ist nicht verbunden. Bitte zuerst einrichten.")
            openShizukuSetup()
            return
        }
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            append("KI1 hat noch keine Shizuku-Freigabe.")
            requestShizukuPermission(manual = true)
            return
        }
        pendingCommand = command
        if (commandService != null) {
            executePending()
        } else if (!serviceBound) {
            try {
                Shizuku.bindUserService(userServiceArgs, serviceConnection)
                append("Verbinde Shizuku-Befehlsdienst …")
            } catch (e: Exception) {
                append("Shizuku-Dienst konnte nicht gestartet werden: ${e.message}")
            }
        }
    }

    private fun executePending() {
        val command = pendingCommand ?: return
        val service = commandService ?: return
        pendingCommand = null
        Thread {
            try {
                append("Befehl: $command\n${service.execute(command)}")
            } catch (e: Exception) {
                append("Befehlsfehler: ${e.message}")
            }
        }.start()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        if (serviceBound) {
            try {
                Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
            } catch (_: Exception) {
            }
        }
        super.onDestroy()
    }
}
