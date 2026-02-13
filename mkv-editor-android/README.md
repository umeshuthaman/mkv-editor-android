# MKV Editor for Android

A lightweight Android app for editing MKV files on your mobile device. This app allows you to:

- **Split MKV files** into smaller pieces by file size or duration
- **Set default audio and subtitle tracks** for better media player compatibility
- **View file information** including tracks, codecs, and metadata

## Features

### 1. File Splitting
- Split by file size (MB/GB)
- Split by duration (minutes/seconds)
- Maintains proper MKV structure with headers
- Creates multiple playable MKV files

### 2. Default Track Management
- Set default audio track from multiple audio options
- Set default subtitle track (or disable subtitles)
- Works with all standard media players

### 3. File Information
- View file duration and size
- See all video, audio, and subtitle tracks
- Display codec information and languages

## Building the APK

### Requirements

- Android Studio (latest version)
- JDK 17 or higher
- Android SDK 34
- Kotlin 1.9.0

### Build Steps

1. **Open in Android Studio**
   ```bash
   # Open Android Studio and select "Open an existing project"
   # Navigate to the mkv-editor-android folder
   ```

2. **Sync Gradle**
   - Android Studio will automatically prompt you to sync Gradle
   - Click "Sync Now" and wait for dependencies to download

3. **Build APK**
   - Method 1 (Release APK):
     - Go to `Build` → `Build Bundle(s) / APK(s)` → `Build APK(s)`
     - APK will be in `app/build/outputs/apk/release/`
   
   - Method 2 (Debug APK - faster):
     - Go to `Build` → `Build Bundle(s) / APK(s)` → `Build APK(s)`
     - APK will be in `app/build/outputs/apk/debug/`

4. **Command Line Build (Alternative)**
   ```bash
   cd mkv-editor-android
   ./gradlew assembleDebug    # For debug APK
   ./gradlew assembleRelease  # For release APK
   ```

### Installing the APK

1. Transfer the APK to your Android device
2. Enable "Unknown Sources" in Settings → Security
3. Open the APK file and install
4. Grant storage permissions when prompted

## Usage

### Splitting a File

1. Tap "Select MKV File" and choose your file
2. Wait for the file to be analyzed
3. Tap "Split File"
4. Choose splitting method:
   - **By Size**: Enter size in MB or GB
   - **By Time**: Enter duration in minutes or seconds
5. Tap "Split" and choose where to save the output files

### Setting Default Tracks

1. Select an MKV file
2. View the list of available tracks
3. Tap "Set Default Tracks"
4. Select your preferred:
   - Default audio track (required)
   - Default subtitle track (or "None")
5. Tap "Apply"
6. Save the modified file

## Technical Details

### MKV Parsing

The app implements a custom EBML/Matroska parser that:
- Reads MKV file structure
- Identifies track types (video/audio/subtitle)
- Extracts metadata (codecs, languages, flags)
- Locates cluster boundaries for splitting

### File Splitting Algorithm

- Finds cluster boundaries (keyframes) in the MKV file
- Ensures each output file has proper EBML + Segment headers
- Splits at cluster boundaries to maintain playability
- Supports both size-based and time-based splitting

### Track Modification

- Locates TrackEntry elements in the Tracks section
- Modifies the `FlagDefault` element for selected tracks
- Rebuilds the file with updated track flags
- Preserves all video/audio data without re-encoding

## Limitations

- Large files (> 4GB) may take longer to process
- Splitting requires enough storage for output files
- Modified files must be saved to a new location
- Some corrupted MKV files may not parse correctly

## Troubleshooting

**App crashes when opening file:**
- Ensure you've granted storage permissions
- Check that the file is a valid MKV file
- Try a smaller file first to test

**Split files won't play:**
- Ensure you selected the correct splitting mode
- Some players may not support all MKV features
- Try VLC or MX Player for better compatibility

**Can't find output files:**
- Check the folder you selected for saving
- Look in Downloads or Documents folder
- Use a file manager to search for .mkv files

## Privacy & Permissions

This app requires:
- **Storage Permission**: To read and write MKV files
- No internet permission required
- No data is collected or shared
- All processing happens locally on your device

## Credits

Inspired by the desktop MKVToolNix suite by Moritz Bunkus.
This is an independent mobile implementation, not affiliated with the original project.

## License

MIT License - Feel free to modify and distribute

## Support

For issues or questions:
1. Check the Troubleshooting section
2. Ensure you're using a valid MKV file
3. Try with a smaller test file first

---

**Note**: This is a simplified implementation focused on mobile use. For advanced features, use the desktop MKVToolNix suite.
