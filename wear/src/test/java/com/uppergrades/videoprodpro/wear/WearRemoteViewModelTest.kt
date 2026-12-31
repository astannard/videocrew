package com.uppergrades.videoprodpro.wear

import com.google.common.truth.Truth.assertThat
import com.uppergrades.videoprodpro.shared.WearCommand
import com.uppergrades.videoprodpro.shared.WearRecordingPhase
import com.uppergrades.videoprodpro.shared.WearSceneSummary
import com.uppergrades.videoprodpro.shared.WearTeleprompterState
import com.uppergrades.videoprodpro.wear.data.WearRemoteGateway
import com.uppergrades.videoprodpro.wear.ui.InMemoryWatchResumeStore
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
        override val reviewFrames = MutableStateFlow<List<ByteArray>>(emptyList())

        var started = false
        var stopped = false
        var sendResult = true
        var reviewClearedCount = 0
        val sentCommands = mutableListOf<WearCommand>()

        override fun start() {
            started = true
        }

        override fun stop() {
            stopped = true
        }

        override fun clearReviewFrames() {
            reviewClearedCount++
            reviewFrames.value = emptyList()
        }

        override suspend fun sendCommand(command: WearCommand): Boolean {
            sentCommands.add(command)
            return sendResult
        }
    }

    private val sampleScenes = listOf(
        WearSceneSummary(
            id = "s1-shot1",
            title = "Hook",
            spokenScript = "Hello studio!",
            startDirections = listOf("Smile into lens"),
            endDirections = listOf("Hold 2s"),
            takeCount = 1,
            nextTakeNumber = 2,
            parentSceneTitle = "Episode 1",
            shotNumber = 1,
            totalShotsInScene = 2,
        ),
        WearSceneSummary(
            id = "s1-shot2",
            title = "Demo",
            spokenScript = "Main talking points.",
            takeCount = 0,
            nextTakeNumber = 1,
            parentSceneTitle = "Episode 1",
            shotNumber = 2,
            totalShotsInScene = 2,
        ),
        WearSceneSummary(
            id = "s2-shot1",
            title = "Outro",
            spokenScript = "Thanks for watching!",
            takeCount = 0,
            nextTakeNumber = 1,
            parentSceneTitle = "Episode 2",
            shotNumber = 1,
            totalShotsInScene = 1,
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
    fun resumeDefaultsToFirstUnrecordedShotAndPersistsLastSelected() = runTest {
        val gateway = FakeWearRemoteGateway()
        val resumeStore = InMemoryWatchResumeStore()
        gateway.scenes.value = sampleScenes

        val viewModel = WearRemoteViewModel(gateway, resumeStore)
        advanceUntilIdle()

        // Shot 1 already has 1 take, so smart resume defaults to Shot 2 (first unrecorded)
        assertThat(viewModel.uiState.value.resumeScene?.id).isEqualTo("s1-shot2")
        assertThat(viewModel.uiState.value.shotPositionInScene).isEqualTo(2 to 2)
        assertThat(viewModel.uiState.value.sceneGroups).hasSize(2)
        assertThat(viewModel.uiState.value.sceneGroups[0].groupTitle).isEqualTo("Episode 1")
        assertThat(viewModel.uiState.value.sceneGroups[0].completedCount).isEqualTo(1)

        // Selecting Shot 1 updates persisted resume store
        viewModel.selectScene("s1-shot1")
        advanceUntilIdle()

        assertThat(resumeStore.getLastSceneId()).isEqualTo("s1-shot1")
        assertThat(viewModel.uiState.value.activeSceneId).isEqualTo("s1-shot1")
        assertThat(gateway.sentCommands).containsExactly(WearCommand.SelectScene("s1-shot1"))
    }

    @Test
    fun advanceToNextShotStaysWithinSceneAndExposesNextSceneFirstShot() = runTest {
        val gateway = FakeWearRemoteGateway()
        gateway.scenes.value = sampleScenes
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()

        viewModel.selectScene("s1-shot1")
        advanceUntilIdle()

        // Shot 1 -> Shot 2 stays inside Episode 1
        assertThat(viewModel.uiState.value.hasNextShotInScene).isTrue()
        val nextId = viewModel.advanceToNextShotInScene()
        advanceUntilIdle()
        assertThat(nextId).isEqualTo("s1-shot2")
        assertThat(viewModel.uiState.value.activeSceneId).isEqualTo("s1-shot2")

        // Shot 2 is the final shot of Episode 1 -> advanceToNextShotInScene returns null (Scene Complete!)
        assertThat(viewModel.uiState.value.hasNextShotInScene).isFalse()
        assertThat(viewModel.advanceToNextShotInScene()).isNull()

        // Explicit startNextScene advances to Episode 2
        assertThat(viewModel.uiState.value.nextSceneFirstShot?.id).isEqualTo("s2-shot1")
        val nextSceneId = viewModel.startNextScene()
        advanceUntilIdle()
        assertThat(nextSceneId).isEqualTo("s2-shot1")
        assertThat(viewModel.uiState.value.activeSceneId).isEqualTo("s2-shot1")
    }

    @Test
    fun outOfOrderShotsDriveContinueAndNextShotInScriptOrder() = runTest {
        fun shot(id: String, scene: String, number: Int, takes: Int = 0) = WearSceneSummary(
            id = id,
            title = "$scene · Shot $number",
            spokenScript = "",
            takeCount = takes,
            parentSceneTitle = scene,
            shotNumber = number,
            totalShotsInScene = 3,
        )
        val gateway = FakeWearRemoteGateway()
        gateway.scenes.value = listOf(
            // Scene order comes from where each scene first appears in the phone's list;
            // the shots themselves arrive shuffled and interleaved.
            shot("a3", "Scene A", 3),
            shot("b2", "Scene B", 2),
            shot("b1", "Scene B", 1),
            shot("a2", "Scene A", 2),
            shot("b3", "Scene B", 3),
            shot("a1", "Scene A", 1, takes = 1),
        )
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.scenes.map { it.id }).containsExactly("a1", "a2", "a3", "b1", "b2", "b3").inOrder()
        assertThat(state.sceneGroups.map { it.groupTitle }).containsExactly("Scene A", "Scene B").inOrder()
        // Continue Shoot: the first unfilmed shot in script order
        assertThat(state.resumeScene?.id).isEqualTo("a2")
        assertThat(state.shotPositionInScene).isEqualTo(2 to 3)

        assertThat(viewModel.advanceToNextShotInScene()).isEqualTo("a3")
        advanceUntilIdle()
        assertThat(viewModel.advanceToNextShotInScene()).isNull()
        assertThat(viewModel.uiState.value.nextSceneFirstShot?.id).isEqualTo("b1")
        assertThat(viewModel.startNextScene()).isEqualTo("b1")
        advanceUntilIdle()
        assertThat(viewModel.advanceToNextShotInScene()).isEqualTo("b2")
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.currentSceneShots.map { it.id })
            .containsExactly("b1", "b2", "b3").inOrder()
    }

    @Test
    fun reviewAndRetakeDiscardAndKeepClearReviewAndSendCommands() = runTest {
        val gateway = FakeWearRemoteGateway()
        gateway.scenes.value = sampleScenes
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()

        // Complete a take on Shot 1
        gateway.reviewFrames.value = listOf(byteArrayOf(1, 2, 3))
        gateway.teleprompterState.value = WearTeleprompterState(
            activeSceneId = "s1-shot1",
            phase = WearRecordingPhase.TAKE_COMPLETED,
            lastSavedTakeId = "take-101",
            lastSavedTakeName = "Hook.mp4",
            lastSavedDurationMs = 12_000L,
        )
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.showTakeCompleted).isTrue()
        assertThat(viewModel.reviewFrames.value).hasSize(1)

        // Retake (Discard) clears review frames and sends DiscardLastTake (returns to Briefing)
        viewModel.retakeDiscard()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.showTakeCompleted).isFalse()
        assertThat(viewModel.reviewFrames.value).isEmpty()
        assertThat(gateway.sentCommands.last()).isEqualTo(WearCommand.DiscardLastTake)

        // Retake (Keep) sends KeepAndRetake
        viewModel.retakeKeep()
        advanceUntilIdle()
        assertThat(gateway.sentCommands.last()).isEqualTo(WearCommand.KeepAndRetake)
    }

    @Test
    fun cancelRecordingAndEndShootAndReplaySendExpectedCommands() = runTest {
        val gateway = FakeWearRemoteGateway()
        gateway.scenes.value = sampleScenes
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()

        viewModel.cancelRecording()
        viewModel.requestReviewReplay()
        viewModel.endShoot()
        advanceUntilIdle()

        assertThat(gateway.sentCommands).containsExactly(
            WearCommand.CancelRecording,
            WearCommand.RequestReviewReplay,
            WearCommand.EndShoot,
        ).inOrder()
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
