package com.example.terminal

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.example.model.TerminalLine
import com.example.model.TerminalLineKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

class TerminalEngine(private val context: Context) {

    private val workDir: File = File(context.filesDir, "ahona_workspace").apply {
        if (!exists()) mkdirs()
    }

    private val _lines = MutableStateFlow(
        listOf(
            TerminalLine(
                text = "AHONA Terminal ready · cwd: ${workDir.name}",
                kind = TerminalLineKind.SYSTEM
            ),
            TerminalLine(
                text = "Use Android Shell for sh commands or Termux Runner for python / node / php.",
                kind = TerminalLineKind.SYSTEM
            )
        )
    )
    val lines: StateFlow<List<TerminalLine>> = _lines.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _lastExitCode = MutableStateFlow<Int?>(null)
    val lastExitCode: StateFlow<Int?> = _lastExitCode.asStateFlow()

    @Volatile
    private var activeProcess: Process? = null
    private var activeJob: Job? = null

    fun isTermuxInstalled(): Boolean = runCatching {
        context.packageManager.getPackageInfo("com.termux", PackageManager.GET_ACTIVITIES)
        true
    }.getOrDefault(false)

    fun workspaceDirectory(): File = workDir

    fun appendSystem(text: String) {
        appendLine(TerminalLine(text = text, kind = TerminalLineKind.SYSTEM))
    }

    fun clear() {
        _lastExitCode.value = null
        _lines.value = listOf(
            TerminalLine(text = "Terminal cleared · cwd: ${workDir.name}", kind = TerminalLineKind.SYSTEM)
        )
    }

    fun stopActive() {
        runCatching { activeProcess?.destroy() }
        activeProcess = null
        activeJob?.cancel()
        activeJob = null
        if (_isRunning.value) {
            _isRunning.value = false
            appendLine(TerminalLine(text = "[Process terminated by user]", kind = TerminalLineKind.SYSTEM))
        }
    }

