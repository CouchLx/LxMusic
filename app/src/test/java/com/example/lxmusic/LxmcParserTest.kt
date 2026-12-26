package com.example.lxmusic

import com.example.lxmusic.data.lxmc.LxmcParser
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class LxmcParserTest {

    private val sampleJson = """
        {"type":"playListPart_v2","data":{
          "name":"1","id":"wy__demo","source":"wy","sourceListId":"分享歌单",
          "locationUpdateTime":1749547624339,
          "list":[
            {"id":"wy_1870469768","name":"老人と海","singer":"ヨルシカ","source":"wy","interval":"04:15",
             "meta":{"songId":1870469768,"albumName":"老人と海",
                     "picUrl":"http://p2.music.126.net/a.jpg",
                     "qualitys":[{"type":"128k","size":"3.90 MB"}],
                     "albumId":131924570}},
            {"id":"kg_37947551","name":"去年夏天","singer":"王大毛","source":"kg","interval":"04:05",
             "meta":{"songId":37947551,"albumName":"去年夏天",
                     "picUrl":"http://imge.kugou.com/a.jpg",
                     "qualitys":[{"type":"128k","size":"3.74 MB","hash":"5CD03A78A74761494A39CADFAA832550"},
                                 {"type":"320k","size":"9.35 MB","hash":"D41954E74937C4EEA9518F32F23058C7"}],
                     "_qualitys":{"128k":{"hash":"5CD03A78A74761494A39CADFAA832550"},
                                  "320k":{"hash":"D41954E74937C4EEA9518F32F23058C7"}},
                     "albumId":"8542577","hash":"5CD03A78A74761494A39CADFAA832550"}},
            {"id":"kw_3226362","name":"一个人想着一个人","singer":"曾沛慈","source":"kw","interval":"04:03",
             "meta":{"songId":"3226362","albumName":"终极一班2","picUrl":"http://img1.kwcdn.kuwo.cn/a.jpg","albumId":"265968"}},
            {"id":"mg_3790007","name":"晴天","singer":"周杰伦","source":"mg","interval":"04:30",
             "meta":{"songId":"3790007","albumName":"叶惠美","picUrl":"http://d.musicapp.migu.cn/a.webp",
                     "albumId":"8592","copyrightId":"60054701923"}}
          ]}}
    """.trimIndent()

    private fun gzip(text: String): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(text.toByteArray(Charsets.UTF_8)) }
        return out.toByteArray()
    }

    @Test
    fun parsesGzipLxmc() {
        val playlists = LxmcParser.parseBytes(gzip(sampleJson))
        assertEquals(1, playlists.size)
        val pl = playlists.single()
        assertEquals("1", pl.name)
        assertEquals("wy", pl.source)
        assertEquals(4, pl.songs.size)

        val wy = pl.songs[0]
        assertEquals("wy", wy.source)
        assertEquals("1870469768", wy.platformId)
        assertEquals("netease://1870469768", wy.filePath)
        assertEquals("https://p2.music.126.net/a.jpg", wy.coverUrl)
        assertEquals(255_000L, wy.durationMs)
        assertEquals(131924570L, wy.albumId.toLong())
        assertEquals("wymeta|1870469768", wy.pluginMetaKey())
        assertEquals("netease://1870469768", wy.toPlaylistCrossRef(9L).songFilePath)

        val kg = pl.songs[1]
        assertEquals("5CD03A78A74761494A39CADFAA832550", kg.hash)
        assertEquals("5CD03A78A74761494A39CADFAA832550|0", kg.filePath)
        assertEquals("kgmeta|5CD03A78A74761494A39CADFAA832550|0", kg.pluginMetaKey())
        val kgRef = kg.toPlaylistCrossRef(9L)
        assertEquals("5CD03A78A74761494A39CADFAA832550", kgRef.hash)
        assertEquals(0L, kgRef.audioId)

        val kw = pl.songs[2]
        assertEquals("kw://3226362", kw.filePath)
        assertEquals("kwmeta|3226362", kw.pluginMetaKey())

        val mg = pl.songs[3]
        assertEquals("mg://3790007", mg.filePath)
        assertEquals("mgmeta|3790007", mg.pluginMetaKey())
        assertEquals("60054701923", mg.copyrightId)
    }

    @Test
    fun musicInfoJsonHasPlatformFieldsAndKeepsQualitys() {
        val pl = LxmcParser.parseBytes(gzip(sampleJson)).single()

        val wyInfo = JsonParser().parse(pl.songs[0].musicInfoJson()).asJsonObject
        assertEquals(1870469768L, wyInfo.get("id").asLong)
        assertEquals("1870469768", wyInfo.get("songmid").asString)
        assertEquals("ヨルシカ", wyInfo.get("singer").asString)
        assertEquals(255, wyInfo.get("interval").asInt)
        assertNotNull(wyInfo.get("qualitys"))

        val kgInfo = JsonParser().parse(pl.songs[1].musicInfoJson()).asJsonObject
        assertEquals("5CD03A78A74761494A39CADFAA832550", kgInfo.get("hash").asString)
        assertEquals("5CD03A78A74761494A39CADFAA832550", kgInfo.get("songmid").asString)
        assertEquals(8542577L, kgInfo.get("albumId").asLong)
        assertTrue(kgInfo.has("_qualitys"))

        val mgInfo = JsonParser().parse(pl.songs[3].musicInfoJson()).asJsonObject
        assertEquals(3790007L, mgInfo.get("id").asLong)
        assertEquals("60054701923", mgInfo.get("copyrightId").asString)
    }

    @Test
    fun parsesPlainJsonAndIntervalFormats() {
        val playlists = LxmcParser.parseBytes(sampleJson.toByteArray(Charsets.UTF_8))
        assertEquals(1, playlists.size)
        assertEquals(4, playlists.single().songs.size)

        assertEquals(255_000L, LxmcParser.parseIntervalMs("04:15"))
        assertEquals(3_661_000L, LxmcParser.parseIntervalMs("1:01:01"))
        assertEquals(180_000L, LxmcParser.parseIntervalMs("180"))
        assertEquals(0L, LxmcParser.parseIntervalMs(""))
    }

    @Test
    fun rejectsUnrelatedJson() {
        assertTrue(LxmcParser.parseBytes("""{"foo":"bar"}""".toByteArray()).isEmpty())
        assertTrue(LxmcParser.parseBytes("not json".toByteArray()).isEmpty())
    }

    @Test
    fun playlistCrossRefKeepsPlatformSchemePath() {
        val pl = LxmcParser.parseBytes(gzip(sampleJson)).single()
        pl.songs.forEach { song ->
            val ref = song.toPlaylistCrossRef(42L)
            assertEquals(song.filePath, ref.songFilePath)
            assertEquals(song.filePath, ref.toSongInfo().filePath)
            assertEquals(song.title, ref.toSongInfo().title)
        }
        assertEquals("mg://3790007", pl.songs[3].toSongInfo().filePath)
        assertEquals("5CD03A78A74761494A39CADFAA832550|0", pl.songs[1].toSongInfo().filePath)
    }
}
