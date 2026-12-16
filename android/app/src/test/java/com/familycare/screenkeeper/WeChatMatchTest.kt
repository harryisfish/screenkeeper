package com.familycare.screenkeeper

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeChatMatchTest {

    @Test
    fun matchesAsciiKeyword() {
        assertTrue(WeChatNotificationService.matches("爸爸", "SCREEN_OFF", ""))
        assertTrue(WeChatNotificationService.matches("爸爸", "爸爸: 息屏管家:息屏", ""))
    }

    @Test
    fun matchesFullWidthColonKeyword() {
        assertTrue(WeChatNotificationService.matches("爸爸", "息屏管家：息屏", ""))
    }

    @Test
    fun matchesCaseInsensitiveKeyword() {
        assertTrue(WeChatNotificationService.matches("爸爸", "screen_off", ""))
        assertTrue(WeChatNotificationService.matches("爸爸", "请执行 Screen_Off 谢谢", ""))
    }

    @Test
    fun rejectsWhenNoKeyword() {
        assertFalse(WeChatNotificationService.matches("爸爸", "早点休息", ""))
        assertFalse(WeChatNotificationService.matches("爸爸", "", ""))
    }

    @Test
    fun matchesRestrictedSender() {
        assertTrue(WeChatNotificationService.matches("儿子", "SCREEN_OFF", "儿子"))
        assertTrue(WeChatNotificationService.matches(" 儿子 ", "SCREEN_OFF", "  儿子 "))
    }

    @Test
    fun rejectsMismatchedOrMissingSender() {
        assertFalse(WeChatNotificationService.matches("陌生人", "SCREEN_OFF", "儿子"))
        assertFalse(WeChatNotificationService.matches(null, "SCREEN_OFF", "儿子"))
    }

    @Test
    fun blankSenderAcceptsAnyone() {
        assertTrue(WeChatNotificationService.matches("任何人", "SCREEN_OFF", ""))
        assertTrue(WeChatNotificationService.matches("任何人", "SCREEN_OFF", "   "))
        assertTrue(WeChatNotificationService.matches(null, "SCREEN_OFF", ""))
    }
}
