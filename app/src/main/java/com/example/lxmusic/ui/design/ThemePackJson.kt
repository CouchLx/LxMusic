package com.example.lxmusic.ui.design

import org.json.JSONException
import org.json.JSONObject

/**
 * theme.json 的读写与校验（schema 1）。
 *
 * 设计原则（对齐 dsh-Go）：
 *  · 严格：不认识的键直接报错，避免"看着生效了一半"；
 *  · 精简：只写非默认值，读的时候缺省自动补；
 *  · 版本：`schema` 必须为 1，没有"未来版本降级"的分支。
 *
 * 示例：
 * {
 *   "schema": 1,
 *   "id": "amber-paper",
 *   "name": "暖陶纸面",
 *   "description": "暖棕强调色 · 纸面细边",
 *   "palette": { "seed": "#B45309" },
 *   "shapes": { "cornerScale": 1.0 },
 *   "material": "paper",
 *   "chromeMaterial": "glass"
 * }
 */
class ThemePackException(message: String) : IllegalArgumentException(message)

object ThemePackJson {

    private val topKeys = setOf("schema", "id", "name", "description", "palette", "shapes", "material", "chromeMaterial", "components", "author", "version", "skin")
    private val paletteKeys = setOf("seed")
    private val shapesKeys = setOf("cornerScale")
    private val componentKeys = setOf("coverStyle", "tagStyle")

    fun parse(text: String): ThemePack {
        val root = try {
            JSONObject(text)
        } catch (e: JSONException) {
            throw ThemePackException("不是合法的 JSON：${e.message?.take(80) ?: ""}")
        }

        root.keys().forEach { key ->
            if (key !in topKeys) throw ThemePackException("不认识的字段：$key")
        }

        val schema = root.optInt("schema", -1)
        if (schema != 1) throw ThemePackException("schema 必须是 1（当前：$schema）")

        val id = root.optString("id").trim()
        if (!Regex("^[a-z0-9]+(-[a-z0-9]+)*$").matches(id) || id.length > 40) {
            throw ThemePackException("id 只能是小写字母/数字/连字符，且不超过 40 位")
        }
        if (id == LxThemePacks.DEFAULT_ID) throw ThemePackException("id 不能占用 default")

        val name = root.optString("name").trim()
        if (name.isEmpty() || name.length > 40) throw ThemePackException("name 必填，且不超过 40 字")

        val palette = root.optJSONObject("palette") ?: JSONObject()
        palette.keys().forEach { key ->
            if (key !in paletteKeys) throw ThemePackException("palette 里不认识的字段：$key")
        }
        val seedRaw = palette.optString("seed", "")
        if (seedRaw.isEmpty()) throw ThemePackException("palette.seed 必填")
        val seed = seedRaw.removePrefix("#").uppercase()
        if (!Regex("^[0-9A-F]{6}$").matches(seed)) {
            throw ThemePackException("palette.seed 必须是 #RRGGBB")
        }

        val shapes = root.optJSONObject("shapes") ?: JSONObject()
        shapes.keys().forEach { key ->
            if (key !in shapesKeys) throw ThemePackException("shapes 里不认识的字段：$key")
        }
        val cornerScale = shapes.optDouble("cornerScale", 1.0).toFloat()
        if (cornerScale < 0f || cornerScale > 1.6f) {
            throw ThemePackException("shapes.cornerScale 必须在 0–1.6 之间")
        }

        val material = when (root.optString("material", "glass")) {
            "glass" -> PackMaterial.Glass
            "paper" -> PackMaterial.Paper
            "flat" -> PackMaterial.Flat
            else -> throw ThemePackException("material 只能是 glass / paper / flat")
        }

        val chromeMaterial = when (root.optString("chromeMaterial", "")) {
            "", "auto" -> null
            "glass" -> PackMaterial.Glass
            "paper" -> PackMaterial.Paper
            "flat" -> PackMaterial.Flat
            else -> throw ThemePackException("chromeMaterial 只能是 glass / paper / flat / auto")
        }

        val components = root.optJSONObject("components") ?: JSONObject()
        components.keys().forEach { key ->
            if (key !in componentKeys) throw ThemePackException("components 里不认识的字段：$key")
        }
        val coverStyle = when (components.optString("coverStyle", "auto")) {
            "auto" -> LxCoverStyle.Default
            "rounded" -> LxCoverStyle.Rounded
            "circle" -> LxCoverStyle.Circle
            "vinyl" -> LxCoverStyle.Vinyl
            else -> throw ThemePackException("components.coverStyle 只能是 rounded / circle / vinyl")
        }
        val tagStyle = when (components.optString("tagStyle", "auto")) {
            "auto" -> LxTagStyle.Default
            "text" -> LxTagStyle.Text
            "pill" -> LxTagStyle.Pill
            "badge" -> LxTagStyle.Badge
            else -> throw ThemePackException("components.tagStyle 只能是 text / pill / badge")
        }

        val skin = when (root.optString("skin", "auto")) {
            "auto" -> PackSkin.Follow
            "modern" -> PackSkin.Modern
            "native" -> PackSkin.Native
            else -> throw ThemePackException("skin 只能是 auto / modern / native")
        }

        return ThemePack(
            id = id,
            name = name,
            description = root.optString("description", "").take(120),
            seedHex = seed,
            cornerScale = cornerScale,
            material = material,
            chromeMaterial = chromeMaterial,
            coverStyle = coverStyle,
            tagStyle = tagStyle,
            skin = skin,
        )
    }

