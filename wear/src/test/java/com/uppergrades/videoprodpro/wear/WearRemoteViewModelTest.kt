package com.uppergrades.videoprodpro.wear

import com.google.common.truth.Truth.assertThat
import com.uppergrades.videoprodpro.shared.WearCommand
import com.uppergrades.videoprodpro.shared.WearRecordingPhase
import com.uppergrades.videoprodpro.shared.WearSceneSummary
import com.uppergrades.videoprodpro.shared.WearTeleprompterState
import com.uppergrades.videoprodpro.wear.data.WearRemoteGateway
import com.uppergrades.videoprodpro.wear.ui.WearRemoteViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(JUnit4::class)
class WearRemoteViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeWearRemoteGateway : WearRemoteGateway {
        override val isPhoneConnected = MutableStateFlow(true)
        override val scenes = MutableStateFlow<List<WearSceneSummary>>(emptyList())
        override val teleprompterState = MutableStateFlow(WearTeleprompterState())
        override val previewFrameBytes = MutableStateFlow<ByteArray?>(null)

        var started = false
        var stopped = false
        var sendResult = true
        val sentCommands = mutableListOf<WearCommand>()

        override fun start() {
            started = true
        }

        override fun stop() {
            stopped = true
        }

        override suspend fun sendCommand(command: WearCommand): Boolean {
            sentCommands.add(command)
            return sendResult
        }
    }

    private val sampleScenes = listOf(
        WearSceneSummary(
            id = "scene-1",
            title = "Scene 1 - Intro",
            spokenScript = "Hello studio!",
            takeCount = 0,
            nextTakeNumber = 1,
        ),
        WearSceneSummary(
            id = "scene-2",
            title = "Scene 2 - Body",
            spokenScript = "Main talking points.",
            takeCount = 1,
            nextTakeNumber = 2,
        ),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun syncsScenesAndSelectsScene() = runTest {
        val gateway = FakeWearRemoteGateway()
        gateway.scenes.value = sampleScenes

        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()

        assertThat(gateway.started).isTrue()
        assertThat(viewModel.uiState.value.scenes).hasSize(2)
        assertThat(viewModel.uiState.value.activeSceneId).isEqualTo("scene-1")
        assertThat(viewModel.uiState.value.hasNextScene).isTrue()
        assertThat(viewModel.uiState.value.nextSceneTitle).isEqualTo("Scene 2 - Body")

        viewModel.selectScene("scene-2")
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.activeSceneId).isEqualTo("scene-2")
        assertThat(viewModel.uiState.value.hasNextScene).isFalse()
        assertThat(gateway.sentCommands).containsExactly(WearCommand.SelectScene("scene-2"))
    }

    @Test
    fun takeCompletedShowsCompletionAndReshootDismissesIt() = runTest {
        val gateway = FakeWearRemoteGateway()
        gateway.scenes.value = sampleScenes
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()

        // Complete a take on scene-1
        gateway.teleprompterState.value = WearTeleprompterState(
            activeSceneId = "scene-1",
            phase = WearRecordingPhase.TAKE_COMPLETED,
            lastSavedTakeId = "take-101",
            lastSavedTakeName = "Scene 1 - Intro.mp4",
            lastSavedDurationMs = 15_000L,
        )
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.showTakeCompleted).isTrue()

        // Trigger reshoot (keep take & record next take)
        viewModel.reshoot()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.showTakeCompleted).isFalse()
        assertThat(gateway.sentCommands.last()).isEqualTo(WearCommand.Reshoot)
    }

    @Test
    fun discardAndReshootAndNextSceneAdvanceCorrectly() = runTest {
        val gateway = FakeWearRemoteGateway()
        gateway.scenes.value = sampleScenes
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()

        viewModel.discardAndReshoot()
        advanceUntilIdle()
        assertThat(gateway.sentCommands.last()).isEqualTo(WearCommand.DiscardAndReshoot)

        val nextId = viewModel.nextScene()
        advanceUntilIdle()
        assertThat(nextId).isEqualTo("scene-2")
        assertThat(viewModel.uiState.value.activeSceneId).isEqualTo("scene-2")
        assertThat(gateway.sentCommands.last()).isEqualTo(WearCommand.NextScene)

        // Calling nextScene on the last scene returns null and sends no command
        val countBefore = gateway.sentCommands.size
        assertThat(viewModel.nextScene()).isNull()
        advanceUntilIdle()
        assertThat(gateway.sentCommands).hasSize(countBefore)
    }

    @Test
    fun unreachablePhoneSetsConnectionWarning() = runTest {
        val gateway = FakeWearRemoteGateway()
        gateway.sendResult = false
        gateway.scenes.value = sampleScenes
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()

        viewModel.toggleRecord()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.connectionWarning).isNotNull()
    }

    @Test
    fun previewLifecycleAndFlipCameraCommandsAndFrameFlow() = runTest {
        val gateway = FakeWearRemoteGateway()
        gateway.scenes.value = sampleScenes
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()

        viewModel.startPreview()
        viewModel.flipCamera()
        val fakeJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x42)
        gateway.previewFrameBytes.value = fakeJpeg
        advanceUntilIdle()

        assertThat(viewModel.previewFrameBytes.value).isEqualTo(fakeJpeg)
        assertThat(gateway.sentCommands).containsAtLeast(
            WearCommand.StartPreview,
            WearCommand.FlipCamera,
        ).inOrder()

        viewModel.stopPreview()
        advanceUntilIdle()
        assertThat(gateway.sentCommands.last()).isEqualTo(WearCommand.StopPreview)
    }
}
