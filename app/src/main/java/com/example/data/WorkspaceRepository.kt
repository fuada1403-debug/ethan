package com.example.data

import android.content.Context
import com.example.model.WorkspaceFile
import java.io.File

class WorkspaceRepository(context: Context) {
    private val rootDir: File = File(context.filesDir, "ahona_workspace").apply {
        if (!exists()) mkdirs()
    }

    fun listFiles(): List<WorkspaceFile> {
        return rootDir.listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                val preview = runCatching {
                    file.readText().take(180).replace("\n", " ")
                }.getOrDefault("")
                WorkspaceFile(
                    name = file.name,
                    path = file.absolutePath,
                    sizeBytes = file.length(),
                    modifiedMs = file.lastModified(),
                    contentPreview = preview
                )
            }.orEmpty()
    }

    fun readFile(fileName: String): Result<String> = runCatching {
        val safe = sanitizeFileName(fileName)
        File(rootDir, safe).readText()
    }

    fun writeFile(fileName: String, content: String): Result<WorkspaceFile> = runCatching {
        val safe = sanitizeFileName(fileName)
        val target = File(rootDir, safe)
        target.writeText(content)
        WorkspaceFile(
            name = target.name,
            path = target.absolutePath,
            sizeBytes = target.length(),
            modifiedMs = target.lastModified(),
            contentPreview = content.take(180).replace("\n", " ")
        )
    }

    fun renameFile(oldName: String, newName: String): Result<WorkspaceFile> = runCatching {
        val safeOld = sanitizeFileName(oldName)
        val safeNew = sanitizeFileName(newName)
        val source = File(rootDir, safeOld)
        val dest = File(rootDir, safeNew)
        require(source.exists()) { "File not found: $safeOld" }
        require(!dest.exists()) { "A file named $safeNew already exists." }
        check(source.renameTo(dest)) { "Could not rename file." }
        val preview = dest.readText().take(180).replace("\n", " ")
        WorkspaceFile(
            name = dest.name,
            path = dest.absolutePath,
            sizeBytes = dest.length(),
            modifiedMs = dest.lastModified(),
            contentPreview = preview
        )
    }

    fun deleteFile(fileName: String): Boolean {
        val safe = sanitizeFileName(fileName)
        val file = File(rootDir, safe)
        return file.exists() && file.delete()
    }

    fun sanitizeFileName(raw: String): String {
        val trimmed = raw.trim().ifBlank { "ahona_script.txt" }
        val noTraversal = trimmed
            .replace("\\", "/")
            .substringAfterLast("/")
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return noTraversal.trim('.').ifBlank { "ahona_script.txt" }
    }
}
