package com.personal.moneybook

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract as Documents
import android.provider.OpenableColumns

internal fun outputName(label: String, kind: String, timestamp: String): String {
    val safe = label.replace(Regex("""[\\/:*?"<>|\p{Cc}]"""), "_").trim().ifEmpty { "应用" }
    val extension = if (kind == "账单") "csv" else "zip"
    return "${safe}_${kind}_$timestamp.$extension"
}

internal fun Context.outputName(kind: String) =
    outputName(applicationInfo.loadLabel(packageManager).toString(),kind,stamp())

internal data class SavedFile(val name: String?, val location: String) {
    fun description() = "文件名称：\n"+(name ?: "提供程序未返回名称")+"\n\n存放位置：\n"+location
}

internal fun Context.savedFile(uri: Uri, folder: Boolean = false): SavedFile {
    val name = runCatching {
        contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrNull()
    val id = runCatching { Documents.getDocumentId(uri) }.getOrNull()
    if (uri.authority == "com.android.externalstorage.documents" && id != null && ':' in id) {
        val volume = id.substringBefore(':').let { if (it == "primary") "内部存储" else "存储卷 $it" }
        val path = id.substringAfter(':')
        val dir = if (folder) path else path.substringBeforeLast('/',"")
        return SavedFile(name ?: path.substringAfterLast('/'),"$volume/$dir".trimEnd('/')+"/")
    }
    val provider = runCatching {
        packageManager.resolveContentProvider(uri.authority.orEmpty(),0)?.loadLabel(packageManager)?.toString()
    }.getOrNull() ?: uri.authority.orEmpty()
    val segment = if (folder) name else if (Documents.isTreeUri(uri)) runCatching {
        savedFile(treeRoot(uri),true).name
    }.getOrNull() else null
    return SavedFile(name,listOfNotNull(provider,segment).joinToString("/")+"（无法确定完整路径）")
}

internal fun treeRoot(uri: Uri): Uri =
    Documents.buildDocumentUriUsingTree(uri,Documents.getTreeDocumentId(uri))