    fun toJson(pack: ThemePack, pretty: Boolean = true): String {
        val root = JSONObject()
        root.put("schema", 1)
        root.put("id", pack.id)
        root.put("name", pack.name)
        if (pack.description.isNotBlank()) root.put("description", pack.description)
        root.put("palette", JSONObject().put("seed", "#${pack.seedHex.removePrefix("#")}"))
        // 圆角已不在工坊里编辑：默认值 1.0 不写出来，老包 / 导入包里非默认的仍原样保留
        if (pack.cornerScale != 1f) {
            root.put("shapes", JSONObject().put("cornerScale", pack.cornerScale.toDouble()))
        }
        root.put("material", when (pack.material) {
            PackMaterial.Glass -> "glass"
            PackMaterial.Paper -> "paper"
            PackMaterial.Flat -> "flat"
        })
        if (pack.chromeMaterial != null && pack.chromeMaterial != pack.material) {
            root.put("chromeMaterial", when (pack.chromeMaterial) {
                PackMaterial.Glass -> "glass"
                PackMaterial.Paper -> "paper"
                PackMaterial.Flat -> "flat"
            })
        }
        if (pack.skin != PackSkin.Follow) {
            root.put(
                "skin",
                when (pack.skin) {
                    PackSkin.Modern -> "modern"
                    PackSkin.Native -> "native"
                    PackSkin.Follow -> "auto"
                },
            )
        }
        if (pack.coverStyle != LxCoverStyle.Default || pack.tagStyle != LxTagStyle.Default) {
            val components = JSONObject()
            if (pack.coverStyle != LxCoverStyle.Default) {
                components.put(
                    "coverStyle",
                    when (pack.coverStyle) {
                        LxCoverStyle.Rounded -> "rounded"
                        LxCoverStyle.Circle -> "circle"
                        LxCoverStyle.Vinyl -> "vinyl"
                        LxCoverStyle.Default -> "auto"
                    },
                )
            }
            if (pack.tagStyle != LxTagStyle.Default) {
                components.put(
                    "tagStyle",
                    when (pack.tagStyle) {
                        LxTagStyle.Text -> "text"
                        LxTagStyle.Pill -> "pill"
                        LxTagStyle.Badge -> "badge"
                        LxTagStyle.Default -> "auto"
                    },
                )
            }
            root.put("components", components)
        }
        return if (pretty) root.toString(2) else root.toString()
    }

    /** 新建时的模板 */
    fun template(): String = """
        {
          "schema": 1,
          "id": "my-theme",
          "name": "我的主题",
          "description": "一句话描述这套主题",
          "palette": { "seed": "#B45309" },
          "material": "paper",
          "chromeMaterial": "glass"
        }
    """.trimIndent()
}