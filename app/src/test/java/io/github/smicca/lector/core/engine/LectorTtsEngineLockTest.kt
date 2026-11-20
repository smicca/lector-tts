package io.github.smicca.lector.core.engine

import io.github.smicca.lector.core.model.InstalledModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class LectorTtsEngineLockTest {

    private val engine = LectorTtsEngine(modelsDirProvider = { File("unused") })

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
    fun chunkAfterSetSpeedUsesNewSpeed() {
        val speeds = mutableListOf<Float>()
        engine.setSpeed(1.0f)
        runBlocking {
            engine.produceChunks(
                chunks = listOf("one", "two", "three"),
                speakerId = null,
                synthesize = { _, _, speed -> speeds += speed; FloatArray(1) }
            ) { index, _, _ ->
                // The user drags the slider while chunk one is playing.
                if (index == 0) engine.setSpeed(1.6f)
            }
        }
        assertEquals(listOf(1.0f, 1.6f, 1.6f), speeds)
    }

    @Test
    fun speedSetFromAnotherThreadReachesTheNextChunk() {
        val speeds = mutableListOf<Float>()
        val firstChunkStarted = CountDownLatch(1)
        val speedChanged = CountDownLatch(1)
        engine.setSpeed(1.0f)
        val ui = Thread {
            firstChunkStarted.await(2, TimeUnit.SECONDS)
            engine.setSpeed(0.75f)
            speedChanged.countDown()
        }
        ui.start()
        runBlocking {
            engine.produceChunks(
                chunks = listOf("one", "two"),
                speakerId = null,
                synthesize = { _, _, speed ->
                    speeds += speed
                    if (speeds.size == 1) {
                        firstChunkStarted.countDown()
                        speedChanged.await(2, TimeUnit.SECONDS)
                    }
                    FloatArray(1)
                }
            ) { _, _, _ -> }
        }
        ui.join(2_000)
        assertEquals(listOf(1.0f, 0.75f), speeds)
    }

    @Test
    fun modelSwitchPublishesReadinessAndSampleRateTogether() {
        val modelsDir = Files.createTempDirectory("models").toFile()
        File(modelsDir, "a").mkdirs()
        File(modelsDir, "b").mkdirs()
        val loaderEntered = CountDownLatch(1)
        val finishLoad = CountDownLatch(1)
        val switching = LectorTtsEngine({ modelsDir }) { _, model, _ ->
            if (model.folderName == "b") {
                loaderEntered.countDown()
                finishLoad.await(5, TimeUnit.SECONDS)
            }
            FakeSpeechModel(if (model.folderName == "a") 22050 else 44100)
        }
        val modelA = installed("a")
        val modelB = installed("b")

        assertTrue(switching.ensureModelLoaded(modelA))
        assertEquals(22050, switching.sampleRate())

        val loader = Thread { switching.ensureModelLoaded(modelB) }
        loader.start()
        assertTrue(loaderEntered.await(2, TimeUnit.SECONDS))

        // A second caller (the TTS service) asking for B must not see it as ready mid-load.
        var readyRate = -1
        val service = Thread {
            if (switching.ensureModelLoaded(modelB)) readyRate = switching.sampleRate()
        }
        service.start()
        service.join(200)
        assertTrue("B reported ready before its load finished", service.isAlive)
        assertFalse(switching.isModelLoaded())

        finishLoad.countDown()
        loader.join(2_000)
        service.join(2_000)
        assertEquals(44100, readyRate)
        modelsDir.deleteRecursively()
    }

    private fun installed(folder: String) =
        InstalledModel(id = folder, name = folder, folderName = folder, modelType = "KOKORO", sizeBytes = 0, voices = emptyList())

    private class FakeSpeechModel(override val sampleRate: Int) : SpeechModel {
        override fun generate(text: String, speakerId: Int, speed: Float) = FloatArray(1)
        override fun release() = Unit
    }

    @Test
    fun setSpeedClampsToSupportedRange() {
        engine.setSpeed(5f)
        assertEquals(2.0f, engine.currentSpeed(), 0.0001f)
        engine.setSpeed(0.1f)
        assertEquals(0.5f, engine.currentSpeed(), 0.0001f)
    }
}
