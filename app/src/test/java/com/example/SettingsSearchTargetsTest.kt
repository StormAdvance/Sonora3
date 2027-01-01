package com.example

import com.example.feature.more.SETTINGS_SEARCH_INDEX
import com.example.feature.more.SETTINGS_SEARCH_TARGETS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTargetsTest {

    @Test
    fun everySearchEntryHasMatchingTarget() {
        assertTrue("Search index should not be empty", SETTINGS_SEARCH_INDEX.isNotEmpty())
        for (entry in SETTINGS_SEARCH_INDEX) {
            val target = SETTINGS_SEARCH_TARGETS[entry.itemKey]
            assertNotNull("Missing target for search key '${entry.itemKey}' (${entry.title})", target)
            assertEquals(
                "Category mismatch for search key '${entry.itemKey}' (${entry.title})",
                entry.category,
                target!!.category
            )
            assertTrue(
                "Target sectionIndex must be non-negative for '${entry.itemKey}'",
                target.sectionIndex >= 0
            )
            assertTrue(
                "Target sectionKey must not be blank for '${entry.itemKey}'",
                target.sectionKey.isNotBlank()
            )
        }
    }
}
