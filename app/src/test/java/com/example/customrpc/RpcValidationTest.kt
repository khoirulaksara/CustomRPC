package com.example.customrpc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RpcValidationTest {

    @Test
    fun validDiscordAppId_accepts17To22DigitSnowflakes() {
        assertTrue(RpcValidation.isValidDiscordAppId("1450458624806752470"))
        assertTrue(RpcValidation.isValidDiscordAppId(" 12345678901234567 "))
    }

    @Test
    fun validDiscordAppId_rejectsBlankShortOrNonNumeric() {
        assertFalse(RpcValidation.isValidDiscordAppId(null))
        assertFalse(RpcValidation.isValidDiscordAppId(""))
        assertFalse(RpcValidation.isValidDiscordAppId("12345"))
        assertFalse(RpcValidation.isValidDiscordAppId("145045862480675247a"))
    }

    @Test
    fun resolveStartScreen_enforcesLoginThenAppIdThenDashboard() {
        assertEquals(Screen.Login, RpcValidation.resolveStartScreen(null, null))
        assertEquals(Screen.Login, RpcValidation.resolveStartScreen("   ", "1450458624806752470"))
        assertEquals(Screen.AppSetup, RpcValidation.resolveStartScreen("valid_token", ""))
        assertEquals(Screen.AppSetup, RpcValidation.resolveStartScreen("valid_token", "1234"))
        assertEquals(Screen.Dashboard, RpcValidation.resolveStartScreen("valid_token", "1450458624806752470"))
    }

    @Test
    fun plausibleDiscordToken_acceptsThreePartTokenAndRejectsBearer() {
        val dummyToken = listOf("A".repeat(24), "B".repeat(6), "C".repeat(27)).joinToString(".")
        assertTrue(RpcValidation.isPlausibleDiscordToken(dummyToken))
        assertFalse(RpcValidation.isPlausibleDiscordToken("Bearer $dummyToken"))
        assertFalse(RpcValidation.isPlausibleDiscordToken("short.token.only"))
        assertFalse(RpcValidation.isPlausibleDiscordToken("not_a_three_part_token_at_all_12345678901234567890"))
    }
}
