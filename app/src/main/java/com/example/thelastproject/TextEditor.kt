package com.example.thelastproject

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import java.util.*

class TextEditor(private val context: Context) {
    private val undoStack = Stack<String>()
    private val redoStack = Stack<String>()
    private var isUndoRedo = false

    fun setupUndoRedo(editText: EditText) {
        // Initialize with empty text
        undoStack.push("")

        editText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                if (!isUndoRedo && s != null) {
                    undoStack.push(s.toString())
                    redoStack.clear()

                    // Limit stack size to prevent memory issues
                    if (undoStack.size > 50) {
                        undoStack.removeElementAt(0)
                    }
                }
            }
        })
    }

    fun undo(editText: EditText): Boolean {
        if (undoStack.size > 1) {
            isUndoRedo = true
            redoStack.push(undoStack.pop())
            editText.setText(undoStack.peek())
            editText.setSelection(editText.text.length)
            isUndoRedo = false
            return true
        }
        return false
    }

    fun redo(editText: EditText): Boolean {
        if (redoStack.isNotEmpty()) {
            isUndoRedo = true
            val text = redoStack.pop()
            undoStack.push(text)
            editText.setText(text)
            editText.setSelection(editText.text.length)
            isUndoRedo = false
            return true
        }
        return false
    }

    fun getWordCount(text: String): Int {
        return if (text.trim().isEmpty()) 0 else text.trim().split("\\s+".toRegex()).size
    }

    fun getCharacterCount(text: String): Int {
        return text.length
    }
}