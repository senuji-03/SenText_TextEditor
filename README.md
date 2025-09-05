# 📱 Advanced Mobile Code Editor

A powerful, feature-rich code editor for Android that brings desktop IDE functionality to your mobile device. Write, edit, and compile code on the go with advanced syntax highlighting and remote compilation support.



## ✨ Features

### 🔧 Core Editor Features
- **Multi-language Support**: Kotlin, Java, Python, C/C++, HTML, JavaScript
- **Advanced File Management**: Create, open, save files with proper encoding
- **Smart Text Editing**: Unlimited undo/redo, find & replace, word count
- **Clipboard Operations**: Copy, cut, paste, select all with visual feedback
- **Auto-save**: Never lose your work again

### 🎨 Syntax Highlighting
- **Real-time Highlighting**: Keywords, strings, comments, and numbers
- **Multiple Languages**: Configurable JSON-based highlighting rules
- **Professional Theme**: Dark theme optimized for coding
- **Custom Patterns**: Regex-based token recognition

### 🔗 Desktop Integration
- **Remote Compilation**: Compile code on your desktop via ADB connection
- **Real-time Feedback**: Compilation progress and error reporting
- **Error Highlighting**: Visual indication of compilation errors
- **Auto-discovery**: Automatic gateway IP detection

### 💎 Polish & UX
- **Material Design**: Modern, intuitive interface
- **Responsive Design**: Smooth animations and interactions
- **Error Handling**: Graceful failure recovery
- **Visual Feedback**: Toast messages and status indicators

## 📸 Screenshots
![WhatsApp Image 2025-09-05 at 10 28 13_bbb938c7](https://github.com/user-attachments/assets/2de9a6d9-2192-49ea-949e-6a5f03566caa)
![WhatsApp Image 2025-09-05 at 10 28 15_e1a435ee](https://github.com/user-attachments/assets/40a4678b-67c7-4ff9-a8c6-162f5f4fa48f)


## 🚀 Quick Start

### Prerequisites
- Android device with API Level 21+ (Android 5.0)
- Desktop computer with Java 11+ for compilation features
- Network connectivity between devices

### Installation

1. **Download APK**
  

2. **Install on Device**
   - Enable "Install from Unknown Sources" in Android settings
   - Install the generated APK
   - Grant storage and network permissions

3. **Setup Desktop Server** (Optional - for compilation)
   ```bash
   # Download and run the server
   java -jar kotlin-compiler-server.jar
   ```

### First Run
1. Launch the app
2. Create a new file or open existing one
3. Start coding with syntax highlighting
4. For compilation: Connect to desktop server using the IP address

## 🏗️ Architecture

```
MainActivity (Main Controller)
├── TextEditor (Text manipulation & undo/redo)
├── FileManager (File I/O operations)
├── SyntaxHighlighter (Language highlighting)
├── ConfigManager (Configuration handling)
└── AdbConnectionManager (Network communication)
```

### Tech Stack
- **Language**: Kotlin
- **Architecture**: MVVM with helper classes
- **UI**: Material Design Components
- **Network**: Socket-based communication
- **Minimum SDK**: API 21 (Android 5.0)

## 📖 Usage

### Basic Operations
- **New File**: Tap the "+" icon and select file type
- **Open File**: Tap the folder icon and browse files
- **Save**: Use the save button or rely on auto-save
- **Edit**: Full text editing with undo/redo support

### Advanced Features
- **Find & Replace**: Search and replace text with options
- **Compilation**: Connect to desktop for remote compilation
- **Multi-language**: Automatic syntax highlighting based on file extension
- **Statistics**: Real-time word and character count


### Desktop Server
For compilation features, ensure the desktop server is running:
```bash
java -jar kotlin-compiler-server.jar --port 8080
```

## 🧪 Testing

The app includes comprehensive testing for:
- ✅ File operations (create, open, save)
- ✅ Text editing features (undo/redo, find/replace)
- ✅ Syntax highlighting across languages
- ✅ Network communication with desktop

Performance metrics:
- **App Launch**: < 2 seconds
- **File Load**: < 1 second
- **Syntax Highlighting**: Real-time
- **Network Response**: < 5 seconds

## 🛠️ Development

### Setup Development Environment
```bash
# Clone the repository
git clone https://github.com/yourusername/mobile-code-editor.git
cd mobile-code-editor

# Open in Android Studio
# Build and run on device or emulator
```

### Project Structure
```
app/src/main/java/com/example/thelastproject/
├── MainActivity.kt              # Main application controller
├── TextEditor.kt               # Text editing functionality
├── FileManager.kt              # File I/O operations
├── SyntaxHighlighter.kt        # Code highlighting
├── ConfigManager.kt            # Configuration management
├── AdbConnectionManager.kt     # Network communication
└── LanguageConfig.kt           # Data models
```

### FAQ

**Q: Can I compile code without a desktop connection?**
A: Currently, compilation requires a desktop server. Local compilation is planned for future releases.

**Q: Which programming languages are supported?**
A: Syntax highlighting supports Kotlin, Java, Python, C/C++, HTML, and JavaScript. Compilation currently supports Kotlin.

**Q: How do I add custom syntax highlighting?**
A: Modify the `syntax_configs.json` file to add new language patterns and colors.

## 📄 License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## 🙏 Acknowledgments

- Google Material Design for UI guidelines
- JetBrains for Kotlin language support
- Android development community for inspiration and resource


**Made with ❤️ for the mobile development community**
