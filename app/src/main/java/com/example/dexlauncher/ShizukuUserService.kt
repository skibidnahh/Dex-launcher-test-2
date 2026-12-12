package com.example.dexlauncher

import android.content.Context
import androidx.annotation.Keep
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.system.exitProcess

/**
 * Shizuku UserService chạy dưới quyền shell/ADB (UID 2000 hoặc root) để thực thi lệnh hệ thống.
 */
@Keep
class ShizukuUserService() : IShizukuService.Stub() {

    @Suppress("unused")
    @Keep
    constructor(context: Context) : this()

    override fun executeCommand(command: String?): Int {
        if (command.isNullOrBlank()) return -1
        return runCatching {
            val proc = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            proc.inputStream.bufferedReader().use { it.readText() }
            proc.waitFor()
        }.getOrDefault(-1)
    }

    override fun executeCommandWithOutput(command: String?): String {
        if (command.isNullOrBlank()) return "__EXIT:-1\nLệnh trống"
        return runCatching {
            val proc = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            val sb = StringBuilder()
            BufferedReader(InputStreamReader(proc.inputStream)).use { br ->
                var line = br.readLine()
                while (line != null) {
                    if (sb.isNotEmpty()) sb.append('\n')
                    sb.append(line)
                    line = br.readLine()
                }
            }
            val code = proc.waitFor()
            "__EXIT:$code\n$sb"
        }.getOrElse { e ->
            "__EXIT:-1\n${e.message ?: "Lỗi thực thi lệnh shell"}"
        }
    }

    override fun launchWindow(packageName: String?, left: Int, top: Int, right: Int, bottom: Int) {
        if (packageName.isNullOrBlank()) return
        executeCommand("monkey -p $packageName -c android.intent.category.LAUNCHER 1")
    }

    override fun resizeTask(taskId: Int, left: Int, top: Int, right: Int, bottom: Int) {
        if (taskId <= 0) return
        executeCommand("am task resize $taskId $left $top $right $bottom")
    }

    override fun setTaskWindowingMode(taskId: Int, windowingMode: Int) {
        if (taskId <= 0) return
        executeCommand("am task set-windowing-mode $taskId $windowingMode")
    }

    override fun closeTask(taskId: Int) {
        if (taskId <= 0) return
        executeCommand("am task remove $taskId")
    }

    override fun getRecentTasks(): String {
        return executeCommandWithOutput("dumpsys activity recents | head -n 60")
    }

    override fun destroy() {
        exitProcess(0)
    }
}
