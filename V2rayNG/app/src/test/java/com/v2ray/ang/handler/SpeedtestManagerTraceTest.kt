package com.v2ray.ang.handler

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SpeedtestManagerTraceTest {

    @Test
    fun parsesIpAndLocFromTraceBody() {
        val body = """
            fl=abc123
            h=1.1.1.1
            ip=203.0.113.7
            ts=2026-01-01T00:00:00Z
            visit_scheme=https
            uag=Mozilla/5.0
            tls=TLSv1.3
            warp=off
            gateway=off
            loc=DE
        """.trimIndent()

        val info = parseTraceBody(body)
        assertEquals("203.0.113.7", info?.ipAddress)
        assertEquals("DE", info?.country)
    }

    @Test
    fun missingIpKeepsLocOnly() {
        val info = parseTraceBody("loc=JP\nwarp=off")
        assertEquals("JP", info?.country)
        assertNull(info?.ipAddress)
    }

    @Test
    fun blankValuesAreDropped() {
        val info = parseTraceBody("ip=\nloc=\n")
        assertNull(info)
    }

    @Test
    fun missingFieldsReturnNull() {
        assertNull(parseTraceBody("fl=abc\nh=1.1.1.1\n"))
        assertNull(parseTraceBody(""))
    }

    @Test
    fun malformedLinesAreIgnored() {
        val info = parseTraceBody("garbage\n=empty\nip=198.51.100.9\nloc=NL\nkey without value")
        assertEquals("198.51.100.9", info?.ipAddress)
        assertEquals("NL", info?.country)
    }
}
