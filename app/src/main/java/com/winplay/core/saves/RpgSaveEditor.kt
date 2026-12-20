package com.winplay.core.saves

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.Deflater
import java.util.zip.Inflater

data class RpgSaveSummary(
    val file: File,
    val format: String,
    val gold: Long?,
    val mapId: Int?,
    val rawJsonPreview: String
)

object RpgSaveEditor {

    private const val KEY_STR_BASE64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/="

    fun discoverRpgSaveFiles(gameRoot: File, managedSaveDir: File): List<File> {
        val dirs = listOf(managedSaveDir, File(gameRoot, "www/save"), File(gameRoot, "save"))
        val out = LinkedHashMap<String, File>()
        for (dir in dirs) {
            if (!dir.isDirectory) continue
            dir.listFiles()?.filter { f ->
                f.isFile && (f.name.endsWith(".rpgsave", true) || f.name.endsWith(".rmmzsave", true)) &&
                    !f.name.startsWith("config", true) && !f.name.startsWith("global", true)
            }?.sortedBy { it.name.lowercase() }?.forEach { out[it.canonicalPath] = it }
        }
        return out.values.toList()
    }

    fun inspectSaveFile(file: File): Result<RpgSaveSummary> = runCatching {
        val isMz = file.name.endsWith(".rmmzsave", true)
        val json = if (isMz) decompressZlib(file.readBytes()) else decompressFromBase64(file.readText(Charsets.UTF_8))
        check(!json.isNullOrBlank() && json.trimStart().startsWith("{")) {
            "Save file could not be decoded as RPG Maker JSON."
        }
        val gold = Regex(""""_gold"\s*:\s*(\d+)""").find(json)?.groupValues?.get(1)?.toLongOrNull()
        val mapId = Regex(""""_mapId"\s*:\s*(\d+)""").find(json)?.groupValues?.get(1)?.toIntOrNull()
        RpgSaveSummary(
            file = file,
            format = if (isMz) "MZ_ZLIB" else "MV_LZSTRING",
            gold = gold,
            mapId = mapId,
            rawJsonPreview = json.take(400)
        )
    }

    fun patchGoldSafely(file: File, newGold: Long): Result<RpgSaveSummary> = runCatching {
        val isMz = file.name.endsWith(".rmmzsave", true)
        val json = if (isMz) decompressZlib(file.readBytes()) else decompressFromBase64(file.readText(Charsets.UTF_8))
        check(!json.isNullOrBlank()) { "Could not decode save file." }
        val rx = Regex(""""_gold"\s*:\s*\d+""")
        check(rx.containsMatchIn(json)) { "No party gold field found in ${file.name}." }

        val backup = File(file.parentFile, "${file.name}.bak")
        if (!backup.exists()) file.copyTo(backup, overwrite = false)

        val patched = rx.replaceFirst(json, """"_gold":${newGold.coerceAtLeast(0L)}""")
        if (isMz) {
            file.writeBytes(compressZlib(patched))
        } else {
            file.writeText(compressToBase64(patched), Charsets.UTF_8)
        }
        inspectSaveFile(file).getOrThrow()
    }

