package com.example.lxmusic

import com.example.lxmusic.data.CrossSourceLyric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 跨源逐字兜底的"防串版本"校验逻辑单测。
 *
 * 只测纯函数（不触发网络/Log）：参考歌词 → 行文本集合、KRC → 文本重合率。
 * 这两步决定"要不要采用酷狗的逐字"，判错就会串版本，所以必须有回归测试。
 */
class CrossSourceLyricTest {

    private val neteaseLrc = """
        [00:00.000] 作词 : 唐恬
        [00:00.463] 作曲 : 钱雷
        [00:12.500] 都是勇敢的
        [00:16.000] 你额头的伤口 你的 不同
        [00:20.000] 都是勇敢的
        [00:24.000] 战吗？战啊！以最孤高的梦
        [00:28.000] 致那黑夜中的呜咽与怒吼
    """.trimIndent()

    /** 同一首歌的酷狗 KRC：标点/空格不同（"战吗？" vs "战吗"），且带制作职员行 */
    private val sameSongKrc = """
        [0,3000]<0,200,0>作词: <200,200,0>唐恬
        [12500,3500]<0,300,0>都<300,300,0>是<600,300,0>勇敢的
        [16000,4000]<0,400,0>你额头的伤口<2000,300,0>你的<3000,400,0>不同
        [20000,3500]<0,300,0>都<300,300,0>是<600,300,0>勇敢的
        [24000,4000]<0,300,0>战吗<900,300,0>战啊<1800,400,0>以最孤高的梦
        [28000,4000]<0,300,0>致那黑夜中的呜咽与怒吼
    """.trimIndent()

    /** 不同版本的 KRC（同歌手另一首歌）——必须被拒 */
    private val otherSongKrc = """
        [1000,3000]<0,300,0>完全不同的第一句歌词
        [4000,3000]<0,300,0>第二句也完全不一样
        [7000,3000]<0,300,0>第三句依旧对不上
        [10000,3000]<0,300,0>第四句还是不相同
    """.trimIndent()

    @Test
    fun `参考歌词归一化后剔除职员行`() {
        val keys = CrossSourceLyric.referenceLineKeys(neteaseLrc)
        // 5 行歌词里 "都是勇敢的" 重复两次，去重后 4 行；作词/作曲两行被剔除
        assertEquals(4, keys.size)
        assertTrue(keys.contains("都是勇敢的"))
        assertTrue(keys.contains("战吗战啊以最孤高的梦"))
        assertTrue(keys.none { it.contains("作词") || it.contains("作曲") })
    }

    @Test
    fun `同一首歌标点差异不影响命中率`() {
        val keys = CrossSourceLyric.referenceLineKeys(neteaseLrc)
        val ratio = CrossSourceLyric.textMatchRatio(keys, sameSongKrc)
        assertEquals(1.0, ratio, 0.001)
    }

    @Test
    fun `串版本必须被拒`() {
        val keys = CrossSourceLyric.referenceLineKeys(neteaseLrc)
        val ratio = CrossSourceLyric.textMatchRatio(keys, otherSongKrc)
        assertEquals(0.0, ratio, 0.001)
        assertTrue(ratio < 0.55)
    }

    @Test
    fun `空参考歌词不参与跨源`() {
        assertTrue(CrossSourceLyric.referenceLineKeys(null).isEmpty())
        assertTrue(CrossSourceLyric.referenceLineKeys("").isEmpty())
        // 只有职员行也不算可用参考
        assertTrue(CrossSourceLyric.referenceLineKeys("[00:00.000] 作词 : 某人").isEmpty())
    }

    @Test
    fun `部分重合在容差内`() {
        // 参考去重后 4 行，候选命中 3 行 = 0.75，高于 0.55 阈值 → 允许
        // （各平台偶尔少一行/多一行副标题，不能要求 100%）
        val partial = """
            [12500,3500]<0,300,0>都是勇敢的
            [16000,4000]<0,400,0>你额头的伤口 你的 不同
            [20000,3500]<0,300,0>都是勇敢的
            [24000,4000]<0,300,0>战吗 战啊 以最孤高的梦
            [28000,4000]<0,300,0>这一行是另一个版本的收尾
        """.trimIndent()
        val keys = CrossSourceLyric.referenceLineKeys(neteaseLrc)
        val ratio = CrossSourceLyric.textMatchRatio(keys, partial)
        assertEquals(0.75, ratio, 0.001)
        assertTrue(ratio > 0.55)
    }
}
