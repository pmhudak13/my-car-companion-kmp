package org.mycarcompanion.app.ui.mechanics

import org.mycarcompanion.app.data.models.JobLineItem
import kotlin.test.Test
import kotlin.test.assertEquals

class LineSuggestionsTest {
    // newest first, like getMyLineHistory()
    private val history = listOf(
        JobLineItem(kind = "part", description = "Motorcraft Filter FL-910-S", unitPrice = 9.0),
        JobLineItem(kind = "part", description = "Motorcraft synthetic blend oil", quantity = 5.0, unitPrice = 8.0),
        JobLineItem(kind = "part", description = "Motorcraft Filter FL-910-S", unitPrice = 7.0),
        JobLineItem(kind = "labor", description = "Oil change", unitPrice = 120.0),
    )

    @Test fun sharedWordFindsBrandPart_onePerName_newestPrice() {
        val s = history.lineSuggestions("part", "oil filter")
        assertEquals(listOf("Motorcraft Filter FL-910-S", "Motorcraft synthetic blend oil"), s.map { it.description })
        assertEquals(9.0, s.first().unitPrice)
    }

    @Test fun kindAndExactMatchAndShortInput() {
        assertEquals(listOf("Oil change"), history.lineSuggestions("labor", "oil").map { it.description })
        assertEquals(emptyList(), history.lineSuggestions("labor", "oil change"))
        assertEquals(emptyList(), history.lineSuggestions("part", "o"))
    }
}

class VehicleSuggestionsTest {
    private val common = listOf( // most shops first, as the DB returns them
        org.mycarcompanion.app.data.models.CommonLine("part", "Motorcraft Filter FL-910-S", 6),
        org.mycarcompanion.app.data.models.CommonLine("part", "Cabin air filter", 3),
        org.mycarcompanion.app.data.models.CommonLine("labor", "Oil change", 8),
    )

    @Test fun blankShowsTopOfKind_typedFiltersByWord_skipsMine() {
        assertEquals(listOf("Motorcraft Filter FL-910-S", "Cabin air filter"), common.vehicleSuggestions("part", "", emptyList()).map { it.description })
        assertEquals(listOf("Cabin air filter"), common.vehicleSuggestions("part", "cabin", emptyList()).map { it.description })
        val mine = listOf(JobLineItem(kind = "part", description = "motorcraft filter fl-910-s"))
        assertEquals(listOf("Cabin air filter"), common.vehicleSuggestions("part", "filter", mine).map { it.description })
    }
}
