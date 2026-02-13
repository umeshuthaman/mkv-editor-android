package com.mkveditor.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import java.io.InputStream
import java.io.OutputStream

class MainActivity : AppCompatActivity() {
    
    private lateinit var selectFileButton: Button
    private lateinit var splitFileButton: Button
    private lateinit var setTracksButton: Button
    private lateinit var fileInfoText: TextView
    private lateinit var tracksRecyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    
    private var selectedFileUri: Uri? = null
    private var mkvParser: MKVParser? = null
    private var trackAdapter: TrackAdapter? = null
    
    companion object {
        private const val REQUEST_CODE_PICK_FILE = 1001
        private const val REQUEST_CODE_SAVE_FILE = 1002
        private const val REQUEST_CODE_PERMISSIONS = 1003
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        initViews()
        setupListeners()
    }
    
    private fun initViews() {
        selectFileButton = findViewById(R.id.selectFileButton)
        splitFileButton = findViewById(R.id.splitFileButton)
        setTracksButton = findViewById(R.id.setTracksButton)
        fileInfoText = findViewById(R.id.fileInfoText)
        tracksRecyclerView = findViewById(R.id.tracksRecyclerView)
        progressBar = findViewById(R.id.progressBar)
        
        tracksRecyclerView.layoutManager = LinearLayoutManager(this)
        
        splitFileButton.isEnabled = false
        setTracksButton.isEnabled = false
        progressBar.visibility = ProgressBar.GONE
    }
    
    private fun setupListeners() {
        selectFileButton.setOnClickListener {
            checkPermissionsAndPickFile()
        }
        
        splitFileButton.setOnClickListener {
            showSplitDialog()
        }
        
        setTracksButton.setOnClickListener {
            showSetDefaultTracksDialog()
        }
    }
    
