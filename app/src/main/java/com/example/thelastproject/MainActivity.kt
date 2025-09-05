package com.example.thelastproject

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.SpannableStringBuilder
import android.text.TextWatcher
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import android.graphics.Color
import android.text.Spannable
import android.text.style.ForegroundColorSpan
import android.view.Menu
import android.view.MenuItem
import android.view.LayoutInflater
import java.util.regex.Pattern
import java.util.*
import android.text.style.BackgroundColorSpan
import kotlinx.coroutines.*
import android.content.Context
import android.net.wifi.WifiManager
import java.net.InetAddress
import android.content.ClipData
import android.content.ClipboardManager


class MainActivity : AppCompatActivity(), AdbConnectionManager.CompilationListener {

    // UI Components
    private lateinit var etEditor: EditText
    private lateinit var tvFileName: TextView
    private lateinit var tvWordCount: TextView
    private lateinit var tvCharacterCount: TextView
    private lateinit var ivUndo: ImageView
    private lateinit var ivRedo: ImageView
    private lateinit var ivNewFile: ImageView
    private lateinit var ivOpenFile: ImageView
    private lateinit var btnFindReplace: Button
    private lateinit var btnSave: Button
    private lateinit var btnCompile: Button
    private lateinit var tvCompileOutput: TextView
    private lateinit var tvConnectionStatus: TextView
    private lateinit var progressBar: ProgressBar

    // Helper classes
    private lateinit var textEditor: TextEditor
    private lateinit var fileManager: FileManager
    private lateinit var syntaxHighlighter: SyntaxHighlighter
    private lateinit var configManager: ConfigManager
    private lateinit var adbConnectionManager: AdbConnectionManager

    private lateinit var btnCopy: Button
    private lateinit var btnCut: Button
    private lateinit var btnPaste: Button
    private lateinit var btnSelectAll: Button

    // Variables
    private var currentFileName = "untitled.txt"
    private var languageConfigs: List<LanguageConfig> = emptyList()
    private var isHighlighting = false
    private var desktopIp = ""
    private var isConnectedToDesktop = false

    // Coroutine scope for async operations
    private val mainScope = MainScope()

