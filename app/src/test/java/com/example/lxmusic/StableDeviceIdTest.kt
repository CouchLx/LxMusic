package com.example.lxmusic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 设备号算法回归测试。
 *
 * 验收口径：
 * - 同样的 ANDROID_ID + 包名永远得到同一个号（重装不变的前提）；
 * - 固定向量锁死，防止以后有人「顺手优化」把算法改掉导致老用户全体换机；
 * - 长度 32、小写十六进制，和 Windows 端保持一致。
 */
class StableDeviceIdTest {

    @Test
    fun `固定向量_sha256_前32位`() {
        assertEquals(
            "d4b9ab087e93477bb19b16521d6fc662",
            VipConfigManager.buildStableDeviceId("abc123", "com.example.lxmusic")
        )
    }

    @Test
    fun `同一输入多次计算结果一致`() {
        val first = VipConfigManager.buildStableDeviceId("9774d56d682e549d", "com.example.lxmusic")
        val second = VipConfigManager.buildStableDeviceId("9774d56d682e549d", "com.example.lxmusic")
        assertEquals(first, second)
    }

    @Test
    fun `长度为 32 且只含小写十六进制`() {
        val id = VipConfigManager.buildStableDeviceId("android-id", "com.example.lxmusic")
        assertEquals(32, id.length)
        assertTrue(id.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun `不同包名得到不同设备号`() {
        val a = VipConfigManager.buildStableDeviceId("android-id", "com.example.lxmusic")
        val b = VipConfigManager.buildStableDeviceId("android-id", "com.example.lxmusic.debug")
        assertNotEquals(a, b)
    }
}
