package dev.kvaesitso.plugin.obsidian

import android.content.Context
import android.net.Uri

class VaultStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getVaults(): Set<Uri> {
        return prefs.getStringSet(KEY_VAULTS, emptySet()).orEmpty()
            .map { Uri.parse(it) }
            .toSet()
    }

    fun addVault(treeUri: Uri) {
        val current = prefs.getStringSet(KEY_VAULTS, emptySet()).orEmpty().toMutableSet()
        current.add(treeUri.toString())
        prefs.edit().putStringSet(KEY_VAULTS, current).apply()
    }

    fun removeVault(treeUri: Uri) {
        val current = prefs.getStringSet(KEY_VAULTS, emptySet()).orEmpty().toMutableSet()
        current.remove(treeUri.toString())
        prefs.edit().putStringSet(KEY_VAULTS, current).apply()
    }

    companion object {
        private const val PREFS_NAME = "obsidian_vaults"
        private const val KEY_VAULTS = "tree_uris"
    }
}
