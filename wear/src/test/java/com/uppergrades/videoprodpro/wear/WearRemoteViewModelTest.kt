package com.uppergrades.videoprodpro.wear

import com.google.common.truth.Truth.assertThat
import com.uppergrades.videoprodpro.shared.WearCommand
import com.uppergrades.videoprodpro.shared.WearCommandResult
import com.uppergrades.videoprodpro.shared.WearRecordingPhase
import com.uppergrades.videoprodpro.shared.WearSceneSummary
import com.uppergrades.videoprodpro.shared.WearTeleprompterState
import com.uppergrades.videoprodpro.wear.data.WearRemoteGateway
import com.uppergrades.videoprodpro.wear.ui.InMemoryWatchResumeStore
import com.uppergrades.videoprodpro.wear.ui.PendingDiscard
import com.uppergrades.videoprodpro.wear.ui.WatchWarning
import com.uppergrades.videoprodpro.wear.ui.WearRemoteViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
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
        var sendResult = WearCommandResult.DONE
        val sentShots = mutableListOf<String?>()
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

        override suspend fun sendCommand(command: WearCommand, sceneId: String?): WearCommandResult {
            sentShots.add(sceneId)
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

        // Retake (Discard) clears review frames and, once Undo has run out, deletes that take
        viewModel.retakeDiscard("s1-shot1", "take-101")
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.showTakeCompleted).isFalse()
        assertThat(viewModel.reviewFrames.value).isEmpty()
        assertThat(gateway.sentCommands.last()).isEqualTo(WearCommand.DiscardTake("s1-shot1", "take-101"))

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
        gateway.sendResult = WearCommandResult.UNREACHABLE
        gateway.scenes.value = sampleScenes
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()

        viewModel.toggleRecord()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.warning).isEqualTo(WatchWarning.UNREACHABLE)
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

    private fun phoneState(
        sceneId: String,
        phase: WearRecordingPhase = WearRecordingPhase.IDLE,
        cancelledTakeId: String? = null,
        isPhoneAppOpen: Boolean = true,
    ) = WearTeleprompterState(
        activeSceneId = sceneId,
        phase = phase,
        cancelledTakeId = cancelledTakeId,
        isPhoneAppOpen = isPhoneAppOpen,
    )

    @Test
    fun watchFollowsThePhoneToAnotherShot() = runTest {
        val gateway = FakeWearRemoteGateway()
        gateway.scenes.value = sampleScenes
        gateway.teleprompterState.value = phoneState("s1-shot1")
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()
        viewModel.selectScene("s1-shot1")
        advanceUntilIdle()

        gateway.teleprompterState.value = phoneState("s1-shot2")
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.activeSceneId).isEqualTo("s1-shot2")

        viewModel.toggleRecord()
        advanceUntilIdle()
        assertThat(gateway.sentShots.last()).isEqualTo("s1-shot2")
    }

    @Test
    fun oldPhoneUpdateDoesNotPullTheWatchBackFromAShotJustPicked() = runTest {
        val gateway = FakeWearRemoteGateway()
        gateway.scenes.value = sampleScenes
        gateway.teleprompterState.value = phoneState("s1-shot1", WearRecordingPhase.TAKE_COMPLETED)
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()

        viewModel.selectScene("s1-shot2")
        gateway.teleprompterState.value = phoneState("s1-shot1", WearRecordingPhase.IDLE)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.activeSceneId).isEqualTo("s1-shot2")
    }

    @Test
    fun refusedRecordMovesTheWatchToThePhonesShotAndSaysSo() = runTest {
        val gateway = FakeWearRemoteGateway()
        gateway.scenes.value = sampleScenes
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()
        viewModel.selectScene("s2-shot1")
        gateway.teleprompterState.value = phoneState("s1-shot1")
        advanceUntilIdle()

        gateway.sendResult = WearCommandResult.DIFFERENT_SHOT
        viewModel.toggleRecord()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.activeSceneId).isEqualTo("s1-shot1")
        assertThat(viewModel.uiState.value.warning).isEqualTo(WatchWarning.DIFFERENT_SHOT)
    }

    @Test
    fun undoKeepsTheTake() = runTest {
        val gateway = FakeWearRemoteGateway()
        gateway.scenes.value = sampleScenes
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()

        viewModel.retakeDiscard("s1-shot1", "take-101")
        runCurrent()
        advanceTimeBy(WearRemoteViewModel.UNDO_MS - 1)
        assertThat(viewModel.uiState.value.pendingDiscard).isEqualTo(PendingDiscard("s1-shot1", "take-101"))

        viewModel.undoDiscard()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.pendingDiscard).isNull()
        assertThat(gateway.sentCommands.filterIsInstance<WearCommand.DiscardTake>()).isEmpty()
    }

    @Test
    fun cancelTakeDeletesOnlyTheTakeCancelledHere() = runTest {
        val gateway = FakeWearRemoteGateway()
        gateway.scenes.value = sampleScenes
        // Left over from an earlier session: must never be deleted
        gateway.teleprompterState.value = phoneState("s1-shot1", cancelledTakeId = "old")
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()

        gateway.teleprompterState.value = phoneState("s1-shot1", WearRecordingPhase.RECORDING)
        advanceUntilIdle()
        viewModel.cancelRecording()
        advanceUntilIdle()
        gateway.teleprompterState.value = phoneState("s1-shot1", cancelledTakeId = "new")
        advanceUntilIdle()

        assertThat(gateway.sentCommands.filterIsInstance<WearCommand.DiscardTake>())
            .containsExactly(WearCommand.DiscardTake("s1-shot1", "new"))
    }

    @Test
    fun failedDeleteSaysTheTakeWasKept() = runTest {
        val gateway = FakeWearRemoteGateway()
        gateway.scenes.value = sampleScenes
        gateway.sendResult = WearCommandResult.PHONE_APP_CLOSED
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()

        viewModel.retakeDiscard("s1-shot1", "take-101")
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.warning).isEqualTo(WatchWarning.TAKE_KEPT)
    }

    @Test
    fun phoneAppClosedWarningClearsWhenItOpens() = runTest {
        val gateway = FakeWearRemoteGateway()
        gateway.scenes.value = sampleScenes
        gateway.teleprompterState.value = phoneState("s1-shot1", isPhoneAppOpen = false)
        gateway.sendResult = WearCommandResult.PHONE_APP_CLOSED
        val viewModel = WearRemoteViewModel(gateway)
        advanceUntilIdle()

        viewModel.toggleRecord()
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.warning).isEqualTo(WatchWarning.PHONE_APP_CLOSED)

        gateway.teleprompterState.value = phoneState("s1-shot1", isPhoneAppOpen = true)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.warning).isNull()
    }
}
