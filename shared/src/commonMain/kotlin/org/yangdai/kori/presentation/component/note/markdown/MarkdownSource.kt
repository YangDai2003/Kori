package org.yangdai.kori.presentation.component.note.markdown

import kmark.ast.ASTNode

/** Wraps a node parsed from normalized text so its offsets refer to the original text. */
internal fun ASTNode.withOriginalOffsets(source: MarkdownSource): ASTNode =
    OffsetMappedNode(this, source)

private class OffsetMappedNode(
    private val delegate: ASTNode,
    private val source: MarkdownSource
) : ASTNode {
    override val type get() = delegate.type
    override val startOffset get() = source.originalOffset(delegate.startOffset)
    override val endOffset get() = source.originalOffset(delegate.endOffset)
    override val parent get() = delegate.parent
    override val children get() = delegate.children
}

/**
 * Holds markdown text normalized to LF line endings (as required by the kmark parser)
 * together with bidirectional offset mappings.
 *
 * kmark requires LF (`\n`) input; CRLF (`\r\n`) and bare CR (`\r`) must be normalized
 * before parsing. Because normalization changes character offsets, all node offsets
 * from the parsed tree are in [text] coordinates. Use [originalOffset] when applying
 * those offsets back to the original source (editor styling), and [normalizedOffset]
 * when feeding original-text positions into normalized coordinates (scroll mapping).
 */
class MarkdownSource private constructor(
    val text: String,
    private val normalToOriginal: IntArray?,
    private val originalToNormal: IntArray?
) {
    /** Maps an offset in [text] back to the corresponding offset in the original input. */
    fun originalOffset(normalizedOffset: Int): Int = map(normalToOriginal, normalizedOffset)

    /** Maps an offset in the original input to the corresponding offset in [text]. */
    fun normalizedOffset(originalOffset: Int): Int = map(originalToNormal, originalOffset)

    private fun map(mapping: IntArray?, offset: Int): Int {
        if (mapping == null) return offset
        val i = offset.coerceIn(0, mapping.lastIndex)
        return mapping[i]
    }

    companion object {
        /**
         * Normalizes CRLF and bare CR to LF. When the input already uses only LF,
         * this returns a zero-cost view with empty mappings.
         */
        fun from(original: CharSequence): MarkdownSource {
            val length = original.length
            var hasCr = false
            for (i in 0 until length) {
                if (original[i] == '\r') {
                    hasCr = true
                    break
                }
            }
            if (!hasCr) return MarkdownSource(original.toString(), null, null)

            val normalized = StringBuilder(length)
            // normalToOriginal[i] = original offset for normalized char index i.
            // originalToNormal[j] = normalized offset for original char index j.
            // Both have an extra final entry mapping length -> length.
            val normalToOriginal = IntArray(length + 1)
            val originalToNormal = IntArray(length + 1)
            var i = 0
            while (i < length) {
                val c = original[i]
                if (c == '\r') {
                    originalToNormal[i] = normalized.length
                    normalized.append('\n')
                    normalToOriginal[normalized.length - 1] = i
                    if (i + 1 < length && original[i + 1] == '\n') {
                        // The LF of a CRLF pair belongs to the same normalized newline.
                        originalToNormal[i + 1] = normalized.length
                        i++
                    }
                } else {
                    originalToNormal[i] = normalized.length
                    normalized.append(c)
                    normalToOriginal[normalized.length - 1] = i
                }
                i++
            }
            originalToNormal[length] = normalized.length
            normalToOriginal[normalized.length] = length
            return MarkdownSource(normalized.toString(), normalToOriginal, originalToNormal)
        }
    }
}
