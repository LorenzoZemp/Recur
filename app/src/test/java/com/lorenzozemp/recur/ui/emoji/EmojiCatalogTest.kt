package com.lorenzozemp.recur.ui.emoji

import com.lorenzozemp.recur.domain.SubscriptionDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmojiCatalogTest {
    /**
     * The picker uses option ids for identity and files each glyph under one
     * category, so a bad entry would show up as a duplicate or missing cell.
     */
    @Test fun everyOptionIsOneUniqueEmojiInExactlyOneCategory() {
        val ids = EmojiCategory.All.options.map { it.id }
        assertEquals(ids.size, ids.toSet().size)

        val glyphs = mutableSetOf<String>()
        for (category in EmojiCategory.entries.filter { it != EmojiCategory.All }) {
            assertTrue("$category has no options", category.options.isNotEmpty())
            for (option in category.options) {
                assertTrue("${option.id} is not one emoji", SubscriptionDraft.isSingleEmoji(option.glyph))
                assertTrue("Duplicate ${option.glyph}", glyphs.add(option.glyph))
            }
        }
        assertEquals(glyphs.size, EmojiCategory.All.options.size)
    }
}
