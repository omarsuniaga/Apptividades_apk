package com.example.domain.rules

import com.example.domain.model.Activity
import com.example.domain.model.ActivityType
import com.example.domain.model.GigCategory
import java.time.LocalDate

/**
 * The event type the artist chose. The database only stores fixed or occasional, so the
 * chosen name travels in the activity tags.
 */
object EventTypes {

    const val TAG_PREFIX = "tipo:"
    const val MAX_LENGTH = 40

    private val SPACES = Regex("\\s+")

    fun clean(label: String): String = label.trim().replace(SPACES, " ").take(MAX_LENGTH).trim()

    fun savedLabel(tags: List<String>): String? = tags
        .firstOrNull { it.startsWith(TAG_PREFIX) }
        ?.removePrefix(TAG_PREFIX)
        ?.let(::clean)
        ?.takeIf { it.isNotEmpty() }

    /** Activities saved before the tag existed keep the type inferred from the description. */
    fun label(activity: Activity): String =
        savedLabel(activity.tags)
            ?: GigCategory.infer(activity.activityType, activity.description).label

    fun withTag(tags: List<String>, label: String): List<String> {
        val others = tags.filterNot { it.startsWith(TAG_PREFIX) }
        val name = clean(label)
        return if (name.isEmpty()) others else others + (TAG_PREFIX + name)
    }

    fun builtIn(label: String): GigCategory? {
        val key = NameNormalizer.normalizeKey(label)
        return GigCategory.entries.firstOrNull { NameNormalizer.normalizeKey(it.label) == key }
    }

    /** Built-in category for [label]; a custom one only needs to say whether it is fixed. */
    fun categoryFor(label: String, isFixed: Boolean): GigCategory =
        builtIn(label) ?: if (isFixed) GigCategory.ACTIVIDAD_FIJA else GigCategory.BODA

    fun isFixed(label: String, activities: List<Activity>): Boolean =
        builtIn(label)?.let { it.activityType == ActivityType.FIJO }
            ?: activities.any {
                it.activityType == ActivityType.FIJO &&
                    NameNormalizer.normalizeKey(savedLabel(it.tags)) == NameNormalizer.normalizeKey(label)
            }
}

enum class ShortcutKind { SUPPLIER, EVENT_TYPE }

enum class ShortcutAction { PIN, UNPIN, REMOVE }

/** What the artist decided about the shortcuts, plus when each one was last saved. */
data class ShortcutPrefs(
    val pinned: Set<String> = emptySet(),
    val hidden: Set<String> = emptySet(),
    val usedAt: Map<String, Long> = emptyMap(),
) {
    fun pin(key: String) = copy(pinned = pinned + key, hidden = hidden - key)

    fun unpin(key: String) = copy(pinned = pinned - key)

    /** Removes the shortcut only; the supplier or type and its activities stay. */
    fun hide(key: String) = copy(hidden = hidden + key, pinned = pinned - key)

    fun used(key: String, at: Long) = if (key.isEmpty()) this else copy(usedAt = usedAt + (key to at))
}

data class ShortcutUsage(
    val key: String,
    val label: String,
    val uses: Int,
    val lastDate: LocalDate? = null,
)

data class ShortcutItem(
    val key: String,
    val label: String,
    val isPinned: Boolean = false,
)

data class ShortcutChoices(
    val visible: List<ShortcutItem> = emptyList(),
    val others: List<ShortcutItem> = emptyList(),
)

object ShortcutRanker {

    const val VISIBLE_LIMIT = 6
    private const val RECENT_SLOTS = 2

    /**
     * Pinned first, then the last ones the artist saved, then the most used. Pinned
     * shortcuts are always shown, even beyond [VISIBLE_LIMIT].
     */
    fun choose(usage: List<ShortcutUsage>, prefs: ShortcutPrefs): ShortcutChoices {
        val byUse = usage.sortedWith(
            // Stable for ties without dates, so the built-in types keep their order.
            compareByDescending<ShortcutUsage> { it.uses }
                .thenByDescending { it.lastDate ?: LocalDate.MIN },
        )
        val pinned = byUse.filter { it.key in prefs.pinned }
        val candidates = byUse.filter { it.key !in prefs.pinned && it.key !in prefs.hidden }
        val recent = candidates
            .filter { it.key in prefs.usedAt }
            .sortedByDescending { prefs.usedAt.getValue(it.key) }
            .take(RECENT_SLOTS)
        val free = (VISIBLE_LIMIT - pinned.size).coerceAtLeast(0)
        val others = candidates.filterNot { it in recent }
        val frequent = others.take((free - RECENT_SLOTS).coerceAtLeast(0))
        // Recent slots still empty (nothing saved with this phone yet) go to whoever has the
        // latest or next gig, so a new supplier created earlier is not left out.
        val latest = others.filterNot { it in frequent }
            .sortedByDescending { it.lastDate ?: LocalDate.MIN }
        val automatic = (recent + frequent + latest).take(free)
        val visible = pinned + automatic
        return ShortcutChoices(
            visible = visible.map { ShortcutItem(it.key, it.label, it.key in prefs.pinned) },
            others = usage.filterNot { item -> visible.any { it.key == item.key } }
                .sortedBy { it.label.lowercase() }
                .map { ShortcutItem(it.key, it.label) },
        )
    }

    /** Uses over the last year, counting confirmed future gigs too. */
    fun supplierUsage(activities: List<Activity>, today: LocalDate): List<ShortcutUsage> {
        val named = activities.filter { it.supplierName.isNotBlank() }
        val resolution = NameNormalizer.buildSupplierResolution(named.map { it.supplierName })
        val cutoff = today.minusDays(365)
        return named
            .groupBy { resolution.canonicalKey(it.supplierName) }
            .filterKeys { it.isNotEmpty() }
            .map { (key, list) ->
                ShortcutUsage(
                    key = key,
                    label = resolution.canonicalToDisplay[key] ?: list.first().supplierName.trim(),
                    uses = list.count { !it.eventDate.isBefore(cutoff) },
                    lastDate = list.maxOf { it.eventDate },
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    /** The built-in types plus every custom one found in the activities. */
    fun typeUsage(activities: List<Activity>, today: LocalDate): List<ShortcutUsage> {
        val cutoff = today.minusDays(365)
        val byKey = activities.groupBy { NameNormalizer.normalizeKey(EventTypes.label(it)) }
        fun usageOf(key: String, label: String): ShortcutUsage {
            val list = byKey[key].orEmpty()
            return ShortcutUsage(
                key = key,
                label = label,
                uses = list.count { !it.eventDate.isBefore(cutoff) },
                lastDate = list.maxOfOrNull { it.eventDate },
            )
        }
        val builtIn = GigCategory.entries.map { usageOf(NameNormalizer.normalizeKey(it.label), it.label) }
        val custom = byKey
            .filterKeys { key -> key.isNotEmpty() && builtIn.none { it.key == key } }
            .map { (key, list) -> usageOf(key, EventTypes.label(list.maxBy { it.eventDate })) }
        return builtIn + custom
    }
}
