package de.kiapp_1

import android.app.Activity
import android.content.ComponentName
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import rikka.shizuku.Shizuku

class MainActivity : Activity() {
    private lateinit var log: TextView
    private val component = "com.android.egg/.neko.NekoTile"
    private var commandService: ICommandService? = null
    private var serviceBound = false
    private var pendingCommand: String? = null
    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(this, CommandService::class.java))
            .daemon(false)
            .tag("KI1CommandService")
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
            if (grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED) activate()
            else append("Shizuku-Berechtigung abgelehnt.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 48, 32, 24)
        }
        root.addView(TextView(this).apply {
            text = "KI1 – Android-Komponenten"
            textSize = 24f
        })
        root.addView(TextView(this).apply {
            text = "Versucht, die Neko-Kachel der Android-Easter-Egg-App zu aktivieren. Die Google-APK wird nicht verändert."
            textSize = 16f
            setPadding(0, 20, 0, 24)
        })
        root.addView(Button(this).apply {
            text = "Shizuku-Status prüfen"
            setOnClickListener { checkStatus() }
        })
        root.addView(Button(this).apply {
            text = "Neko-Kachel aktivieren"
            setOnClickListener { requestOrActivate() }
        })
        root.addView(Button(this).apply {
            text = "Änderung rückgängig machen"
            setOnClickListener { runShell("pm disable-user --user 0 $component") }
        })
        log = TextView(this).apply {
            textSize = 14f
            setPadding(0, 20, 0, 0)
        }
        root.addView(log)
        setContentView(ScrollView(this).apply { addView(root) })
        checkStatus()
    }

    private fun append(message: String) {
        runOnUiThread { log.append("\n$message") }
    }

    private fun checkStatus() {
        val installed = try {
            packageManager.getPackageInfo("com.android.egg", 0)
            true
        } catch (_: Exception) {
            false
        }
        append("Easter Egg installiert: $installed")
        append("Shizuku verfügbar: ${Shizuku.pingBinder()}")
        if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            runShell("pm list packages -d")
        } else {
            append("Shizuku starten und KI1 die Berechtigung erteilen.")
        }
    }

    private fun requestOrActivate() {
        if (!Shizuku.pingBinder()) {
            append("Shizuku läuft nicht. Bitte starten.")
            return
        }
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(1001)
        } else {
            activate()
        }
    }

    private fun activate() {
        runShell("pm enable --user 0 $component")
    }

    private fun runShell(command: String) {
        if (!Shizuku.pingBinder()) {
            append("Shizuku ist nicht verbunden.")
            return
        }
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            append("Keine Shizuku-Berechtigung. Bitte zuerst die Berechtigung erteilen.")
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
