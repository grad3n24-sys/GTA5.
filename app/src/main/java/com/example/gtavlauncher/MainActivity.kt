package com.example.gtavlauncher

import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var btnMain: Button
    private lateinit var btnChangeFolder: Button
    private lateinit var btnModeStory: Button
    private lateinit var btnModeOnline: Button
    private lateinit var btnInstallMod: Button
    private lateinit var tvGameTitle: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvPath: TextView
    private lateinit var tvModsCount: TextView
    private lateinit var tvModsList: TextView

    private var currentMode = "story"

    private val folderPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }

            val folderLabel = resolveFolderLabel(uri)
            prefs.edit()
                .putString("gta5_folder_uri", uri.toString())
                .putString("gta5_folder_label", folderLabel)
                .apply()

            updateUi()
            Toast.makeText(this, "Папка выбрана: $folderLabel", Toast.LENGTH_SHORT).show()
        }
    }

    private val modFilePicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { modUri: Uri? ->
        if (modUri != null) {
            installModFromUri(modUri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("gtav_launcher_prefs", MODE_PRIVATE)

        btnMain = findViewById(R.id.btnMain)
        btnChangeFolder = findViewById(R.id.btnChangeFolder)
        btnModeStory = findViewById(R.id.btnModeStory)
        btnModeOnline = findViewById(R.id.btnModeOnline)
        btnInstallMod = findViewById(R.id.btnInstallMod)
        tvGameTitle = findViewById(R.id.tvGameTitle)
        tvStatus = findViewById(R.id.tvStatus)
        tvPath = findViewById(R.id.tvPath)
        tvModsCount = findViewById(R.id.tvModsCount)
        tvModsList = findViewById(R.id.tvModsList)

        btnModeStory.setOnClickListener {
            currentMode = "story"
            updateUi()
        }

        btnModeOnline.setOnClickListener {
            currentMode = "online"
            updateUi()
        }

        btnChangeFolder.setOnClickListener {
            folderPicker.launch(null)
        }

        btnInstallMod.setOnClickListener {
            modFilePicker.launch(arrayOf("*/*"))
        }

        btnMain.setOnClickListener {
            val savedUri = prefs.getString("gta5_folder_uri", null)
            if (savedUri.isNullOrEmpty()) {
                Toast.makeText(this, "Сначала выберите папку игры", Toast.LENGTH_SHORT).show()
                folderPicker.launch(null)
            } else {
                launchGame(savedUri, currentMode)
            }
        }

        updateUi()
    }

    private fun resolveFolderLabel(uri: Uri): String {
        val decoded = Uri.decode(uri.lastPathSegment ?: "")
        if (decoded.isNotBlank()) {
            return decoded.substringAfterLast(':')
        }
        return uri.toString()
    }

    private fun queryDisplayName(uri: Uri): String {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    val name = cursor.getString(idx)
                    if (!name.isNullOrBlank()) return name
                }
            }
        return "mod_${System.currentTimeMillis()}"
    }

    private fun installModFromUri(modUri: Uri) {
        val modName = queryDisplayName(modUri)
        try {
            val modsDir = File(filesDir, "mods").apply { mkdirs() }
            val outFile = File(modsDir, modName)
            contentResolver.openInputStream(modUri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }

            val existing = prefs.getStringSet("installed_mods", emptySet())?.toMutableSet() ?: mutableSetOf()
            existing.add("$modName — ${outFile.absolutePath}")
            prefs.edit().putStringSet("installed_mods", existing).apply()

            updateModsUi()
            Toast.makeText(this, "Мод установлен: $modName", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Ошибка установки мода: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun updateModsUi() {
        val mods = prefs.getStringSet("installed_mods", emptySet())?.toList()?.sorted() ?: emptyList()
        tvModsCount.text = "${mods.size} установлено"
        if (mods.isEmpty()) {
            tvModsList.text = "Моды пока не установлены. Нажмите «+ УСТАНОВИТЬ МОД», чтобы добавить файл мода."
        } else {
            tvModsList.text = mods.joinToString("\n") { "• $it" }
        }
    }

    private fun updateUi() {
        val savedUri = prefs.getString("gta5_folder_uri", null)
        val folderLabel = prefs.getString("gta5_folder_label", null) ?: savedUri.orEmpty()
        val isOnline = currentMode == "online"

        if (isOnline) {
            tvGameTitle.text = "GRAND THEFT AUTO ONLINE"
            btnModeOnline.setBackgroundColor(Color.parseColor("#EA580C"))
            btnModeOnline.setTextColor(Color.parseColor("#FFFFFF"))
            btnModeStory.setBackgroundColor(Color.parseColor("#222632"))
            btnModeStory.setTextColor(Color.parseColor("#9CA3AF"))
        } else {
            tvGameTitle.text = "GRAND THEFT AUTO V"
            btnModeStory.setBackgroundColor(Color.parseColor("#F5B942"))
            btnModeStory.setTextColor(Color.parseColor("#0A0B0E"))
            btnModeOnline.setBackgroundColor(Color.parseColor("#222632"))
            btnModeOnline.setTextColor(Color.parseColor("#9CA3AF"))
        }

        val modeLabel = if (isOnline) "ОНЛАЙН" else "СЮЖЕТ"

        if (savedUri.isNullOrEmpty()) {
            btnMain.text = "НАЙТИ ПАПКУ"
            btnMain.setBackgroundColor(Color.parseColor("#F5B942"))
            btnMain.setTextColor(Color.parseColor("#0A0B0E"))
            tvStatus.text = "Первый вход: выберите папку GTA 5 ($modeLabel)"
            tvStatus.setTextColor(Color.parseColor("#F5B942"))
            tvPath.text = "Папка не выбрана"
        } else {
            btnMain.text = "ИГРАТЬ"
            btnMain.setBackgroundColor(Color.parseColor("#5C9E31"))
            btnMain.setTextColor(Color.parseColor("#0A0B0E"))
            tvStatus.text = "Игра готова ($modeLabel)"
            tvStatus.setTextColor(Color.parseColor("#5C9E31"))
            tvPath.text = "Папка: $folderLabel"
        }

        updateModsUi()
    }

    private fun launchGame(folderUri: String, mode: String) {
        val label = prefs.getString("gta5_folder_label", null) ?: folderUri
        val modeRu = if (mode == "online") "ОНЛАЙН" else "СЮЖЕТ"

        tvStatus.text = "Запуск ($modeRu)..."
        tvStatus.setTextColor(Color.parseColor("#5C9E31"))

        Toast.makeText(
            this,
            "Запуск режима: $modeRu | Папка: $label",
            Toast.LENGTH_LONG
        ).show()
    }
}
