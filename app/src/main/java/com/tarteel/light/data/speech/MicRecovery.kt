package com.tarteel.light.data.speech

internal enum class MicFault { BUSY, CLIENT, DISCONNECTED, AUDIO, LANGUAGE, OTHER }
internal data class MicRestart(val waitMs: Long, val onDevice: Boolean)

internal class MicRecovery {
    private var attempts = 0

    fun reset() { attempts = 0 }

    fun plan(fault: MicFault, onDevice: Boolean, localAvailable: Boolean, defaultAvailable: Boolean): MicRestart? {
        if (attempts >= 2 || fault == MicFault.OTHER) return null
        if (fault == MicFault.LANGUAGE && (!onDevice || !defaultAvailable)) return null
        val tryLocal = when {
            fault == MicFault.LANGUAGE -> false
            !defaultAvailable -> localAvailable
            onDevice -> false
            else -> localAvailable && attempts > 0
        }
        if (!tryLocal && !defaultAvailable) return null
        return MicRestart(if (attempts++ == 0) 500 else 1100, tryLocal)
    }
}
