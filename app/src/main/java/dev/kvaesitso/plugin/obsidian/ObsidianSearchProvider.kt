package dev.kvaesitso.plugin.obsidian

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.database.getStringOrNull
import de.mm20.launcher2.plugin.config.QueryPluginConfig
import de.mm20.launcher2.plugin.config.StorageStrategy
import de.mm20.launcher2.sdk.PluginState
import de.mm20.launcher2.sdk.base.GetParams
import de.mm20.launcher2.sdk.base.SearchParams
import de.mm20.launcher2.sdk.files.File
import de.mm20.launcher2.sdk.files.FileProvider
import de.mm20.launcher2.search.file.FileMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.net.URLEncoder

class ObsidianSearchProvider : FileProvider(
    QueryPluginConfig(
        storageStrategy = StorageStrategy.StoreReference,
    )
) {

    override suspend fun search(query: String, params: SearchParams): List<File> {
        val q = query.trim().lowercase()
        if (q.length < 2) return emptyList()
        val context = context ?: return emptyList()
        val vaults = VaultStore(context).getVaults()
        if (vaults.isEmpty()) return emptyList()
        val budget = SearchBudget()
        val results = mutableListOf<File>()
        for (treeUri in vaults) {
            ensureActive()
            if (results.size >= budget.maxResults) break
            searchVault(context, treeUri, q, budget, results)
        }
        return results
    }

    override suspend fun get(id: String, params: GetParams): File? {
        val context = context ?: return null
        return withContext(Dispatchers.IO) {
            val separator = id.indexOf(ID_SEPARATOR)
            if (separator <= 0) return@withContext null
            val treeUri = Uri.parse(id.substring(0, separator))
            val docId = id.substring(separator + 1)
            val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val cursor = try {
                context.contentResolver.query(documentUri, PROJECTION, null, null, null)
            } catch (e: Exception) {
                null
            } ?: return@withContext null
            cursor.use {
                if (!it.moveToNext()) return@withContext null
                val fileName = it.getStringOrNull(1) ?: return@withContext null
                if (!fileName.endsWith(MARKDOWN_EXTENSION, ignoreCase = true)) return@withContext null
                val size = it.getLong(3)
                val vaultName = queryVaultName(context, treeUri)
                val path = if (docId.contains(':')) docId.substringAfter(':') else fileName
                buildFile(treeUri, docId, vaultName, path, fileName, size)
            }
        }
    }

    override suspend fun getPluginState(): PluginState {
        val context = context ?: return PluginState.SetupRequired(
            setupActivity = Intent(),
            message = null,
        )
        val vaultCount = VaultStore(context).getVaults().size
        if (vaultCount == 0) {
            return PluginState.SetupRequired(
                setupActivity = Intent(context, SettingsActivity::class.java),
                message = context.getString(R.string.plugin_state_setup_required),
            )
        }
        return PluginState.Ready(
            context.resources.getQuantityString(R.plurals.plugin_state_ready, vaultCount, vaultCount)
        )
    }

    private suspend fun searchVault(
        context: android.content.Context,
        treeUri: Uri,
        query: String,
        budget: SearchBudget,
        results: MutableList<File>,
    ) = withContext(Dispatchers.IO) {
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        val vaultName = queryVaultName(context, treeUri)
        walk(context, treeUri, rootId, vaultName, "", query, budget, results, 0)
    }

    private suspend fun walk(
        context: android.content.Context,
        treeUri: Uri,
        docId: String,
        vaultName: String?,
        path: String,
        query: String,
        budget: SearchBudget,
        results: MutableList<File>,
        depth: Int,
    ) {
        if (depth > MAX_DEPTH ||
            results.size >= budget.maxResults ||
            budget.visited >= budget.maxVisited
        ) return
        ensureActive()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        val cursor = try {
            context.contentResolver.query(childrenUri, PROJECTION, null, null, null)
        } catch (e: Exception) {
            return
        } ?: return
        cursor.use {
            while (it.moveToNext()) {
                if (results.size >= budget.maxResults || budget.visited >= budget.maxVisited) return
                budget.visited++
                val childId = it.getString(0)
                val name = it.getStringOrNull(1) ?: continue
                val mimeType = it.getStringOrNull(2).orEmpty()
                val size = it.getLong(3)
                if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                    if (name.startsWith(".")) continue
                    val childPath = if (path.isEmpty()) name else "$path/$name"
                    walk(context, treeUri, childId, vaultName, childPath, query, budget, results, depth + 1)
                } else if (name.endsWith(MARKDOWN_EXTENSION, ignoreCase = true)) {
                    val notePath = if (path.isEmpty()) name else "$path/$name"
                    val matchesByName = name.removeSuffix(MARKDOWN_EXTENSION)
                        .contains(query, ignoreCase = true)
                    val matchesByContent = !matchesByName &&
                            budget.contentScanned < budget.maxContentScanned &&
                            size in 1..MAX_CONTENT_SCAN_SIZE &&
                            contentMatches(context, treeUri, childId, query, budget)
                    if (matchesByName || matchesByContent) {
                        results.add(buildFile(treeUri, childId, vaultName, notePath, name, size))
                    }
                }
            }
        }
    }

    private fun contentMatches(
        context: android.content.Context,
        treeUri: Uri,
        docId: String,
        query: String,
        budget: SearchBudget,
    ): Boolean {
        budget.contentScanned++
        val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        return try {
            context.contentResolver.openInputStream(documentUri)?.use { input ->
                val text = input.readBytes().toString(Charsets.UTF_8)
                text.lowercase().contains(query)
            } ?: false
        } catch (e: Exception) {
            false
        }
    }

    private fun queryVaultName(context: android.content.Context, treeUri: Uri): String? {
        return try {
            val rootId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId)
            context.contentResolver.query(
                rootUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null
            )?.use {
                if (it.moveToNext()) it.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun buildFile(
        treeUri: Uri,
        docId: String,
        vaultName: String?,
        path: String,
        fileName: String,
        size: Long,
    ): File {
        val notePath = path.removeSuffix(MARKDOWN_EXTENSION)
        val openUri = if (vaultName != null) {
            val fileParam = notePath.split("/").joinToString("/") { encode(it) }
            Uri.parse("obsidian://open?vault=${encode(vaultName)}&file=$fileParam")
        } else {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        }
        return File(
            id = "$treeUri$ID_SEPARATOR$docId",
            uri = openUri,
            displayName = fileName.removeSuffix(MARKDOWN_EXTENSION),
            mimeType = MARKDOWN_MIME_TYPE,
            size = size.coerceAtLeast(0),
            path = path,
            isDirectory = false,
            metadata = FileMetadata(
                appName = OBSIDIAN_APP_NAME,
                appPackageName = OBSIDIAN_PACKAGE_NAME,
            ),
        )
    }

    private fun encode(value: String): String {
        return URLEncoder.encode(value, "UTF-8")
    }

    private class SearchBudget {
        var visited = 0
        var contentScanned = 0
        val maxResults = 25
        val maxVisited = 4000
        val maxContentScanned = 300
    }

    companion object {
        private const val ID_SEPARATOR = "|"
        private const val MARKDOWN_EXTENSION = ".md"
        private const val MARKDOWN_MIME_TYPE = "text/markdown"
        private const val OBSIDIAN_APP_NAME = "Obsidian"
        private const val OBSIDIAN_PACKAGE_NAME = "md.obsidian"
        private const val MAX_CONTENT_SCAN_SIZE = 512L * 1024L
        private const val MAX_DEPTH = 16

        private val PROJECTION = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
        )
    }
}