    suspend fun runShellCommand(command: String): Int = withContext(Dispatchers.IO) {
        val clean = command.trim()
        if (clean.isEmpty()) return@withContext 0

        stopActive()
        _isRunning.value = true
        _lastExitCode.value = null
        appendLine(TerminalLine(text = "$ $clean", kind = TerminalLineKind.COMMAND))

        var exitCode = -1
        try {
            val pb = ProcessBuilder("sh", "-c", clean)
                .directory(workDir)
                .redirectErrorStream(false)
            val env = pb.environment()
            env["HOME"] = workDir.absolutePath
            env["TMPDIR"] = context.cacheDir.absolutePath

            val process = pb.start()
            activeProcess = process

            val stdoutJob = launch {
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        appendLine(TerminalLine(text = line.orEmpty(), kind = TerminalLineKind.STDOUT))
                    }
                }
            }
            val stderrJob = launch {
                BufferedReader(InputStreamReader(process.errorStream)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        appendLine(TerminalLine(text = line.orEmpty(), kind = TerminalLineKind.STDERR))
                    }
                }
            }

            exitCode = process.waitFor()
            stdoutJob.join()
            stderrJob.join()

            _lastExitCode.value = exitCode
            appendLine(
                TerminalLine(
                    text = "[exit $exitCode]",
                    kind = if (exitCode == 0) TerminalLineKind.SYSTEM else TerminalLineKind.STDERR
                )
            )
        } catch (e: CancellationException) {
            runCatching { activeProcess?.destroy() }
            throw e
        } catch (e: Exception) {
            appendLine(
                TerminalLine(
                    text = "Error: ${e.localizedMessage ?: e::class.simpleName}",
                    kind = TerminalLineKind.STDERR
                )
            )
            _lastExitCode.value = -1
        } finally {
            activeProcess = null
            _isRunning.value = false
        }
        exitCode
    }

    fun runViaTermux(rawCommand: String): Boolean {
        val clean = rawCommand.trim()
        if (clean.isEmpty()) return false
        appendLine(TerminalLine(text = "termux$ $clean", kind = TerminalLineKind.COMMAND))

        if (!isTermuxInstalled()) {
            appendLine(
                TerminalLine(
                    text = "Termux (com.termux) is not installed. Install Termux from F-Droid/GitHub to run python, node, or php natively.",
                    kind = TerminalLineKind.STDERR
                )
            )
            return false
        }

        val tokens = tokenizeCommand(clean)
        val firstToken = tokens.firstOrNull().orEmpty()
        val args = if (tokens.size > 1) tokens.drop(1).toTypedArray() else emptyArray()

        // Map common interpreters directly to Termux's standard usr/bin path
        val execPath = if (firstToken.startsWith("/")) {
            firstToken
        } else {
            val binary = when (firstToken.lowercase()) {
                "python", "python3", "py" -> "python3"
                "node", "nodejs" -> "node"
                "npm" -> "npm"
                "php" -> "php"
                "bash", "sh" -> "bash"
                else -> firstToken
            }
            "/data/data/com.termux/files/usr/bin/$binary"
        }

        return runCatching {
            val intent = Intent().apply {
                setClassName("com.termux", "com.termux.app.RunCommandService")
                action = "com.termux.RUN_COMMAND"
                putExtra("com.termux.RUN_COMMAND_PATH", execPath)
                if (args.isNotEmpty()) {
                    putExtra("com.termux.RUN_COMMAND_ARGUMENTS", args)
                }
                putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home")
                putExtra("com.termux.RUN_COMMAND_BACKGROUND", false)
                putExtra("com.termux.RUN_COMMAND_SESSION_ACTION", "0")
            }
            context.startService(intent)
            appendLine(
                TerminalLine(
                    text = "Dispatched to Termux: $execPath ${args.joinToString(" ")}",
                    kind = TerminalLineKind.SYSTEM
                )
            )
            appendLine(
                TerminalLine(
                    text = "Tip: Enable 'allow-external-apps = true' in ~/.termux/termux.properties and grant RUN_COMMAND if prompted.",
                    kind = TerminalLineKind.SYSTEM
                )
            )
            true
        }.getOrElse { err ->
            appendLine(
                TerminalLine(
                    text = "Termux dispatch failed: ${err.localizedMessage ?: "Permission denied or allow-external-apps disabled."}",
                    kind = TerminalLineKind.STDERR
                )
            )
            false
        }
    }

    fun buildRunCommandForFile(fileName: String, workspacePath: String?): Pair<com.example.model.TerminalMode, String> {
        val ext = fileName.substringAfterLast(".", "").lowercase()
        val path = workspacePath?.takeIf { it.isNotBlank() } ?: File(workDir, fileName).absolutePath
        return when (ext) {
            "py" -> com.example.model.TerminalMode.TERMUX to "python3 \"$path\""
            "js", "mjs" -> com.example.model.TerminalMode.TERMUX to "node \"$path\""
            "php" -> com.example.model.TerminalMode.TERMUX to "php \"$path\""
            "sh" -> com.example.model.TerminalMode.SHELL to "sh \"$path\""
            else -> com.example.model.TerminalMode.SHELL to "head -n 40 \"$path\""
        }
    }

    private fun tokenizeCommand(input: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuote: Char? = null
        for (ch in input) {
            when {
                inQuote != null -> {
                    if (ch == inQuote) inQuote = null else current.append(ch)
                }
                ch == '"' || ch == '\'' -> inQuote = ch
                ch.isWhitespace() -> {
                    if (current.isNotEmpty()) {
                        result.add(current.toString())
                        current.setLength(0)
                    }
                }
                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }

    private fun appendLine(line: TerminalLine) {
        _lines.update { prev ->
            (prev + line).takeLast(MAX_LINES)
        }
    }

    companion object {
        private const val MAX_LINES = 250
    }
}
