package dev.kvaesitso.plugin.obsidian

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {

    private lateinit var vaultStore: VaultStore
    private lateinit var vaultList: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        vaultStore = VaultStore(this)

        val padding = dp(16)
        val title = TextView(this).apply {
            text = getString(R.string.settings_title)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setPadding(padding, padding, padding, dp(8))
        }
        val description = TextView(this).apply {
            text = getString(R.string.settings_description)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(padding, 0, padding, padding)
        }
        val addButton = Button(this).apply {
            text = getString(R.string.add_vault)
            setOnClickListener { pickVault() }
        }
        val addButtonContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(padding, 0, padding, padding)
            addView(addButton, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ))
        }
        vaultList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, 0, padding, padding)
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(title)
            addView(description)
            addView(addButtonContainer)
            addView(vaultList)
        }
        setContentView(ScrollView(this).apply { addView(content) })

        refreshVaultList()
    }

    private fun refreshVaultList() {
        vaultList.removeAllViews()
        val vaults = vaultStore.getVaults()
        if (vaults.isEmpty()) {
            vaultList.addView(TextView(this).apply {
                text = getString(R.string.no_vaults)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            })
            return
        }
        for (vault in vaults) {
            val name = queryVaultName(vault) ?: vault.toString()
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(8), 0, dp(8))
            }
            val nameView = TextView(this).apply {
                text = name
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val removeButton = Button(this).apply {
                text = getString(R.string.remove_vault)
                setOnClickListener {
                    vaultStore.removeVault(vault)
                    refreshVaultList()
                }
            }
            row.addView(nameView)
            row.addView(removeButton)
            vaultList.addView(row)
        }
    }

    private fun queryVaultName(treeUri: Uri): String? {
        return try {
            val rootId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId)
            contentResolver.query(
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

    private fun pickVault() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQUEST_CODE_PICK_VAULT)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_CODE_PICK_VAULT || resultCode != RESULT_OK) return
        val treeUri = data?.data ?: return
        try {
            contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (e: SecurityException) {
            Toast.makeText(this, R.string.vault_grant_failed, Toast.LENGTH_LONG).show()
            return
        }
        vaultStore.addVault(treeUri)
        refreshVaultList()
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics,
        ).toInt()
    }

    companion object {
        private const val REQUEST_CODE_PICK_VAULT = 1001
    }
}
