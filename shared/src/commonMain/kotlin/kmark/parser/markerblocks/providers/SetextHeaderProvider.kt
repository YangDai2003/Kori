package kmark.parser.markerblocks.providers

import kmark.parser.LookaheadText
import kmark.parser.MarkerProcessor
import kmark.parser.ProductionHolder
import kmark.parser.constraints.MarkdownConstraints
import kmark.parser.constraints.eatItselfFromString
import kmark.parser.constraints.extendsPrev
import kmark.parser.constraints.isInListItem
import kmark.parser.markerblocks.MarkerBlock
import kmark.parser.markerblocks.MarkerBlockProvider
import kmark.parser.markerblocks.impl.SetextHeaderMarkerBlock

class SetextHeaderProvider : MarkerBlockProvider<MarkerProcessor.StateInfo> {
    override fun createMarkerBlocks(
        pos: LookaheadText.Position,
        productionHolder: ProductionHolder,
        stateInfo: MarkerProcessor.StateInfo
    ): List<MarkerBlock> {
        if (stateInfo.paragraphBlock != null) {
            return emptyList()
        }
        val currentConstaints = stateInfo.currentConstraints
        if (stateInfo.nextConstraints != currentConstaints) {
            return emptyList()
        }
        // An ATX heading or a thematic break can't be the content of a setext heading
        if (ATX_HEADER_PROVIDER.interruptsParagraph(pos, currentConstaints)
            || HorizontalRuleProvider.isHorizontalRule(pos.currentLine, pos.offsetInCurrentLine)
        ) {
            return emptyList()
        }
        if (MarkerBlockProvider.isStartOfLineWithConstraints(pos, currentConstaints)
            && getNextLineFromConstraints(pos, currentConstaints)?.let { REGEX.matches(it) } == true
        ) {
            return listOf(SetextHeaderMarkerBlock(currentConstaints, productionHolder))
        } else {
            return emptyList()
        }
    }

    override fun interruptsParagraph(
        pos: LookaheadText.Position,
        constraints: MarkdownConstraints
    ): Boolean {
        return false
    }

    private fun getNextLineFromConstraints(
        pos: LookaheadText.Position,
        constraints: MarkdownConstraints
    ): CharSequence? {
        val line = pos.nextLine ?: return null
        val nextLineConstraints = constraints.applyToNextLine(pos.nextLinePosition())
        if (nextLineConstraints.extendsPrev(constraints)) {
            val content = nextLineConstraints.eatItselfFromString(line)
            if (nextLineConstraints.isInListItem() && content.trim().contentEquals("-")) {
                return null
            }
            return content
        } else {
            return null
        }
    }

    companion object {
        val REGEX: Regex = Regex("^ {0,3}(-+|=+) *$")

        private val ATX_HEADER_PROVIDER = AtxHeaderProvider()
    }
}
