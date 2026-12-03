package com.tarteel.light.data.speech

import org.junit.Assert.*
import org.junit.Test

class MicRecoveryTest {
    @Test fun busyStartsFreshWithIncreasingDelayAndStopsAfterTwoRetries() {
        val recovery = MicRecovery()
        assertEquals(MicRestart(500, false), recovery.plan(MicFault.BUSY, false, false, true))
        assertEquals(MicRestart(1100, false), recovery.plan(MicFault.BUSY, false, false, true))
        assertNull(recovery.plan(MicFault.BUSY, false, false, true))
    }

    @Test fun repeatedBusyMayTryAvailableOnDeviceEngine() {
        val recovery = MicRecovery()
        assertEquals(MicRestart(500, false), recovery.plan(MicFault.BUSY, false, true, true))
        assertEquals(MicRestart(1100, true), recovery.plan(MicFault.BUSY, false, true, true))
        assertNull(recovery.plan(MicFault.BUSY, true, true, true))
    }

    @Test fun missingArabicOnDeviceReturnsToSystemProviderOnce() {
        val recovery = MicRecovery()
        assertEquals(MicRestart(500, false), recovery.plan(MicFault.LANGUAGE, true, true, true))
        assertNull(recovery.plan(MicFault.LANGUAGE, false, true, true))
        assertNull(MicRecovery().plan(MicFault.LANGUAGE, true, true, false))
    }

    @Test fun successfulTranscriptResetsBudgetButPermissionErrorsDoNotRetry() {
        val recovery = MicRecovery()
        assertNotNull(recovery.plan(MicFault.BUSY, false, false, true))
        assertNotNull(recovery.plan(MicFault.CLIENT, false, false, true))
        assertNull(recovery.plan(MicFault.DISCONNECTED, false, false, true))
        recovery.reset()
        assertNull(recovery.plan(MicFault.OTHER, false, false, true))
        assertEquals(MicRestart(500, false), recovery.plan(MicFault.BUSY, false, false, true))
    }
}
