package com.phonekey.core.hid

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class ReportDescriptorTest {
    /** The iOS app serves the same descriptor; both check against this file. */
    @Test
    fun matchesSharedSpec() {
        val spec = File(System.getProperty("spec.dir"), "hid-report-descriptor.hex").readText()
            .lines().map { it.substringBefore('#').trim() }.joinToString(" ").split(Regex("\\s+")).filter { it.isNotEmpty() }
        assertEquals(spec, ReportDescriptor.BYTES.map { "%02X".format(it) })
    }
}
