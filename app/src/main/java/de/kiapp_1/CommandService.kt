package de.kiapp_1

import android.os.Binder
import java.io.BufferedReader
import java.io.InputStreamReader

class CommandService : ICommandService.Stub() {
    override fun execute(command: String): String {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val output = BufferedReader(InputStreamReader(process.inputStream)).readText()
            val error = BufferedReader(InputStreamReader(process.errorStream)).readText()
            val code = process.waitFor()
            "Exit-Code: $code\n$output$error"
        } catch (e: Exception) {
            "Ausführungsfehler: ${e.message}"
        }
    }

    override fun destroy() {
        System.exit(0)
    }
}
