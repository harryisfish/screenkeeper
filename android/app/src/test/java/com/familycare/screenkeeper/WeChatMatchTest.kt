package com.familycare.screenkeeper

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeChatMatchTest {

    @Test
    fun matchesExactAsciiKeyword() {
        assertTrue(WeChatNotificationService.matches("爸爸", "SCREEN_OFF", ""))
    }

    @Test
    fun matchesCaseInsensitiveKeyword() {
        assertTrue(WeChatNotificationService.matches("爸爸", "screen_off", ""))
        assertTrue(WeChatNotificationService.matches("爸爸", "Screen_Off", ""))
    }

    @Test
    fun matchesChineseColonKeywords() {
        assertTrue(WeChatNotificationService.matches("爸爸", "息屏管家:息屏", ""))
        assertTrue(WeChatNotificationService.matches("爸爸", "息屏管家：息屏", ""))
    }

    @Test
    fun matchesWithWhitespaceInsideAndAround() {
        assertTrue(WeChatNotificationService.matches("爸爸", " 息屏管家 : 息屏 ", ""))
        assertTrue(WeChatNotificationService.matches("爸爸", "SCREEN_OFF ", ""))
    }

    @Test
    fun matchesWithUnreadCountPrefix() {
        assertTrue(WeChatNotificationService.matches("爸爸", "[2条]SCREEN_OFF", ""))
        assertTrue(WeChatNotificationService.matches("爸爸", "[12条] 息屏管家：息屏", ""))
    }

    @Test
    fun matchesWithTitleSenderPrefix() {
        assertTrue(WeChatNotificationService.matches("爸爸", "[2条]爸爸: SCREEN_OFF", ""))
        assertTrue(WeChatNotificationService.matches("爸爸", "爸爸：息屏管家：息屏", ""))
    }

    @Test
    fun rejectsMismatchedSenderPrefix() {
        assertFalse(WeChatNotificationService.matches("家庭群", "张三: SCREEN_OFF", ""))
        assertFalse(WeChatNotificationService.matches("爸爸", "[3条]妈妈: SCREEN_OFF", ""))
    }

    @Test
    fun rejectsSubstringSentenceAndGroupMessages() {
        assertFalse(WeChatNotificationService.matches("爸爸", "请 SCREEN_OFF 谢谢", ""))
        assertFalse(WeChatNotificationService.matches("家人群", "张三: SCREEN_OFF", ""))
        assertFalse(WeChatNotificationService.matches("爸爸", "早点休息", ""))
        assertFalse(WeChatNotificationService.matches("爸爸", "", ""))
    }

    @Test
    fun rejectsKeywordOnlyInTitle() {
        assertFalse(WeChatNotificationService.matches("SCREEN_OFF群", "你好", ""))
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
