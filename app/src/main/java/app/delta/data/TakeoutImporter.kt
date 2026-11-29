package app.delta.data

import android.content.Context
import android.net.Uri

/** Um lugar lido do CSV de uma lista salva do Google Maps (Google Takeout > Salvos). */
data class TakeoutPlace(
    val title: String,
    val note: String,
    val url: String,
    var lat: Double? = null,
    var lng: Double? = null,
    var countryCode: String? = null,
    var city: String = "",
)

object TakeoutImporter {

    /** Lê o CSV. As colunas costumam ser Title, Note, URL (às vezes Tags e Comment). */
    fun parse(context: Context, uri: Uri): List<TakeoutPlace> {
        val text = context.contentResolver.openInputStream(uri)?.use { it.bufferedReader(Charsets.UTF_8).readText() }
            ?: return emptyList()
        val rows = parseCsv(text.removePrefix("﻿"))
        if (rows.isEmpty()) return emptyList()
        val header = rows.first().map { it.trim().lowercase() }
        val iTitle = header.indexOfFirst { it == "title" || it == "título" || it == "titulo" }.takeIf { it >= 0 } ?: 0
        val iNote = header.indexOfFirst { it == "note" || it == "nota" }
        val iUrl = header.indexOfFirst { it == "url" }
        return rows.drop(1).mapNotNull { r ->
            val title = r.getOrNull(iTitle)?.trim().orEmpty()
            if (title.isBlank()) return@mapNotNull null
            val url = if (iUrl >= 0) r.getOrNull(iUrl)?.trim().orEmpty() else ""
            TakeoutPlace(title, if (iNote >= 0) r.getOrNull(iNote)?.trim().orEmpty() else "", url).also { p ->
                coordsFromUrl(url)?.let { (a, b) ->
                    p.lat = a
                    p.lng = b
                }
            }
        }
    }

    /** Alguns links trazem coordenadas (search/lat,lng ou !3dLAT!4dLNG). */
    fun coordsFromUrl(url: String): Pair<Double, Double>? {
        Regex("!3d(-?\\d+\\.\\d+)!4d(-?\\d+\\.\\d+)").find(url)?.let {
            return it.groupValues[1].toDouble() to it.groupValues[2].toDouble()
        }
        Regex("search/(-?\\d+\\.\\d+),\\s*\\+?(-?\\d+\\.\\d+)").find(url)?.let {
            return it.groupValues[1].toDouble() to it.groupValues[2].toDouble()
        }
        Regex("@(-?\\d+\\.\\d+),(-?\\d+\\.\\d+)").find(url)?.let {
            return it.groupValues[1].toDouble() to it.groupValues[2].toDouble()
        }
        return null
    }

    private fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        quoted = false
                    }
                } else {
                    cell.append(c)
                }
            } else {
                when (c) {
                    '"' -> quoted = true
                    ',' -> {
                        row.add(cell.toString())
                        cell.clear()
                    }
                    '\r' -> {}
                    '\n' -> {
                        row.add(cell.toString())
                        cell.clear()
                        if (row.any { it.isNotBlank() }) rows.add(row)
                        row = mutableListOf()
                    }
                    else -> cell.append(c)
                }
            }
            i++
        }
        row.add(cell.toString())
        if (row.any { it.isNotBlank() }) rows.add(row)
        return rows
    }
}
