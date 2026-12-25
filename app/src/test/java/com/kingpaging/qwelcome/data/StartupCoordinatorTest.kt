package com.kingpaging.qwelcome.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class StartupCoordinatorTest {
    @Test
    fun `settings that could not be read can be tried again`() =
        runTest {
            var attempts = 0
            val coordinator =
                StartupCoordinator(
                    scope = backgroundScope,
                    initialize = { if (attempts++ == 0) throw IOException("temporarily unavailable") },
                )
            coordinator.retry()
            runCurrent()
            assertEquals(AppStartupState.Failed, coordinator.state.value)
            coordinator.retry()
            runCurrent()
            assertEquals(AppStartupState.Ready, coordinator.state.value)
        }
}
