package com.esrrhs.spp.client.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomRouteStoreTest {

    @Test
    fun parseCidrs_splitsIpv4AndIpv6AndIgnoresCommentsBlanksAndInvalidLines() {
        val raw = """
            # comment line
            10.0.0.0/8

            192.168.1.0/24
            2001:db8::/32
            fe80::1
            not-a-cidr
            999.999.999.999/24
            10.0.0.1/abc
        """.trimIndent()

        val parsed = CustomRouteStore.parseCidrs(raw)
        assertEquals(listOf("10.0.0.0/8", "192.168.1.0/24"), parsed.ipv4)
        assertEquals(listOf("2001:db8::/32", "fe80::1"), parsed.ipv6)
    }

    @Test
    fun parseCidrs_emptyOrCommentsOnly_returnsEmpty() {
        val parsed = CustomRouteStore.parseCidrs("# header\n   \n# end\n")
        assertTrue(parsed.isEmpty)
    }
}
