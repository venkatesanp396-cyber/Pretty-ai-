package com.example.data.ai

import android.graphics.Bitmap
import com.example.data.local.MessageRole
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.Locale

data class ChatTurn(
    val role: MessageRole,
    val content: String
)

data class AssistantReplyChunk(
    val accumulatedText: String,
    val isComplete: Boolean
)

/**
 * Single AI abstraction for Chat, Voice, and Photo Editing.
 */
interface AssistantRepository {
    val isSampleMode: Boolean

    fun sendMessageStream(
        history: List<ChatTurn>,
        prompt: String,
        isVoiceMode: Boolean
    ): Flow<AssistantReplyChunk>

    suspend fun editPhoto(
        inputBitmap: Bitmap,
        instruction: String
    ): Bitmap
}

class SampleAssistantRepository : AssistantRepository {
    override val isSampleMode: Boolean = true

    override fun sendMessageStream(
        history: List<ChatTurn>,
        prompt: String,
        isVoiceMode: Boolean
    ): Flow<AssistantReplyChunk> = flow {
        val fullResponse = buildSampleResponse(prompt)
        val words = fullResponse.split(" ")
        val builder = StringBuilder()
        for (index in words.indices) {
            if (index > 0) builder.append(' ')
            builder.append(words[index])
            val isLast = index == words.lastIndex
            emit(AssistantReplyChunk(builder.toString(), isComplete = isLast))
            if (!isLast) {
                delay(24L)
            }
        }
    }

    override suspend fun editPhoto(inputBitmap: Bitmap, instruction: String): Bitmap {
        throw UnsupportedOperationException("Photo editing requires Firebase AI Logic.")
    }

    private fun buildSampleResponse(prompt: String): String {
        val normalized = prompt.trim().lowercase(Locale.getDefault())
        return when {
            normalized.contains("name") || normalized.contains("origin") || normalized.contains("why pretty") -> {
                "The origin of the name Pretty AI is a long story! I'm Pretty AI, Venkat's creation."
            }
            normalized.contains("who") && (normalized.contains("made") || normalized.contains("created") || normalized.contains("own") || normalized.contains("venkat")) -> {
                "I'm Pretty AI, created and owned by Venkat—a resilient 22-year-old entrepreneur and driver with diverse hands-on experience who built this app to help others."
            }
            else -> {
                "I'm Pretty AI, Venkat's creation. (Sample response — live Gemini AI requires Firebase setup.)"
            }
        }
    }
}
