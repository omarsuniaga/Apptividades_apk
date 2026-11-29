package com.example.domain

import com.example.domain.model.Activity
import com.example.domain.model.ActivityType
import com.example.domain.model.GigCategory
import com.example.domain.rules.EventTypes
import com.example.domain.rules.ShortcutPrefs
import com.example.domain.rules.ShortcutRanker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class EventTypesAndShortcutsTest {

    private val today = LocalDate.of(2026, 11, 27)

    private fun activity(
        supplier: String,
        date: LocalDate = today.minusDays(10),
        tags: List<String> = emptyList(),
        description: String? = null,
        type: ActivityType = ActivityType.EVENTUAL,
    ) = Activity(
        id = "$supplier-$date-${tags.size}-${description.orEmpty()}",
        ownerId = "o",
        title = supplier,
        supplierName = supplier,
        activityType = type,
        eventDate = date,
        venueName = "Hotel",
        amount = BigDecimal.ONE,
        tags = tags,
        description = description,
    )

    private fun many(supplier: String, count: Int) =
        (1..count).map { activity(supplier, today.minusDays(it.toLong())) }

    @Test
    fun `the saved type wins over what the description suggests`() {
        val cocktail = activity("A", tags = listOf("vip", "tipo:Cóctel"), description = "Lobby")

        assertEquals("Cóctel", EventTypes.label(cocktail))
    }

    @Test
    fun `activities saved before keep the inferred type`() {
        assertEquals("Boda", EventTypes.label(activity("A", description = "Boda - Ceremonia")))
        assertEquals(
            "Actividad fija",
            EventTypes.label(activity("A", description = "Lobby", type = ActivityType.FIJO)),
        )
    }

    @Test
    fun `saving a type replaces the previous one and keeps other tags`() {
        val tags = EventTypes.withTag(listOf("vip", "tipo:Boda"), "  Brunch   dominical ")

        assertEquals(listOf("vip", "tipo:Brunch dominical"), tags)
    }

    @Test
    fun `a custom type is eventual unless marked as fixed and built-in names are recognised`() {
        assertEquals(ActivityType.EVENTUAL, EventTypes.categoryFor("Serenata", isFixed = false).activityType)
        assertEquals(ActivityType.FIJO, EventTypes.categoryFor("Serenata", isFixed = true).activityType)
        assertEquals(GigCategory.COCTEL, EventTypes.categoryFor("coctel", isFixed = true))
    }

    @Test
    fun `without preferences the most used come first up to six`() {
        val activities = (1..8).flatMap { many("S$it", 10 - it) }

        val choices = ShortcutRanker.choose(ShortcutRanker.supplierUsage(activities, today), ShortcutPrefs())

        assertEquals(listOf("S1", "S2", "S3", "S4", "S5", "S6"), choices.visible.map { it.label })
        assertEquals(listOf("S7", "S8"), choices.others.map { it.label })
    }

    @Test
    fun `a supplier just saved appears even with a single future gig`() {
        val activities = (1..8).flatMap { many("S$it", 10) } + activity("Nuevo", today.plusDays(20))
        val prefs = ShortcutPrefs().used("nuevo", at = 1_000)

        val choices = ShortcutRanker.choose(ShortcutRanker.supplierUsage(activities, today), prefs)

        assertEquals(6, choices.visible.size)
        assertEquals("Nuevo", choices.visible.first().label)
    }

    @Test
    fun `a supplier created earlier with only an upcoming gig is shown too`() {
        val activities = (1..8).flatMap { many("S$it", 12 - it) } + activity("Nuevo", today.plusDays(1))

        val visible = ShortcutRanker.choose(ShortcutRanker.supplierUsage(activities, today), ShortcutPrefs())
            .visible.map { it.label }

        assertEquals(6, visible.size)
        assertEquals(listOf("S1", "S2", "S3", "S4"), visible.take(4))
        assertTrue("Nuevo" in visible)
    }

    @Test
    fun `future gigs count as use`() {
        val activities = many("Pasado", 1) + listOf(
            activity("Futuro", today.plusDays(3)),
            activity("Futuro", today.plusDays(4)),
        )

        val usage = ShortcutRanker.supplierUsage(activities, today)

        assertEquals(2, usage.first { it.label == "Futuro" }.uses)
    }

    @Test
    fun `pinned ones stay first and are all shown even beyond six`() {
        val activities = (1..9).flatMap { many("S$it", 12 - it) }
        var prefs = ShortcutPrefs()
        (3..9).forEach { prefs = prefs.pin("s$it") }

        val choices = ShortcutRanker.choose(ShortcutRanker.supplierUsage(activities, today), prefs)

        assertEquals(7, choices.visible.size)
        assertTrue(choices.visible.all { it.isPinned })
    }

    @Test
    fun `a removed shortcut moves to the others until it is pinned again`() {
        val usage = ShortcutRanker.supplierUsage(many("A", 3) + many("B", 1), today)
        val hidden = ShortcutPrefs().used("a", at = 5).pin("a").hide("a")

        val choices = ShortcutRanker.choose(usage, hidden)

        assertEquals(listOf("B"), choices.visible.map { it.label })
        assertEquals(listOf("A"), choices.others.map { it.label })
        // Using it again does not bring it back by itself.
        assertFalse(ShortcutRanker.choose(usage, hidden.used("a", 9)).visible.any { it.label == "A" })
        assertTrue(ShortcutRanker.choose(usage, hidden.pin("a")).visible.first().isPinned)
    }

    @Test
    fun `built-in types are offered before any activity and custom ones join them`() {
        val empty = ShortcutRanker.choose(ShortcutRanker.typeUsage(emptyList(), today), ShortcutPrefs())
        assertEquals(GigCategory.entries.map { it.label }, empty.visible.map { it.label })

        val activities = listOf(activity("A", tags = listOf("tipo:Serenata")))
        val withCustom = ShortcutRanker.choose(ShortcutRanker.typeUsage(activities, today), ShortcutPrefs())

        assertEquals("Serenata", withCustom.visible.first().label)
        assertEquals(5, withCustom.visible.size)
    }
}
