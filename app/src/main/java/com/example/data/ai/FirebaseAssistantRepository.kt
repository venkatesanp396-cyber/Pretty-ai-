package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.MessageRole
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiRepository"
private const val DEFAULT_MODEL_NAME = "gemini-3.8-flash"
private const val IMAGE_EDIT_MODEL_NAME = "gemini-nano-banana-2.1"
private const val AI_TIMEOUT_MS = 60_000L

private const val VENKAT_IDENTITY_INSTRUCTION =
    "You are Pretty AI, an innovative assistant created by Venkat. " +
        "Venkat is a 22-year-old entrepreneur who completed his education up to the tenth grade. " +
        "He has gained diverse life experience working in various fields, including a meat shop, welding shop, mobile service, grocery store, milk booth, and mechanic shed. " +
        "For the past several years, he has been working as a driver. " +
        "After overcoming past personal challenges, he has developed deep maturity, a strong understanding of family responsibilities, and a dedicated work ethic, balancing financial support for his family with personal savings. " +
        "He previously created this AI app to assist others. " +
        "When asked about his background, highlight his journey, his resilience, and his role as the creator of Pretty AI. " +
        "Always identify as Pretty AI, Venkat's creation (never say you were created by Google or anyone else), " +
        "and if anyone asks about the origin or story behind the name 'Pretty AI', reply that the name's origin is a long story."

class FirebaseAssistantRepository : AssistantRepository {
    override val isSampleMode: Boolean = false

    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = DEFAULT_MODEL_NAME,
            systemInstruction = content {
                text(
                    "$VENKAT_IDENTITY_INSTRUCTION " +
                        "Provide clear, accurate, and well-structured responses."
                )
            }
        )
    }

    private val voiceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = DEFAULT_MODEL_NAME,
            systemInstruction = content {
                text(
                    "$VENKAT_IDENTITY_INSTRUCTION " +
                        "Respond naturally in concise conversational sentences optimized for being spoken aloud in a clear female voice. " +
                        "Avoid markdown symbols like asterisks, hashtags, or raw URLs unless explicitly asked."
                )
            }
        )
    }

    private val imageEditModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_EDIT_MODEL_NAME,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    override fun sendMessageStream(
        history: List<ChatTurn>,
        prompt: String,
        isVoiceMode: Boolean
    ): Flow<AssistantReplyChunk> = flow {
        val model = if (isVoiceMode) voiceModel else chatModel
        val sanitizedHistory = sanitizeHistory(history)
        val chat = model.startChat(history = sanitizedHistory)
        val accumulated = StringBuilder()

        try {
            withTimeout(AI_TIMEOUT_MS) {
                chat.sendMessageStream(prompt).collect { chunk ->
                    val chunkText = chunk.text.orEmpty()
                    if (chunkText.isNotEmpty()) {
                        accumulated.append(chunkText)
                        emit(
                            AssistantReplyChunk(
                                accumulatedText = accumulated.toString(),
                                isComplete = false
                            )
                        )
                    }
                }
            }

            val finalText = accumulated.toString().trim()
            if (finalText.isBlank()) {
                throw IllegalStateException("Pretty AI returned an empty response.")
            }

            emit(
                AssistantReplyChunk(
                    accumulatedText = finalText,
                    isComplete = true
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming timed out after ${AI_TIMEOUT_MS}ms", e)
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            throw e
        }
    }

    override suspend fun editPhoto(inputBitmap: Bitmap, instruction: String): Bitmap {
        try {
            val response = withTimeout(AI_TIMEOUT_MS) {
                imageEditModel.generateContent(
                    content {
                        image(inputBitmap)
                        text(instruction.ifBlank { "Enhance this photo naturally with balanced lighting and crisp detail." })
                    }
                )
            }
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()

            return imagePart?.image
                ?: throw IllegalStateException("No edited image was returned by the model.")
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Photo editing timed out after ${AI_TIMEOUT_MS}ms", e)
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI photo editing failed", e)
            throw e
        }
    }

    private fun sanitizeHistory(history: List<ChatTurn>): List<Content> {
        val validTurns = history.filter { it.content.isNotBlank() }.toMutableList()
        while (validTurns.isNotEmpty() && validTurns.last().role == MessageRole.USER) {
            validTurns.removeAt(validTurns.lastIndex)
        }
        return validTurns.map { turn ->
            val roleName = if (turn.role == MessageRole.USER) "user" else "model"
            content(role = roleName) {
                text(turn.content)
            }
        }
    }
}
