package com.zinefather.temproot.core.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceParsingTest {

    @Test
    fun kernelReleaseIsExtractedFromReleaseString() {
        val raw = "5.4.254-qgki-28575149-abA528BXXSBGYI3 #1 SMP PREEMPT"
        assertEquals("5.4.254-qgki-28575149-abA528BXXSBGYI3", KernelIdentity.extractRelease(raw))
    }

    @Test
    fun kernelReleaseIsExtractedFromProcVersion() {
        val raw = "Linux version 5.4.254-qgki-28575149-abA528BXXSBGYI3 (build-user@host) (clang 17)"
        assertEquals("5.4.254-qgki-28575149-abA528BXXSBGYI3", KernelIdentity.extractRelease(raw))
        assertTrue(KernelIdentity.matches(raw, "5.4.254-qgki-28575149-abA528BXXSBGYI3"))
    }

    @Test
    fun kernelMatchIsExactAndRejectsOtherBuilds() {
        val raw = "5.4.254-qgki-28575149-abA528BXXSBGYI3"
        assertFalse(KernelIdentity.matches(raw, "5.4.254-qgki-28575149-abA528BXXSBGYI2"))
        assertFalse(KernelIdentity.matches(raw, "5.4.254-qgki-28575149"))
        assertNull(KernelIdentity.extractRelease("not a kernel release"))
    }

    @Test
    fun oneUiCompactValueIsNormalized() {
        assertEquals("6.1", OneUiVersion.format("60100"))
        assertEquals("6.1.1", OneUiVersion.format("60101"))
        assertEquals("6.0", OneUiVersion.format("60000"))
        assertEquals("6.1", OneUiVersion.format(" 6.1.0 "))
        assertEquals("6.1", OneUiVersion.format("6.1"))
        assertEquals("", OneUiVersion.format(null))
        assertEquals("", OneUiVersion.format(""))
    }
}