    fun compressZlib(text: String): ByteArray {
        val input = text.toByteArray(Charsets.UTF_8)
        val deflater = Deflater()
        deflater.setInput(input)
        deflater.finish()
        val out = ByteArrayOutputStream(input.size)
        val buf = ByteArray(4096)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            if (n > 0) out.write(buf, 0, n)
        }
        deflater.end()
        return out.toByteArray()
    }

    fun decompressZlib(bytes: ByteArray): String? = runCatching {
        val inflater = Inflater()
        inflater.setInput(bytes)
        val out = ByteArrayOutputStream(bytes.size * 2)
        val buf = ByteArray(4096)
        while (!inflater.finished()) {
            val n = inflater.inflate(buf)
            if (n == 0 && inflater.needsInput()) break
            if (n > 0) out.write(buf, 0, n)
        }
        inflater.end()
        out.toString("UTF-8")
    }.getOrNull()

    fun compressToBase64(input: String): String {
        if (input.isEmpty()) return ""
        val res = compress(input, 6) { KEY_STR_BASE64[it] }
        return when (res.length % 4) {
            0 -> res
            1 -> "$res==="
            2 -> "$res=="
            3 -> "$res="
            else -> res
        }
    }

    fun decompressFromBase64(input: String): String? {
        val cleaned = input.trim()
        if (cleaned.isEmpty()) return ""
        val reverseMap = IntArray(128) { -1 }
        for (i in KEY_STR_BASE64.indices) {
            reverseMap[KEY_STR_BASE64[i].code] = i
        }
        return decompress(cleaned.length, 32) { idx ->
            val ch = cleaned[idx].code
            if (ch < reverseMap.size) reverseMap[ch] else 0
        }
    }

    private fun compress(uncompressed: String, bitsPerChar: Int, getCharFromInt: (Int) -> Char): String {
        val contextDictionary = HashMap<String, Int>()
        val contextDictionaryToCreate = HashSet<String>()
        var contextC: String
        var contextWc: String
        var contextW = ""
        var contextEnlargeIn = 2
        var contextDictSize = 3
        var contextNumBits = 2
        val contextData = StringBuilder()
        var contextDataVal = 0
        var contextDataPosition = 0

        fun writeBits(numBits: Int, rawValue: Int) {
            var value = rawValue
            for (i in 0 until numBits) {
                contextDataVal = (contextDataVal shl 1) or (value and 1)
                if (contextDataPosition == bitsPerChar - 1) {
                    contextDataPosition = 0
                    contextData.append(getCharFromInt(contextDataVal))
                    contextDataVal = 0
                } else {
                    contextDataPosition++
                }
                value = value ushr 1
            }
        }

        fun emitWord(word: String) {
            if (contextDictionaryToCreate.contains(word)) {
                val firstCode = word[0].code
                if (firstCode < 256) {
                    writeBits(contextNumBits, 0)
                    writeBits(8, firstCode)
                } else {
                    writeBits(contextNumBits, 1)
                    writeBits(16, firstCode)
                }
                contextEnlargeIn--
                if (contextEnlargeIn == 0) {
                    contextEnlargeIn = 1 shl contextNumBits
                    contextNumBits++
                }
                contextDictionaryToCreate.remove(word)
            } else {
                writeBits(contextNumBits, contextDictionary[word] ?: 0)
            }
            contextEnlargeIn--
            if (contextEnlargeIn == 0) {
                contextEnlargeIn = 1 shl contextNumBits
                contextNumBits++
            }
        }

        for (ii in uncompressed.indices) {
            contextC = uncompressed[ii].toString()
            if (!contextDictionary.containsKey(contextC)) {
                contextDictionary[contextC] = contextDictSize++
                contextDictionaryToCreate.add(contextC)
            }
            contextWc = contextW + contextC
            if (contextDictionary.containsKey(contextWc)) {
                contextW = contextWc
            } else {
                emitWord(contextW)
                contextDictionary[contextWc] = contextDictSize++
                contextW = contextC
            }
        }
        if (contextW.isNotEmpty()) emitWord(contextW)
        writeBits(contextNumBits, 2)
        while (true) {
            contextDataVal = contextDataVal shl 1
            if (contextDataPosition == bitsPerChar - 1) {
                contextData.append(getCharFromInt(contextDataVal))
                break
            } else {
                contextDataPosition++
            }
        }
        return contextData.toString()
    }

    private fun decompress(length: Int, resetValue: Int, getNextValue: (Int) -> Int): String? {
        val dictionary = ArrayList<String>(4096)
        repeat(3) { dictionary.add(it.toChar().toString()) }
        var enlargeIn = 4
        var dictSize = 4
        var numBits = 3
        val result = StringBuilder()

        var dataVal = getNextValue(0)
        var dataPosition = resetValue
        var dataIndex = 1

        fun readBits(maxPower: Int): Int {
            var bits = 0
            var power = 1
            while (power != maxPower) {
                val resb = dataVal and dataPosition
                dataPosition = dataPosition ushr 1
                if (dataPosition == 0) {
                    dataPosition = resetValue
                    if (dataIndex >= length) return -1
                    dataVal = getNextValue(dataIndex++)
                }
                bits = bits or ((if (resb > 0) 1 else 0) * power)
                power = power shl 1
            }
            return bits
        }

        val first = when (readBits(4)) {
            0 -> readBits(256).takeIf { it >= 0 }?.toChar()?.toString() ?: return null
            1 -> readBits(65536).takeIf { it >= 0 }?.toChar()?.toString() ?: return null
            2 -> return ""
            else -> return null
        }
        dictionary.add(first)
        var w = first
        result.append(first)

        while (true) {
            if (dataIndex > length) return ""
            var c = readBits(1 shl numBits)
            if (c < 0) return null
            when (c) {
                0 -> {
                    val ch = readBits(256)
                    if (ch < 0) return null
                    dictionary.add(ch.toChar().toString())
                    c = dictSize++
                    enlargeIn--
                }
                1 -> {
                    val ch = readBits(65536)
                    if (ch < 0) return null
                    dictionary.add(ch.toChar().toString())
                    c = dictSize++
                    enlargeIn--
                }
                2 -> return result.toString()
            }
            if (enlargeIn == 0) {
                enlargeIn = 1 shl numBits
                numBits++
            }
            val entry = when {
                c < dictionary.size -> dictionary[c]
                c == dictSize -> w + w[0]
                else -> return null
            }
            result.append(entry)
            dictionary.add(w + entry[0])
            dictSize++
            enlargeIn--
            w = entry
            if (enlargeIn == 0) {
                enlargeIn = 1 shl numBits
                numBits++
            }
        }
    }
}
