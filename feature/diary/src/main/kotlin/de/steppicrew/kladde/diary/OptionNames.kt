package de.steppicrew.kladde.diary

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.steppicrew.kladde.data.SubTypeLabelRepository
import de.steppicrew.kladde.model.Ids
import de.steppicrew.kladde.model.SubTypeLabel
import de.steppicrew.kladde.model.SubTypeLabelStatus
import de.steppicrew.kladde.model.Tracker
import java.text.BreakIterator
import java.time.Instant

/**
 * The names of a choice field's options, by tracker id and option key. An option is kept under a
 * key that never changes (in [Tracker.subTypes], and on each day's value), and its name as a
 * [SubTypeLabel], so renaming it renames it on every day, and a removed option still has its
 * name on the days it was picked.
 */
internal val LocalOptionNames = staticCompositionLocalOf<Map<Pair<String, String>, String>> { emptyMap() }

/** [content] with [LocalOptionNames] from the labels. */
@Composable
internal fun ProvideOptionNames(
    labels: SubTypeLabelRepository,
    content: @Composable () -> Unit,
) {
    val all by labels.observeAll().collectAsStateWithLifecycle(emptyList())
    val names = remember(all) { all.associate { (it.trackerId to it.key) to it.shownName } }
    CompositionLocalProvider(LocalOptionNames provides names, content = content)
}

/** The shown name of [tracker]'s option [key]; the key itself if it has none. */
@Composable
internal fun optionName(
    tracker: Tracker,
    key: String,
): String = LocalOptionNames.current[tracker.id to key] ?: key

/**
 * A name that starts with an emoji ("🤧 Angeschlagen") as that emoji and the rest; no emoji (null)
 * and the whole name otherwise. The rest is empty for a name that is only an emoji.
 */
internal fun splitEmoji(name: String): Pair<String?, String> {
    val graphemes = BreakIterator.getCharacterInstance().apply { setText(name) }
    val end = graphemes.next()
    val first = if (end == BreakIterator.DONE) "" else name.substring(0, end)
    val isEmoji = first.isNotEmpty() && Character.getType(first.codePointAt(0)) == Character.OTHER_SYMBOL.toInt()
    return if (isEmoji) first to name.substring(end).trim() else null to name
}

/** One option of a choice field while it is edited: its key (new or kept) and name. */
internal data class ChoiceOption(
    val key: String,
    val name: String,
)

/** Names [tracker]'s [options], keeping each key's label and making one where it has none. */
internal fun SubTypeLabelRepository.nameOptions(
    tracker: Tracker,
    options: List<ChoiceOption>,
) {
    for (option in options) {
        val name = option.name.trim()
        val label = findByKey(tracker.id, option.key)
        if (label == null) {
            recordIfNew(
                SubTypeLabel(Ids.newId(), tracker.id, option.key, SubTypeLabelStatus.SPECIFIED, Instant.now(), displayName = name),
            )
        } else if (label.displayName != name) {
            update(label.copy(displayName = name, status = SubTypeLabelStatus.SPECIFIED))
        }
    }
}
