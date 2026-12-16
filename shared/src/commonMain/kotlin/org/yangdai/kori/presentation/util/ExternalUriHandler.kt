package org.yangdai.kori.presentation.util

import org.yangdai.kori.data.local.entity.NoteType
import org.yangdai.kori.presentation.navigation.Screen

object ExternalUriHandler {
    // Storage for when a URI arrives before the listener is set up
    private var cached: String? = null

    var listener: ((uri: String) -> Unit)? = null
        set(value) {
            field = value
            if (value != null) {
                // When a listener is set and `cached` is not empty,
                // immediately invoke the listener with the cached URI
                cached?.let { value.invoke(it) }
                cached = null
            }
        }

    // When a new URI arrives, cache it.
    // If the listener is already set, invoke it and clear the cache immediately.
    fun onNewUri(uri: String) {
        cached = uri
        listener?.let {
            it.invoke(uri)
            cached = null
        }
    }
}

internal fun parseExternalUri(uri: String): Screen? {
    val trimmedUri = uri.trim()
    if (trimmedUri.isEmpty()) return null

    val queryStart = trimmedUri.indexOf('?')
    val location = if (queryStart >= 0) trimmedUri.substring(0, queryStart) else trimmedUri
    val parameters = if (queryStart >= 0) {
        parseUriQuery(trimmedUri.substring(queryStart + 1))
    } else {
        emptyMap()
    }

    if (location.startsWith("file://", ignoreCase = true)) {
        return Screen.File(location)
    }
    if (!location.startsWith(Constants.DEEP_LINK, ignoreCase = true)) return null

    val path = location.substring(Constants.DEEP_LINK.length).trim('/')
    if (path.isEmpty()) return null
    val segments = path.split('/').filter { it.isNotEmpty() }
    val id = segments.getOrNull(1)?.decodeUriComponent()
        .orEmpty()
        .ifEmpty { parameters["id"]?.decodeUriComponent().orEmpty() }

    return when (segments.first().lowercase()) {
        "note" -> Screen.Note(
            id = id,
            noteType = parameters.noteType(),
            folderId = parameters["folderId"]?.decodeUriComponent(),
            sharedContentTitle = parameters["title"]?.decodeUriComponent().orEmpty(),
            sharedContentText = parameters["text"]?.decodeUriComponent().orEmpty()
        )

        "template" -> Screen.Template(id = id, noteType = parameters.noteType())
        "folders" -> Screen.Folders
        "settings" -> Screen.Settings
        "file" -> parameters["path"]?.decodeUriComponent()?.let { path -> Screen.File(path) }
        else -> null
    }
}

private fun parseUriQuery(query: String): Map<String, String> = buildMap {
    query.split('&').filter { it.isNotEmpty() }.forEach { parameter ->
        val separator = parameter.indexOf('=')
        val key = if (separator >= 0) parameter.substring(0, separator) else parameter
        val value = if (separator >= 0) parameter.substring(separator + 1) else ""
        if (key.isNotEmpty()) {
            put(key.decodeUriComponent(), value.decodeUriComponent())
        }
    }
}

private fun Map<String, String>.noteType(): Int {
    val ordinal = this["noteType"]?.toIntOrNull()
    return if (ordinal != null && ordinal in NoteType.entries.indices) {
        ordinal
    } else {
        NoteType.PLAIN_TEXT.ordinal
    }
}

private fun String.decodeUriComponent(): String {
    if ('%' !in this) return replace("+", " ")

    val bytes = mutableListOf<Byte>()
    var index = 0
    while (index < length) {
        when {
            this[index] == '+' -> {
                bytes.add(' '.code.toByte())
                index++
            }

            this[index] == '%' && index + 2 < length -> {
                val byte = substring(index + 1, index + 3).toIntOrNull(16)
                if (byte == null) {
                    bytes.addAll(this[index].toString().encodeToByteArray().asIterable())
                    index++
                } else {
                    bytes.add(byte.toByte())
                    index += 3
                }
            }

            else -> {
                bytes.addAll(this[index].toString().encodeToByteArray().asIterable())
                index++
            }
        }
    }
    return bytes.toByteArray().decodeToString()
}
