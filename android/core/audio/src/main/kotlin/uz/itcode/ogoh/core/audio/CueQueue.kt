package uz.itcode.ogoh.core.audio

/**
 * Waiting cues: highest priority first, then oldest. At most [capacity]; when full the lowest
 * and oldest cue is dropped, because a late announcement is worse than none.
 */
class CueQueue(private val capacity: Int = DEFAULT_CAPACITY) {
    private val items = ArrayList<AudioCue>()

    val size: Int get() = items.size

    fun offer(cue: AudioCue) {
        if (items.size >= capacity) {
            val lowest = items.minByOrNull { it.priority } ?: return
            if (lowest.priority > cue.priority) return
            items.remove(lowest)
        }
        items += cue
    }

    fun removeIf(predicate: (AudioCue) -> Boolean) {
        items.removeAll(predicate)
    }

    fun poll(): AudioCue? {
        val best = items.maxByOrNull { it.priority } ?: return null
        items.remove(best)
        return best
    }

    private companion object {
        const val DEFAULT_CAPACITY = 4
    }
}
