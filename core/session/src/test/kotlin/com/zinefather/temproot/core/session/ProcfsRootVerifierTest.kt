package com.zinefather.temproot.core.session

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ProcfsRootVerifierTest {

    private fun withFiles(statusText: String, contextText: String?, block: (File, File?) -> Unit) {
        val dir = Files.createTempDirectory("zinetemproot-verifier").toFile()
        try {
            val status = File(dir, "status").apply { writeText(statusText) }
            val context = contextText?.let { File(dir, "current").apply { writeText(it) } }
            block(status, context)
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun status(uid: Int, euid: Int = uid, capEff: String = "0000000000000000") = buildString {
        appendLine("Name:\tcom.zinefather.temproot")
        appendLine("State:\tR (running)")
        appendLine("Uid:\t$uid\t$euid\t$euid\t$euid")
        appendLine("Gid:\t10123\t10123\t10123\t10123")
        appendLine("CapEff:\t$capEff")
    }

    @Test
    fun normalAppProcessIsNotVerified() = withFiles(
        status(uid = 10123),
        "u:r:untrusted_app:s0:c123,c256,c512,c768\n",
    ) { statusFile, contextFile ->
        val result = runBlocking {
            ProcfsRootVerifier(statusFile.path, contextFile!!.path).verify()
        }
        assertFalse(result.verified)
        assertEquals(10123, result.uid)
        assertEquals(10123, result.effectiveUid)
        assertFalse(result.hasDacOverride)
        assertEquals("u:r:untrusted_app:s0:c123,c256,c512,c768", result.selinuxContext)
        assertTrue(result.reasons.isNotEmpty())
    }

    @Test
    fun uidZeroWithEffectiveDacOverrideAndContextIsVerified() = withFiles(
        status(uid = 0, capEff = "000001ffffffffff"),
        "u:r:kernel:s0\n",
    ) { statusFile, contextFile ->
        val result = runBlocking {
            ProcfsRootVerifier(statusFile.path, contextFile!!.path).verify()
        }
        assertTrue(result.verified)
        assertEquals(0, result.uid)
        assertTrue(result.hasDacOverride)
        assertTrue(result.reasons.isEmpty())
        assertEquals("procfs", result.source)
    }

    @Test
    fun uidZeroWithoutCapabilityIsNotVerified() = withFiles(
        status(uid = 0, capEff = "0000000000000000"),
        "u:r:kernel:s0\n",
    ) { statusFile, contextFile ->
        val result = runBlocking {
            ProcfsRootVerifier(statusFile.path, contextFile!!.path).verify()
        }
        assertFalse(result.verified)
        assertFalse(result.hasDacOverride)
        assertTrue(result.reasons.any { it.contains("CAP_DAC_OVERRIDE") })
    }

    @Test
    fun missingSelinuxContextIsNotVerified() = withFiles(
        status(uid = 0, capEff = "000001ffffffffff"),
        null,
    ) { statusFile, _ ->
        val result = runBlocking {
            ProcfsRootVerifier(statusFile.path, "/path/that/does/not/exist").verify()
        }
        assertFalse(result.verified)
        assertEquals(null, result.selinuxContext)
        assertTrue(result.reasons.any { it.contains("SELinux") })
    }

    @Test
    fun missingStatusFileIsNotVerified() = runBlocking {
        val result = ProcfsRootVerifier("/path/that/does/not/exist", "/also/missing").verify()
        assertFalse(result.verified)
        assertEquals(null, result.uid)
        assertTrue(result.reasons.isNotEmpty())
    }
}