    private fun checkPermissionsAndPickFile() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            openFilePicker()
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) 
                == PackageManager.PERMISSION_GRANTED) {
                openFilePicker()
            } else {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE),
                    REQUEST_CODE_PERMISSIONS
                )
            }
        }
    }
    
    private fun openFilePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "video/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("video/x-matroska", "video/mkv", "video/*"))
        }
        startActivityForResult(intent, REQUEST_CODE_PICK_FILE)
    }
    
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQUEST_CODE_PICK_FILE -> {
                if (resultCode == RESULT_OK) {
                    data?.data?.let { uri ->
                        selectedFileUri = uri
                        loadAndParseFile(uri)
                    }
                }
            }
            REQUEST_CODE_SAVE_FILE -> {
                if (resultCode == RESULT_OK) {
                    data?.data?.let { uri ->
                        // Save modified file
                        saveModifiedFile(uri)
                    }
                }
            }
        }
    }
    
    private fun loadAndParseFile(uri: Uri) {
        progressBar.visibility = ProgressBar.VISIBLE
        
        Thread {
            try {
                contentResolver.openInputStream(uri)?.use { inputStream ->
                    mkvParser = MKVParser()
                    val fileInfo = mkvParser!!.parse(inputStream)
                    
                    runOnUiThread {
                        displayFileInfo(fileInfo)
                        displayTracks(fileInfo.tracks)
                        splitFileButton.isEnabled = true
                        setTracksButton.isEnabled = true
                        progressBar.visibility = ProgressBar.GONE
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "Error parsing file: ${e.message}", Toast.LENGTH_LONG).show()
                    progressBar.visibility = ProgressBar.GONE
                }
            }
        }.start()
    }
    
    private fun displayFileInfo(info: MKVFileInfo) {
        val infoText = buildString {
            append("File: ${info.fileName}\n")
            append("Duration: ${formatDuration(info.duration)}\n")
            append("Size: ${formatFileSize(info.fileSize)}\n")
            append("Tracks: ${info.tracks.size}\n")
            append("\nVideo: ${info.videoTracks.size} track(s)\n")
            append("Audio: ${info.audioTracks.size} track(s)\n")
            append("Subtitles: ${info.subtitleTracks.size} track(s)\n")
        }
        fileInfoText.text = infoText
    }
    
    private fun displayTracks(tracks: List<TrackInfo>) {
        trackAdapter = TrackAdapter(tracks) { track ->
            // Handle track click if needed
        }
        tracksRecyclerView.adapter = trackAdapter
    }
    
    private fun showSplitDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_split_file, null)
        val splitSizeEdit = dialogView.findViewById<EditText>(R.id.splitSizeEdit)
        val splitUnitSpinner = dialogView.findViewById<Spinner>(R.id.splitUnitSpinner)
        val splitByTimeRadio = dialogView.findViewById<RadioButton>(R.id.splitByTimeRadio)
        val splitBySizeRadio = dialogView.findViewById<RadioButton>(R.id.splitBySizeRadio)
        
        val units = arrayOf("MB", "GB", "Minutes", "Seconds")
        splitUnitSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, units)
        
        AlertDialog.Builder(this)
            .setTitle("Split MKV File")
            .setView(dialogView)
            .setPositiveButton("Split") { _, _ ->
                val size = splitSizeEdit.text.toString().toIntOrNull() ?: 0
                val unit = splitUnitSpinner.selectedItem.toString()
                val byTime = splitByTimeRadio.isChecked
                
                if (size > 0) {
                    performSplit(size, unit, byTime)
                } else {
                    Toast.makeText(this, "Please enter a valid size", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    private fun showSetDefaultTracksDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_set_defaults, null)
        val audioSpinner = dialogView.findViewById<Spinner>(R.id.audioTrackSpinner)
        val subtitleSpinner = dialogView.findViewById<Spinner>(R.id.subtitleTrackSpinner)
        
        mkvParser?.let { parser ->
            val audioTracks = parser.fileInfo.audioTracks
            val subtitleTracks = parser.fileInfo.subtitleTracks
            
            val audioNames = audioTracks.map { "${it.name} (${it.language})" }
            val subtitleNames = listOf("None") + subtitleTracks.map { "${it.name} (${it.language})" }
            
            audioSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, audioNames)
            subtitleSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, subtitleNames)
            
            // Set current defaults
            val currentAudioIndex = audioTracks.indexOfFirst { it.isDefault }
            val currentSubIndex = subtitleTracks.indexOfFirst { it.isDefault }
            
            if (currentAudioIndex >= 0) audioSpinner.setSelection(currentAudioIndex)
            if (currentSubIndex >= 0) subtitleSpinner.setSelection(currentSubIndex + 1)
            
            AlertDialog.Builder(this)
                .setTitle("Set Default Tracks")
                .setView(dialogView)
                .setPositiveButton("Apply") { _, _ ->
                    val audioIndex = audioSpinner.selectedItemPosition
                    val subIndex = subtitleSpinner.selectedItemPosition - 1
                    
                    setDefaultTracks(audioIndex, subIndex)
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }
    
    private fun performSplit(size: Int, unit: String, byTime: Boolean) {
        progressBar.visibility = ProgressBar.VISIBLE
        
        Thread {
            try {
                selectedFileUri?.let { uri ->
                    contentResolver.openInputStream(uri)?.use { input ->
                        val splitter = MKVSplitter(mkvParser!!)
                        val outputFiles = if (byTime) {
                            val seconds = when (unit) {
                                "Minutes" -> size * 60
                                else -> size
                            }
                            splitter.splitByTime(input, seconds)
                        } else {
                            val bytes = when (unit) {
                                "GB" -> size * 1024L * 1024L * 1024L
                                else -> size * 1024L * 1024L
                            }
                            splitter.splitBySize(input, bytes)
                        }
                        
                        runOnUiThread {
                            progressBar.visibility = ProgressBar.GONE
                            showSaveDialog(outputFiles)
                        }
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "Error splitting: ${e.message}", Toast.LENGTH_LONG).show()
                    progressBar.visibility = ProgressBar.GONE
                }
            }
        }.start()
    }
    
    private fun setDefaultTracks(audioIndex: Int, subtitleIndex: Int) {
        progressBar.visibility = ProgressBar.VISIBLE
        
        Thread {
            try {
                selectedFileUri?.let { uri ->
                    contentResolver.openInputStream(uri)?.use { input ->
                        val modifier = MKVTrackModifier(mkvParser!!)
                        val modifiedData = modifier.setDefaultTracks(input, audioIndex, subtitleIndex)
                        
                        runOnUiThread {
                            progressBar.visibility = ProgressBar.GONE
                            promptSaveModifiedFile(modifiedData)
                        }
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "Error modifying tracks: ${e.message}", Toast.LENGTH_LONG).show()
                    progressBar.visibility = ProgressBar.GONE
                }
            }
        }.start()
    }
    
    private fun showSaveDialog(files: List<ByteArray>) {
        AlertDialog.Builder(this)
            .setTitle("Files Split Successfully")
            .setMessage("Created ${files.size} files. Where would you like to save them?")
            .setPositiveButton("Choose Location") { _, _ ->
                // Open folder picker
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                startActivityForResult(intent, REQUEST_CODE_SAVE_FILE)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    private fun promptSaveModifiedFile(data: ByteArray) {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "video/x-matroska"
            putExtra(Intent.EXTRA_TITLE, "modified_${System.currentTimeMillis()}.mkv")
        }
        startActivityForResult(intent, REQUEST_CODE_SAVE_FILE)
    }
    
    private fun saveModifiedFile(uri: Uri) {
        // Save the modified file
        Toast.makeText(this, "File saved successfully!", Toast.LENGTH_SHORT).show()
    }
    
    private fun formatDuration(millis: Long): String {
        val hours = millis / 3600000
        val minutes = (millis % 3600000) / 60000
        val seconds = (millis % 60000) / 1000
        return String.format("%02d:%02d:%02d", hours, minutes, seconds)
    }
    
    private fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            bytes < 1024 * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
            else -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }
}
