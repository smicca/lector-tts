package io.github.smicca.lector.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class LectorTtsEngineLockTest {

    private val engine = LectorTtsEngine { File("unused") }

    // Simulates a slow native generate by holding the generate lock on a background thread.
    private fun <T> whileGenerateLockHeld(block: () -> T): T {
        val acquired = CountDownLatch(1)
        val release = CountDownLatch(1)
        val holder = Thread {
            synchronized(engine.generateLock) {
                acquired.countDown()
                release.await(5, TimeUnit.SECONDS)
            }
        }
        holder.start()
        assertTrue(acquired.await(2, TimeUnit.SECONDS))
        try {
            return block()
        } finally {
            release.countDown()
            holder.join(5_000)
        }
    }

    private fun assertPrompt(name: String, action: () -> Unit) {
        val startNs = System.nanoTime()
        val worker = Thread(action)
        worker.start()
        worker.join(2_000)
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000
        assertFalse("$name blocked on the generate lock", worker.isAlive)
        assertTrue("$name took ${elapsedMs}ms", elapsedMs < 100)
    }

    @Test
    fun uiEntryPointsDoNotWaitForInFlightSynthesis() {
        whileGenerateLockHeld {
            assertPrompt("stop") { engine.stop() }
            assertPrompt("setSpeed") { engine.setSpeed(1.5f) }
            assertPrompt("setSpeaker") { engine.setSpeaker(3) }
            assertPrompt("isSpeaking") { engine.isSpeaking }
            assertPrompt("isModelLoaded") { engine.isModelLoaded() }
            assertPrompt("sampleRate") { engine.sampleRate() }
        }
    }

    @Test
    fun speedChangeIsVisibleToNextChunkWhileSynthesisRuns() {
        whileGenerateLockHeld {
            engine.setSpeed(1.25f)
            var seen = 0f
            val reader = Thread { seen = engine.currentSpeed() }
            reader.start()
            reader.join(1_000)
            assertEquals(1.25f, seen, 0.0001f)
        }
    }

    @Test
    fun setSpeedClampsToSupportedRange() {
        engine.setSpeed(5f)
        assertEquals(2.0f, engine.currentSpeed(), 0.0001f)
        engine.setSpeed(0.1f)
        assertEquals(0.5f, engine.currentSpeed(), 0.0001f)
    }
}
