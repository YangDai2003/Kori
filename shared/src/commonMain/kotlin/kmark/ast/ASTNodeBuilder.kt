package kmark.ast

import kmark.IElementType
import kmark.MarkdownElementTypes
import kmark.MarkdownTokenTypes
import kmark.ast.impl.ListCompositeNode
import kmark.ast.impl.ListItemCompositeNode
import kmark.parser.CancellationToken

open class ASTNodeBuilder(
    protected val text: CharSequence,
    protected val cancellationToken: CancellationToken,
    private val baseOffset: Int
) {
    /**
     * For compatibility only.
     */
    @Deprecated("Use constructor with CancellationToken")
    constructor(text: CharSequence) : this(text, CancellationToken.NonCancellable)

    /**
     * For ABI compatibility.
     */
    constructor(text: CharSequence, cancellationToken: CancellationToken) : this(
        text,
        cancellationToken,
        0
    )

    open fun createLeafNodes(type: IElementType, startOffset: Int, endOffset: Int): List<ASTNode> {
        if (type == MarkdownTokenTypes.WHITE_SPACE) {
            val result = ArrayList<ASTNode>()
            var lastEol = startOffset
            while (lastEol < endOffset) {
                cancellationToken.checkCancelled()

                val nextEol = indexOfSubSeq(text, lastEol, endOffset, '\n')
                if (nextEol == -1) {
                    break
                }

                if (nextEol > lastEol) {
                    result.add(
                        LeafASTNode(
                            MarkdownTokenTypes.WHITE_SPACE,
                            lastEol + baseOffset,
                            nextEol + baseOffset
                        )
                    )
                }
                result.add(
                    LeafASTNode(
                        MarkdownTokenTypes.EOL,
                        nextEol + baseOffset,
                        nextEol + 1 + baseOffset
                    )
                )
                lastEol = nextEol + 1
            }
            if (endOffset > lastEol) {
                result.add(
                    LeafASTNode(
                        MarkdownTokenTypes.WHITE_SPACE,
                        lastEol + baseOffset,
                        endOffset + baseOffset
                    )
                )
            }

            return result
        }
        return listOf(LeafASTNode(type, startOffset + baseOffset, endOffset + baseOffset))
    }

    open fun createCompositeNode(type: IElementType, children: List<ASTNode>): CompositeASTNode {
        cancellationToken.checkCancelled()
        when (type) {
            MarkdownElementTypes.UNORDERED_LIST,
            MarkdownElementTypes.ORDERED_LIST -> {
                return ListCompositeNode(type, children)
            }

            MarkdownElementTypes.LIST_ITEM -> {
                return ListItemCompositeNode(children)
            }

            else -> {
                return CompositeASTNode(type, children)
            }
        }
    }

    companion object {
        fun indexOfSubSeq(s: CharSequence, from: Int, to: Int, c: Char): Int {
            for (i in from..to - 1) {
                if (s[i] == c) {
                    return i
                }
            }
            return -1
        }
    }
}