    // Activity result launchers for file operations
    private val openFileLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                loadFileFromUri(uri)
            }
        }
    }

    private val saveFileLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                saveFileToUri(uri)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initializeViews()
        initializeManagers()
        setupListeners()
        loadLanguageConfigs()

        // Initial setup
        updateCounts()
        textEditor.setupUndoRedo(etEditor)
        updateClipboardButtonStates() // Initialize button states

        // Try to auto-connect to desktop
        autoConnectToDesktop()
    }

    private fun initializeViews() {
        etEditor = findViewById(R.id.etEditor)
        tvFileName = findViewById(R.id.tvFileName)
        tvWordCount = findViewById(R.id.tvWordCount)
        tvCharacterCount = findViewById(R.id.tvCharacterCount)
        ivUndo = findViewById(R.id.ivUndo)
        ivRedo = findViewById(R.id.ivRedo)
        ivNewFile = findViewById(R.id.ivNewFile)
        ivOpenFile = findViewById(R.id.ivOpenFile)
        btnFindReplace = findViewById(R.id.btnFindReplace)
        btnSave = findViewById(R.id.btnSave)
        btnCompile = findViewById(R.id.btnCompile)
        tvCompileOutput = findViewById(R.id.tvCompileOutput)
        tvConnectionStatus = findViewById(R.id.tvConnectionStatus)
        progressBar = findViewById(R.id.progressBar)

        btnCopy = findViewById(R.id.btnCopy)
        btnCut = findViewById(R.id.btnCut)
        btnPaste = findViewById(R.id.btnPaste)
        btnSelectAll = findViewById(R.id.btnSelectAll)
    }

    private fun initializeManagers() {
        textEditor = TextEditor(this)
        fileManager = FileManager(this)
        syntaxHighlighter = SyntaxHighlighter()
        configManager = ConfigManager(this)
        adbConnectionManager = AdbConnectionManager(this)
    }

    private fun setupListeners() {
        // Text change listener for word/character count and syntax highlighting
        etEditor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                if (!isHighlighting) {
                    updateCounts()
                    applySyntaxHighlighting()
                }
                updateClipboardButtonStates()
            }
        })

        // Header buttons
        ivNewFile.setOnClickListener {
            newFile()
        }

        ivOpenFile.setOnClickListener {
            openFile()
        }

        // Undo/Redo buttons
        ivUndo.setOnClickListener {
            textEditor.undo(etEditor)
            //applySyntaxHighlighting()
        }

        ivRedo.setOnClickListener {
            textEditor.redo(etEditor)
            //applySyntaxHighlighting()
        }


        // Clipboard button listeners
        btnCopy.setOnClickListener {
            copySelectedText()
        }

        btnCut.setOnClickListener {
            cutSelectedText()
        }

        btnPaste.setOnClickListener {
            pasteText()
        }

        btnSelectAll.setOnClickListener {
            selectAllText()
        }


        // Bottom buttons
        btnFindReplace.setOnClickListener {
            showFindReplaceDialog()
        }

        btnSave.setOnClickListener {
            saveFile()
        }

        btnCompile.setOnClickListener {
            if (isKotlinFile()) {
                compileKotlinCode()
            } else {
                compileCodeFallback()
            }
        }

        // Long click on compile button to show connection settings
        btnCompile.setOnLongClickListener {
            showConnectionDialog()
            true
        }

        // Connection status click
        tvConnectionStatus.setOnClickListener {
            if (isConnectedToDesktop) {
                disconnectFromDesktop()
            } else {
                showConnectionDialog()
            }
        }
        updateClipboardButtonStates()
    }

    private fun copySelectedText() {
        val start = etEditor.selectionStart
        val end = etEditor.selectionEnd

        if (start != end) {
            val selectedText = etEditor.text.substring(start, end)
            copyToClipboard(selectedText)
            Toast.makeText(this, "Copied ${selectedText.length} characters", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "No text selected", Toast.LENGTH_SHORT).show()
        }
    }
    private fun autoConnectToDesktop() {
        desktopIp = getGatewayIp() // Try gateway first
        if (desktopIp.isNotEmpty()) {
            connectToDesktop(desktopIp)
        } else {
            updateConnectionStatus("Not connected - Click to setup", Color.GRAY)
        }
    }

    private fun cutSelectedText() {
        val start = etEditor.selectionStart
        val end = etEditor.selectionEnd

        if (start != end) {
            val selectedText = etEditor.text.substring(start, end)
            copyToClipboard(selectedText)

            // Remove selected text
            val editable = etEditor.text
            editable.delete(start, end)

            Toast.makeText(this, "Cut ${selectedText.length} characters", Toast.LENGTH_SHORT).show()

            // Trigger syntax highlighting and updates
            etEditor.post {
                applySyntaxHighlighting()
                updateCounts()
            }

        } else {
            Toast.makeText(this, "No text selected", Toast.LENGTH_SHORT).show()
        }
    }

    private fun pasteText() {
        val clipboardManager = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val clipData = clipboardManager.primaryClip

        if (clipData != null && clipData.itemCount > 0) {
            val pastedText = clipData.getItemAt(0).text?.toString() ?: ""

            if (pastedText.isNotEmpty()) {
                val start = etEditor.selectionStart
                val end = etEditor.selectionEnd

                // Replace selected text or insert at cursor
                val editable = etEditor.text
                editable.replace(start, end, pastedText)

                // Set cursor position after pasted text
                etEditor.setSelection(start + pastedText.length)

                Toast.makeText(this, "Pasted ${pastedText.length} characters", Toast.LENGTH_SHORT).show()

                // Trigger syntax highlighting and updates
                etEditor.post {
                    applySyntaxHighlighting()
                    updateCounts()
                }

            } else {
                Toast.makeText(this, "Clipboard contains empty text", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(this, "Clipboard is empty", Toast.LENGTH_SHORT).show()
        }
    }

    private fun selectAllText() {
        if (etEditor.text.isNotEmpty()) {
            etEditor.selectAll()
            Toast.makeText(this, "All text selected", Toast.LENGTH_SHORT).show()
            updateClipboardButtonStates()
        } else {
            Toast.makeText(this, "No text to select", Toast.LENGTH_SHORT).show()
        }
    }

    private fun copyToClipboard(text: String) {
        val clipboardManager = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val clipData = ClipData.newPlainText("Code Editor", text)
        clipboardManager.setPrimaryClip(clipData)
    }

    private fun updateClipboardButtonStates() {
        val start = etEditor.selectionStart
        val end = etEditor.selectionEnd
        val hasSelection = start != end
        val hasText = etEditor.text.isNotEmpty()
        val hasClipboard = hasClipboardContent()

        // Enable/disable buttons based on context
        btnCopy.isEnabled = hasSelection
        btnCut.isEnabled = hasSelection
        btnPaste.isEnabled = hasClipboard
        btnSelectAll.isEnabled = hasText

        // Update button appearance
        btnCopy.alpha = if (hasSelection) 1.0f else 0.5f
        btnCut.alpha = if (hasSelection) 1.0f else 0.5f
        btnPaste.alpha = if (hasClipboard) 1.0f else 0.5f
        btnSelectAll.alpha = if (hasText) 1.0f else 0.5f
    }

    private fun hasClipboardContent(): Boolean {
        val clipboardManager = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        return clipboardManager.hasPrimaryClip() &&
                clipboardManager.primaryClipDescription?.hasMimeType("text/plain") == true
    }

    private fun getGatewayIp(): String {
        try {
            val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val dhcp = wifiManager.dhcpInfo

            if (dhcp.gateway != 0) {
                // Fixed gateway IP calculation
                val gatewayAddress = String.format(
                    "%d.%d.%d.%d",
                    (dhcp.gateway and 0xff),
                    (dhcp.gateway shr 8 and 0xff),
                    (dhcp.gateway shr 16 and 0xff),
                    (dhcp.gateway shr 24 and 0xff)
                )
                return gatewayAddress
            }
        } catch (e: Exception) {
            // Fallback to common router IPs
            return "192.168.1.1"
        }
        return ""
    }

    private fun showConnectionDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_connection_settings, null)
        val etIpAddress = dialogView.findViewById<EditText>(R.id.etIpAddress)
        val btnConnect = dialogView.findViewById<Button>(R.id.btnConnect)
        val btnCancel = dialogView.findViewById<Button>(R.id.btnCancel)
        val tvStatus = dialogView.findViewById<TextView>(R.id.tvDialogStatus)

        etIpAddress.setText(desktopIp)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Desktop Connection Settings")
            .setView(dialogView)
            .create()

        btnConnect.setOnClickListener {
            val ip = etIpAddress.text.toString().trim()
            if (ip.isNotEmpty()) {
                desktopIp = ip
                connectToDesktop(ip)
                dialog.dismiss()
            } else {
                tvStatus.text = "Please enter a valid IP address"
                tvStatus.setTextColor(Color.RED)
            }
        }

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun connectToDesktop(ip: String) {
        updateConnectionStatus("Connecting...", Color.YELLOW)

        mainScope.launch {
            val connected = adbConnectionManager.connectToDesktop(ip)

            runOnUiThread {
                if (connected) {
                    isConnectedToDesktop = true
                    updateConnectionStatus("Connected to $ip", Color.GREEN)
                    Toast.makeText(this@MainActivity, "Connected to desktop compiler", Toast.LENGTH_SHORT).show()
                } else {
                    isConnectedToDesktop = false
                    updateConnectionStatus("Connection failed", Color.RED)
                    Toast.makeText(this@MainActivity, "Failed to connect to desktop", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun disconnectFromDesktop() {
        adbConnectionManager.disconnect()
        isConnectedToDesktop = false
        updateConnectionStatus("Disconnected", Color.GRAY)
        Toast.makeText(this, "Disconnected from desktop", Toast.LENGTH_SHORT).show()
    }

    private fun updateConnectionStatus(status: String, color: Int) {
        tvConnectionStatus.text = status
        tvConnectionStatus.setTextColor(color)
    }

    private fun isKotlinFile(): Boolean {
        return fileManager.getFileExtension(currentFileName).lowercase() == "kt"
    }

    private fun compileKotlinCode() {
        if (!isConnectedToDesktop) {
            showConnectionDialog()
            return
        }

        val code = etEditor.text.toString()
        if (code.trim().isEmpty()) {
            tvCompileOutput.text = "No code to compile"
            tvCompileOutput.setTextColor(Color.YELLOW)
            return
        }

        // Clear previous error highlights
        clearErrorHighlights()

        mainScope.launch {
            adbConnectionManager.compileKotlinCode(code, currentFileName, this@MainActivity)
        }
    }

    private fun compileCodeFallback() {
        // Fallback for non-Kotlin files or when not connected
        val extension = fileManager.getFileExtension(currentFileName)
        when (extension.lowercase()) {
            "java" -> {
                Toast.makeText(this, "Java compilation would be implemented here", Toast.LENGTH_LONG).show()
            }
            "py" -> {
                Toast.makeText(this, "Python execution would be implemented here", Toast.LENGTH_LONG).show()
            }
            "cpp", "c" -> {
                Toast.makeText(this, "C/C++ compilation would be implemented here", Toast.LENGTH_LONG).show()
            }
            else -> {
                Toast.makeText(this, "Compilation not supported for .$extension files", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // AdbConnectionManager.CompilationListener implementation
    override fun onCompilationStarted() {
        runOnUiThread {
            progressBar.visibility = android.view.View.VISIBLE
            tvCompileOutput.text = "Compiling..."
            tvCompileOutput.setTextColor(Color.YELLOW)
            btnCompile.isEnabled = false
        }
    }

    override fun onCompilationSuccess(output: String) {
        runOnUiThread {
            progressBar.visibility = android.view.View.GONE
            tvCompileOutput.text = output
            tvCompileOutput.setTextColor(Color.GREEN)
            btnCompile.isEnabled = true
            Toast.makeText(this@MainActivity, "Compilation successful!", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCompilationError(error: String, lineNumber: Int) {
        runOnUiThread {
            progressBar.visibility = android.view.View.GONE
            tvCompileOutput.text = error
            tvCompileOutput.setTextColor(Color.RED)
            btnCompile.isEnabled = true

            // Highlight error line if line number is available
            if (lineNumber > 0) {
                highlightErrorLine(lineNumber)
            }

            Toast.makeText(this@MainActivity, "Compilation failed", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onConnectionError(error: String) {
        runOnUiThread {
            progressBar.visibility = android.view.View.GONE
            tvCompileOutput.text = "Connection Error: $error"
            tvCompileOutput.setTextColor(Color.RED)
            btnCompile.isEnabled = true
            isConnectedToDesktop = false
            updateConnectionStatus("Connection lost", Color.RED)
            Toast.makeText(this@MainActivity, error, Toast.LENGTH_LONG).show()
        }
    }

    private fun highlightErrorLine(lineNumber: Int) {
        try {
            val layout = etEditor.layout
            if (layout != null && lineNumber <= layout.lineCount) {
                val start = layout.getLineStart(lineNumber - 1)
                val end = layout.getLineEnd(lineNumber - 1)

                val spannable = etEditor.text
                spannable.setSpan(
                    BackgroundColorSpan(Color.parseColor("#FFFF0080")), // Semi-transparent yellow
                    start,
                    end,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        } catch (e: Exception) {
            // Handle edge cases
        }
    }

    private fun clearErrorHighlights() {
        val spannable = etEditor.text
        val spans = spannable.getSpans(0, spannable.length, BackgroundColorSpan::class.java)
        for (span in spans) {
            spannable.removeSpan(span)
        }
    }

    private fun loadLanguageConfigs() {
        languageConfigs = configManager.loadLanguageConfigs()
    }

    private fun updateCounts() {
        val text = etEditor.text.toString()
        val wordCount = textEditor.getWordCount(text)
        val charCount = textEditor.getCharacterCount(text)

        tvWordCount.text = "Words: $wordCount"
        tvCharacterCount.text = "Chars: $charCount"
    }

    private fun applySyntaxHighlighting() {
        if (isHighlighting) return

        isHighlighting = true

        try {
            val text = etEditor.text.toString()
            val extension = fileManager.getFileExtension(currentFileName)

            val highlightedText = when (extension.lowercase()) {
                "kt" -> syntaxHighlighter.highlightKotlin(text)
                else -> {
                    val config = configManager.getConfigForFile(currentFileName, languageConfigs)
                    if (config != null) {
                        syntaxHighlighter.highlightWithConfig(text, config)
                    } else {
                        SpannableStringBuilder(text)
                    }
                }
            }

            // Save cursor position
            val cursorPosition = etEditor.selectionStart
            val selectionEnd = etEditor.selectionEnd

            // Temporarily remove text watcher to prevent recursive calls
            val textWatcher = object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    updateCounts()
                    updateClipboardButtonStates()
                }
            }

            // Apply the highlighted text
            etEditor.setText(highlightedText)

            // Restore cursor position
            try {
                if (cursorPosition <= etEditor.text.length) {
                    if (selectionEnd != cursorPosition && selectionEnd <= etEditor.text.length) {
                        etEditor.setSelection(cursorPosition, selectionEnd)
                    } else {
                        etEditor.setSelection(cursorPosition)
                    }
                } else {
                    etEditor.setSelection(etEditor.text.length)
                }
            } catch (e: Exception) {
                // If setting selection fails, just put cursor at the end
                etEditor.setSelection(etEditor.text.length)
            }

        } catch (e: Exception) {
            // Log the error but don't crash
            e.printStackTrace()
        } finally {
            isHighlighting = false
        }
    }

    // File operations
    private fun openFile() {
        val intent = fileManager.createOpenFileIntent()
        openFileLauncher.launch(intent)
    }

    private fun saveFile() {
        if (currentFileName.startsWith("untitled")) {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_TITLE, currentFileName)
            }
            saveFileLauncher.launch(intent)
        } else {
            val content = etEditor.text.toString()
            if (fileManager.saveFile(content, currentFileName)) {
                Toast.makeText(this, "File saved successfully", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Failed to save file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun loadFileFromUri(uri: Uri) {
        val fileName = getFileName(uri)
        val content = fileManager.readFromUri(uri)

        if (content != null) {
            currentFileName = fileName ?: "untitled.txt"
            tvFileName.text = currentFileName

            // Set text without triggering highlighting immediately
            isHighlighting = true
            etEditor.setText(content)
            isHighlighting = false

            etEditor.post {
                applySyntaxHighlighting()
                clearErrorHighlights()
            }

            Toast.makeText(this, "File loaded successfully", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Failed to load file", Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveFileToUri(uri: Uri) {
        val content = etEditor.text.toString()
        if (fileManager.writeToUri(uri, content)) {
            val fileName = getFileName(uri)
            if (fileName != null) {
                currentFileName = fileName
                tvFileName.text = currentFileName
            }
            Toast.makeText(this, "File saved successfully", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Failed to save file", Toast.LENGTH_SHORT).show()
        }
    }

    private fun getFileName(uri: Uri): String? {
        val cursor = contentResolver.query(uri, null, null, null, null)
        return cursor?.use {
            if (it.moveToFirst()) {
                val displayNameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (displayNameIndex >= 0) it.getString(displayNameIndex) else null
            } else null
        }
    }

    // Find and Replace functionality
    private fun showFindReplaceDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_find_replace, null)
        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        val etFind = dialogView.findViewById<EditText>(R.id.etFind)
        val etReplace = dialogView.findViewById<EditText>(R.id.etReplace)
        val cbCaseSensitive = dialogView.findViewById<CheckBox>(R.id.cbCaseSensitive)
        val cbWholeWord = dialogView.findViewById<CheckBox>(R.id.cbWholeWord)
        val btnFindNext = dialogView.findViewById<Button>(R.id.btnFindNext)
        val btnReplaceAll = dialogView.findViewById<Button>(R.id.btnReplaceAll)
        val btnClose = dialogView.findViewById<Button>(R.id.btnClose)

        var currentPosition = 0

        btnFindNext.setOnClickListener {
            val findText = etFind.text.toString()
            if (findText.isNotEmpty()) {
                currentPosition = findNext(findText, currentPosition, cbCaseSensitive.isChecked, cbWholeWord.isChecked)
            }
        }

        btnReplaceAll.setOnClickListener {
            val findText = etFind.text.toString()
            val replaceText = etReplace.text.toString()
            if (findText.isNotEmpty()) {
                val count = replaceAll(findText, replaceText, cbCaseSensitive.isChecked, cbWholeWord.isChecked)
                Toast.makeText(this, "Replaced $count occurrences", Toast.LENGTH_SHORT).show()
            }
        }

        btnClose.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun findNext(findText: String, startFrom: Int, caseSensitive: Boolean, wholeWord: Boolean): Int {
        val text = etEditor.text.toString()
        val pattern = createPattern(findText, caseSensitive, wholeWord)
        val matcher = pattern.matcher(text)

        if (matcher.find(startFrom)) {
            etEditor.setSelection(matcher.start(), matcher.end())
            return matcher.end()
        } else if (startFrom > 0 && matcher.find(0)) {
            etEditor.setSelection(matcher.start(), matcher.end())
            return matcher.end()
        }

        Toast.makeText(this, "Text not found", Toast.LENGTH_SHORT).show()
        return startFrom
    }

    private fun replaceAll(findText: String, replaceText: String, caseSensitive: Boolean, wholeWord: Boolean): Int {
        val text = etEditor.text.toString()
        val pattern = createPattern(findText, caseSensitive, wholeWord)
        val matcher = pattern.matcher(text)
        var count = 0

        while (matcher.find()) {
            count++
        }

        val newText = pattern.matcher(text).replaceAll(replaceText)
        etEditor.setText(newText)

        return count
    }

    private fun createPattern(text: String, caseSensitive: Boolean, wholeWord: Boolean): Pattern {
        var patternText = Pattern.quote(text)
        if (wholeWord) {
            patternText = "\\b$patternText\\b"
        }
        val flags = if (caseSensitive) 0 else Pattern.CASE_INSENSITIVE
        return Pattern.compile(patternText, flags)
    }

    // Menu for additional options
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add("New File").setOnMenuItemClickListener {
            newFile()
            true
        }
        menu.add("Open File").setOnMenuItemClickListener {
            openFile()
            true
        }
        menu.add("Save As").setOnMenuItemClickListener {
            val intent = fileManager.createSaveFileIntent()
            saveFileLauncher.launch(intent)
            true
        }
        menu.add("Connection Settings").setOnMenuItemClickListener {
            showConnectionDialog()
            true
        }
        menu.add("Disconnect").setOnMenuItemClickListener {
            disconnectFromDesktop()
            true
        }
        return true
    }

    private fun newFile() {
        val extensions = arrayOf(".c", ".cpp", ".py", ".kt", ".java", ".txt")

        AlertDialog.Builder(this)
            .setTitle("Choose file type")
            .setItems(extensions) { _, which ->
                val chosenExt = extensions[which]
                isHighlighting = true
                etEditor.setText("")
                isHighlighting = false

                currentFileName = "untitled$chosenExt"
                tvFileName.text = currentFileName
                updateCounts()
                clearErrorHighlights()

                // Clear compilation output
                tvCompileOutput.text = ""

                etEditor.post {
                    applySyntaxHighlighting()
                }
            }
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        adbConnectionManager.disconnect()
        mainScope.cancel()
    }
}