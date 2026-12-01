package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.SampleAssistantRepository
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Pretty AI", appName)
    }

    @Test
    fun `sample assistant identifies as Venkat creation`() = runTest {
        val repo = SampleAssistantRepository()
        val finalChunk = repo.sendMessageStream(
            history = emptyList(),
            prompt = "Why are you named Pretty AI?",
            isVoiceMode = false
        ).last()

        assertTrue(finalChunk.isComplete)
        assertTrue(finalChunk.accumulatedText.contains("long story"))
        assertTrue(finalChunk.accumulatedText.contains("Venkat"))
    }
}
