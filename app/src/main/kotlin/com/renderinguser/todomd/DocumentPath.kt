package com.renderinguser.todomd

import java.net.URLDecoder

/**
 * Resolves a human-readable full file path for a SAF document URI, for display in the
 * quick-switch popup. Pure Kotlin so it can be unit-tested on the JVM.
 *
 * - External storage provider document ids (`primary:<rel>`, `<volume>:<rel>`) map to
 *   `/storage/emulated/0/<rel>` and `/storage/<volume>/<rel>`.
 * - `raw:<path>` document ids map to `<path>`.
 * - Any other provider falls back to the percent-decoded document URI (or decoded document id
 *   when it already starts with `/`).
 */
object DocumentPath {
    fun forUri(uriString: String): String {
        val clean = uriString.substringBefore('#').substringBefore('?')
        val rawDocId = extractDocumentId(clean)
        val docId = rawDocId?.let { decode(it) }
        if (clean.startsWith("content://com.android.externalstorage.documents/") && docId != null) {
            resolveExternalStorage(docId)?.let { return it }
        }
        if (docId != null) {
            if (docId.startsWith("raw:")) return docId.removePrefix("raw:")
            if (docId.startsWith("/")) return docId
        }
        return decode(clean)
    }

    private fun extractDocumentId(uri: String): String? {
        val marker = "/document/"
        val idx = uri.lastIndexOf(marker)
        if (idx >= 0) return uri.substring(idx + marker.length).takeIf { it.isNotEmpty() }
        val afterScheme = uri.substringAfter("://", "")
        val slash = afterScheme.indexOf('/')
        if (slash < 0) return null
        return afterScheme.substring(slash + 1).substringAfterLast('/').takeIf { it.isNotEmpty() }
    }

    private fun resolveExternalStorage(docId: String): String? {
        if (docId.startsWith("raw:")) {
            val path = docId.removePrefix("raw:")
            return if (path.startsWith("/")) path else "/$path"
        }
        val colon = docId.indexOf(':')
        if (colon <= 0) return null
        val volume = docId.substring(0, colon)
        val relative = docId.substring(colon + 1).trimStart('/')
        val base = if (volume.equals("primary", ignoreCase = true)) "/storage/emulated/0" else "/storage/$volume"
        return if (relative.isEmpty()) base else "$base/$relative"
    }

    private fun decode(value: String): String = try {
        URLDecoder.decode(value, "UTF-8")
    } catch (_: Exception) {
        value
    }
}
