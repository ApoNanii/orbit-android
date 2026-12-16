package com.aponanii.orbit.engine

/**
 * Sérialiseur JSON compact 100 % Kotlin pur (zéro dépendance externe, testable sur JVM)
 * pour la persistance hors-ligne complète du profil joueur.
 */
object ProfileJsonCodec {

    fun encode(p: PlayerProfile): String {
        val sb = StringBuilder(1024)
        sb.append('{')
        appendInt(sb, "highestUnlocked", p.highestUnlocked, first = true)
        appendInt(sb, "selectedLevel", p.selectedLevel)
        appendInt(sb, "endlessBest", p.endlessBest)
        appendInt(sb, "gems", p.gems)
        appendInt(sb, "winStreak", p.winStreak)
        appendInt(sb, "bestStreak", p.bestStreak)
        appendInt(sb, "totalNearMisses", p.totalNearMisses)
        appendInt(sb, "totalStarsCollected", p.totalStarsCollected)
        appendBool(sb, "muted", p.muted)
        appendFloat(sb, "musicVol", p.musicVol)
        appendFloat(sb, "sfxVol", p.sfxVol)
        appendBool(sb, "hapticsEnabled", p.hapticsEnabled)
        appendStr(sb, "controlMode", p.controlMode.name)
        appendStr(sb, "swipeSensitivity", p.swipeSensitivity.name)
        appendBool(sb, "highContrast", p.highContrast)
        appendBool(sb, "tutorialDone", p.tutorialDone)
        appendStr(sb, "renderMode", p.renderMode.name)
        appendStr(sb, "quality", p.quality.name)
        appendStr(sb, "skinId", p.skinId)
        appendStr(sb, "themeId", p.themeId)
        appendStr(sb, "lastDailyGiftDate", p.lastDailyGiftDate)
        appendStr(sb, "dailyBestDate", p.dailyBestDate)
        appendInt(sb, "dailyBestScore", p.dailyBestScore)
        appendStrList(sb, "ownedSkins", p.ownedSkins)
        appendStrList(sb, "ownedThemes", p.ownedThemes)
        appendStrList(sb, "unlockedAch", p.unlockedAch)
        appendStrList(sb, "claimedAch", p.claimedAch)
        appendIntMap(sb, "levelStars", p.levelStars)
        appendIntMap(sb, "levelBest", p.levelBest)
        appendStrIntMap(sb, "upgrades", p.upgrades)
        sb.append('}')
        return sb.toString()
    }

    fun decode(raw: String?): PlayerProfile {
        val profile = PlayerProfile()
        if (raw.isNullOrBlank()) return profile
        return try {
            val root = Parser(raw).parseObject()
            profile.highestUnlocked = root.int("highestUnlocked", 1)
            profile.selectedLevel = root.int("selectedLevel", profile.highestUnlocked)
            profile.endlessBest = root.int("endlessBest", 0)
            profile.gems = root.int("gems", 40)
            profile.winStreak = root.int("winStreak", 0)
            profile.bestStreak = root.int("bestStreak", 0)
            profile.totalNearMisses = root.int("totalNearMisses", 0)
            profile.totalStarsCollected = root.int("totalStarsCollected", 0)
            profile.muted = root.bool("muted", false)
            profile.musicVol = root.float("musicVol", 0.70f)
            profile.sfxVol = root.float("sfxVol", 0.85f)
            profile.hapticsEnabled = root.bool("hapticsEnabled", true)
            profile.controlMode = parseEnum(root.str("controlMode"), ControlMode.HYBRID)
            profile.swipeSensitivity = parseEnum(root.str("swipeSensitivity"), SwipeSensitivity.NORMAL)
            profile.highContrast = root.bool("highContrast", false)
            profile.tutorialDone = root.bool("tutorialDone", false)
            profile.renderMode = parseEnum(root.str("renderMode"), RenderMode.MODE_3D)
            profile.quality = parseEnum(root.str("quality"), QualityPreset.MEDIUM)
            profile.skinId = root.str("skinId") ?: "orb"
            profile.themeId = root.str("themeId") ?: "auto"
            profile.lastDailyGiftDate = root.str("lastDailyGiftDate") ?: ""
            profile.dailyBestDate = root.str("dailyBestDate") ?: ""
            profile.dailyBestScore = root.int("dailyBestScore", 0)

            root.strList("ownedSkins")?.let {
                profile.ownedSkins.clear()
                profile.ownedSkins.addAll(it)
            }
            root.strList("ownedThemes")?.let {
                profile.ownedThemes.clear()
                profile.ownedThemes.addAll(it)
            }
            root.strList("unlockedAch")?.let {
                profile.unlockedAch.clear()
                profile.unlockedAch.addAll(it)
            }
            root.strList("claimedAch")?.let {
                profile.claimedAch.clear()
                profile.claimedAch.addAll(it)
            }
            root.intMap("levelStars")?.let {
                profile.levelStars.clear()
                profile.levelStars.putAll(it)
            }
            root.intMap("levelBest")?.let {
                profile.levelBest.clear()
                profile.levelBest.putAll(it)
            }
            root.strIntMap("upgrades")?.let {
                for ((k, v) in it) profile.upgrades[k] = v
            }
            profile.sanitize()
            profile
        } catch (_: Throwable) {
            PlayerProfile()
        }
    }

