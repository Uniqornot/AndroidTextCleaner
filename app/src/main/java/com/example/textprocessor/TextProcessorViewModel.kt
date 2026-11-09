package com.example.textprocessor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Keeps text across rotations without putting large user documents into a Bundle. */
class TextProcessorViewModel : ViewModel() {
    var inputText by mutableStateOf(""); private set
    var outputText by mutableStateOf(""); private set
    var inputStats by mutableStateOf(TextStats()); private set
    var outputStats by mutableStateOf(TextStats()); private set
    var selectedTab by mutableStateOf(0); private set
    var isProcessing by mutableStateOf(false); private set
    var errorMessage by mutableStateOf<String?>(null); private set
    private var processing: Job? = null
    private var statistics: Job? = null
    private var revision = 0L

    fun selectTab(index: Int) { selectedTab = index.coerceIn(0, 1) }
    fun clearError() { errorMessage = null }

    fun updateInput(value: String) {
        cancelProcessing()
        inputText = value
        statistics?.cancel()
        if (value.isEmpty()) { inputStats = TextStats(); return }
        statistics = viewModelScope.launch {
            inputStats = withContext(Dispatchers.Default) { TextProcessor.computeStats(value) }
        }
    }

    fun clearInput() {
        updateInput("")
        outputText = ""
        outputStats = TextStats()
        selectedTab = 0
    }

    fun clearOutput() {
        cancelProcessing()
        outputText = ""
        outputStats = TextStats()
    }

    fun process(transform: (String) -> String) {
        cancelProcessing()
        val request = revision
        val source = inputText
        isProcessing = true
        errorMessage = null
        processing = viewModelScope.launch {
            try {
                val (text, stats) = withContext(Dispatchers.Default) {
                    val result = transform(source)
                    result to TextProcessor.computeStats(result)
                }
                if (request == revision) {
                    outputText = text
                    outputStats = stats
                    selectedTab = 1
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (request == revision) errorMessage = "Не удалось обработать текст. Попробуйте ещё раз."
            } finally {
                if (request == revision) isProcessing = false
            }
        }
    }

    private fun cancelProcessing() {
        revision++
        processing?.cancel()
        isProcessing = false
    }
}
