package com.example.textprocessor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.delay
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class TextProcessorViewModelTest {
    @Before fun mainDispatcher() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun resetDispatcher() { Dispatchers.resetMain() }

    private suspend fun waitFor(done: () -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(5000) { while (!done()) delay(5) }
    }

    @Test fun processing_updatesResultStatsAndTab() = runTest {
        val vm = TextProcessorViewModel()
        vm.updateInput("«текст» — 100")
        vm.process(TextProcessor::fullClean)
        waitFor { !vm.isProcessing }
        assertEquals("\"текст\" - 100", vm.outputText)
        assertEquals(2, vm.outputStats.words)
        assertEquals(1, vm.selectedTab)
        waitFor { vm.inputStats.words == 2 }
        vm.clearInput()
        assertEquals("", vm.inputText)
        assertEquals("", vm.outputText)
        assertEquals(TextStats(), vm.inputStats)
        assertEquals(TextStats(), vm.outputStats)
        assertEquals(0, vm.selectedTab)
    }
    @Test fun inputEdit_dropsStaleBackgroundResult() = runTest {
        val vm = TextProcessorViewModel()
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val finished = CountDownLatch(1)
        vm.updateInput("старый")
        vm.process { started.countDown(); release.await(5, TimeUnit.SECONDS); finished.countDown(); "устаревший" }
        assertTrue(withContext(Dispatchers.IO) { started.await(5, TimeUnit.SECONDS) })
        vm.updateInput("новый")
        release.countDown()
        assertTrue(withContext(Dispatchers.IO) { finished.await(5, TimeUnit.SECONDS) })
        withContext(Dispatchers.Default) { delay(50) }
        assertEquals("новый", vm.inputText)
        assertEquals("", vm.outputText)
        assertFalse(vm.isProcessing)
    }
    @Test fun exception_restoresUiStateWithoutLeakingInput() = runTest {
        val vm = TextProcessorViewModel()
        vm.updateInput("private-text")
        vm.process { throw IllegalStateException("private-text") }
        waitFor { !vm.isProcessing }
        assertNotNull(vm.errorMessage)
        assertFalse(vm.errorMessage!!.contains("private-text"))
        vm.clearError()
        assertNull(vm.errorMessage)
    }
}