    private inline fun <reified T : Enum<T>> parseEnum(name: String?, fallback: T): T {
        if (name == null) return fallback
        return try {
            enumValueOf<T>(name)
        } catch (_: Throwable) {
            fallback
        }
    }

    private fun appendKey(sb: StringBuilder, key: String, first: Boolean) {
        if (!first) sb.append(',')
        sb.append('"').append(escape(key)).append("\":")
    }

    private fun appendInt(sb: StringBuilder, key: String, v: Int, first: Boolean = false) {
        appendKey(sb, key, first)
        sb.append(v)
    }

    private fun appendFloat(sb: StringBuilder, key: String, v: Float) {
        appendKey(sb, key, false)
        sb.append(v)
    }

    private fun appendBool(sb: StringBuilder, key: String, v: Boolean) {
        appendKey(sb, key, false)
        sb.append(if (v) "true" else "false")
    }

    private fun appendStr(sb: StringBuilder, key: String, v: String) {
        appendKey(sb, key, false)
        sb.append('"').append(escape(v)).append('"')
    }

    private fun appendStrList(sb: StringBuilder, key: String, list: Collection<String>) {
        appendKey(sb, key, false)
        sb.append('[')
        var first = true
        for (item in list) {
            if (!first) sb.append(',')
            first = false
            sb.append('"').append(escape(item)).append('"')
        }
        sb.append(']')
    }

    private fun appendIntMap(sb: StringBuilder, key: String, map: Map<Int, Int>) {
        appendKey(sb, key, false)
        sb.append('{')
        var first = true
        for ((k, v) in map) {
            if (!first) sb.append(',')
            first = false
            sb.append('"').append(k).append("\":").append(v)
        }
        sb.append('}')
    }

    private fun appendStrIntMap(sb: StringBuilder, key: String, map: Map<String, Int>) {
        appendKey(sb, key, false)
        sb.append('{')
        var first = true
        for ((k, v) in map) {
            if (!first) sb.append(',')
            first = false
            sb.append('"').append(escape(k)).append("\":").append(v)
        }
        sb.append('}')
    }

    private fun escape(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) {
            when (c) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    private class JsonObj(val map: Map<String, Any?>) {
        fun int(k: String, def: Int): Int = (map[k] as? Number)?.toInt() ?: def
        fun float(k: String, def: Float): Float = (map[k] as? Number)?.toFloat() ?: def
        fun bool(k: String, def: Boolean): Boolean = (map[k] as? Boolean) ?: def
        fun str(k: String): String? = map[k] as? String

        @Suppress("UNCHECKED_CAST")
        fun strList(k: String): List<String>? = (map[k] as? List<*>)?.mapNotNull { it as? String }

        fun intMap(k: String): Map<Int, Int>? {
            val obj = map[k] as? JsonObj ?: return null
            val out = HashMap<Int, Int>()
            for ((mk, mv) in obj.map) {
                val ik = mk.toIntOrNull() ?: continue
                val iv = (mv as? Number)?.toInt() ?: continue
                out[ik] = iv
            }
            return out
        }

        fun strIntMap(k: String): Map<String, Int>? {
            val obj = map[k] as? JsonObj ?: return null
            val out = HashMap<String, Int>()
            for ((mk, mv) in obj.map) {
                val iv = (mv as? Number)?.toInt() ?: continue
                out[mk] = iv
            }
            return out
        }
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parseObject(): JsonObj {
            skipWs()
            expect('{')
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (peek() == '}') {
                pos++
                return JsonObj(map)
            }
            while (pos < src.length) {
                skipWs()
                val key = parseString()
                skipWs()
                expect(':')
                skipWs()
                val value = parseValue()
                map[key] = value
                skipWs()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return JsonObj(map)
                    }
                    else -> throw IllegalArgumentException("JSON invalide à $pos")
                }
            }
            return JsonObj(map)
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = ArrayList<Any?>()
            skipWs()
            if (peek() == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                skipWs()
                list.add(parseValue())
                skipWs()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Tableau JSON invalide à $pos")
                }
            }
            return list
        }

        private fun parseValue(): Any? {
            skipWs()
            return when (peek()) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> { pos += 4; true }
                'f' -> { pos += 5; false }
                'n' -> { pos += 4; null }
                else -> parseNumber()
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                if (c == '"') return sb.toString()
                if (c == '\\' && pos < src.length) {
                    when (val esc = src[pos++]) {
                        '\\', '"', '/' -> sb.append(esc)
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(c)
                }
            }
            return sb.toString()
        }

        private fun parseNumber(): Double {
            val start = pos
            while (pos < src.length) {
                val c = src[pos]
                if (c in '0'..'9' || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') pos++
                else break
            }
            return src.substring(start, pos).toDouble()
        }

        private fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun peek(): Char = if (pos < src.length) src[pos] else '\u0000'

        private fun expect(expected: Char) {
            if (peek() != expected) throw IllegalArgumentException("Attendu '$expected' à $pos")
            pos++
        }
    }
}
