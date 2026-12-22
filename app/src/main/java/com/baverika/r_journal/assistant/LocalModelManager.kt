package com.baverika.r_journal.assistant

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

enum class ModelLifecycleState {
    IMPORTED,
    FORMAT_VALIDATED,
    RUNTIME_COMPATIBLE,
    READY,
    FAILED
}

data class ImportedModelInfo(
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long,
    val state: ModelLifecycleState,
    val statusMessage: String
)

/**
 * Manages local model file import and lifecycle validation independently from inference.
 * Never activates a model automatically upon import.
 */
class LocalModelManager(private val context: Context) {

    private val modelsDir: File
        get() = File(context.filesDir, "models").apply {
            if (!exists()) mkdirs()
        }

    fun listImportedModels(): List<ImportedModelInfo> {
        val files = modelsDir.listFiles()?.filter { it.isFile } ?: return emptyList()
        return files.map { file -> evaluateModelFile(file) }
    }

    fun importModelFromUri(uri: Uri): Result<ImportedModelInfo> {
        return try {
            val fileName = resolveFileName(uri) ?: "imported_model_${System.currentTimeMillis()}"
            val targetFile = File(modelsDir, fileName)

            context.contentResolver.openInputStream(uri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return Result.failure(IllegalStateException("Unable to read selected file."))

            Result.success(evaluateModelFile(targetFile))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun deleteModel(fileName: String): Boolean {
        val target = File(modelsDir, fileName)
        return target.exists() && target.delete()
    }

    private fun evaluateModelFile(file: File): ImportedModelInfo {
        val ext = file.extension.lowercase()
        val supportedExtensions = setOf("onnx", "bin", "zip")

        if (file.length() == 0L) {
            return ImportedModelInfo(
                fileName = file.name,
                filePath = file.absolutePath,
                sizeBytes = 0L,
                state = ModelLifecycleState.FAILED,
                statusMessage = "File is empty."
            )
        }

        if (ext !in supportedExtensions) {
            return ImportedModelInfo(
                fileName = file.name,
                filePath = file.absolutePath,
                sizeBytes = file.length(),
                state = ModelLifecycleState.FAILED,
                statusMessage = "Unsupported format '.$ext'. Expected .onnx, .bin, or .zip."
            )
        }

        // Format is recognized, but no unverified inference runtime is bundled yet.
        return ImportedModelInfo(
            fileName = file.name,
            filePath = file.absolutePath,
            sizeBytes = file.length(),
            state = ModelLifecycleState.FORMAT_VALIDATED,
            statusMessage = "Format validated (.$ext). Inference runtime not yet attached; using built-in offline engine."
        )
    }

    private fun resolveFileName(uri: Uri): String? {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex >= 0 && cursor.moveToFirst()) {
                return cursor.getString(nameIndex)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}
