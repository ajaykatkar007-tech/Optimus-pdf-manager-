package com.example.util

import com.example.data.model.NormPoint
import org.json.JSONArray
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatters {
    private val sizeDf = DecimalFormat("#,##0.#")

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "${sizeDf.format(kb)} KB"
        val mb = kb / 1024.0
        if (mb < 1024.0) return "${sizeDf.format(mb)} MB"
        val gb = mb / 1024.0
        return "${sizeDf.format(gb)} GB"
    }

    fun formatRelativeDate(timestamp: Long): String {
        val now = Calendar.getInstance()
        val then = Calendar.getInstance().apply { timeInMillis = timestamp }
        val diffMs = now.timeInMillis - timestamp
        val diffMin = diffMs / 60_000L
        return when {
            diffMin < 1 -> "Just now"
            diffMin < 60 -> "${diffMin}m ago"
            now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR) ->
                SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))
            now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR) == 1 ->
                "Yesterday"
            now.get(Calendar.YEAR) == then.get(Calendar.YEAR) ->
                SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestamp))
            else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestamp))
        }
    }

    fun sanitizeFileName(name: String): String {
        val cleaned = name.trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .take(80)
        return cleaned.ifEmpty { "Document" }
    }

    fun ensurePdfDisplayTitle(raw: String): String {
        val stripped = raw.removeSuffix(".pdf").removeSuffix(".PDF").trim()
        return stripped.ifEmpty { "Untitled" }
    }

    fun encodePoints(points: List<NormPoint>): String {
        val arr = JSONArray()
        points.forEach { p ->
            val pair = JSONArray()
            pair.put(p.x.toDouble())
            pair.put(p.y.toDouble())
            arr.put(pair)
        }
        return arr.toString()
    }

    fun decodePoints(json: String): List<NormPoint> {
        return runCatching {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val pair = arr.getJSONArray(i)
                    add(NormPoint(pair.getDouble(0).toFloat(), pair.getDouble(1).toFloat()))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeStrokes(strokes: List<List<NormPoint>>): String {
        val outer = JSONArray()
        strokes.forEach { stroke ->
            val sArr = JSONArray()
            stroke.forEach { p ->
                val pair = JSONArray()
                pair.put(p.x.toDouble())
                pair.put(p.y.toDouble())
                sArr.put(pair)
            }
            outer.put(sArr)
        }
        return outer.toString()
    }

    fun decodeStrokes(json: String): List<List<NormPoint>> {
        return runCatching {
            val outer = JSONArray(json)
            buildList(outer.length()) {
                for (i in 0 until outer.length()) {
                    val sArr = outer.getJSONArray(i)
                    val pts = buildList(sArr.length()) {
                        for (j in 0 until sArr.length()) {
                            val pair = sArr.getJSONArray(j)
                            add(NormPoint(pair.getDouble(0).toFloat(), pair.getDouble(1).toFloat()))
                        }
                    }
                    if (pts.isNotEmpty()) add(pts)
                }
            }
        }.getOrDefault(emptyList())
    }
}
