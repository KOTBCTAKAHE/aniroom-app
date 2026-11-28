package space.aniroom.app.util

/**
 * Anti-cheat «did a human touch anything since the last heartbeat?» — mirrors the site's
 * pointer/keyboard tracking. MainActivity marks every touch and key press, PiP buttons count too.
 */
object UserActivity {
    @Volatile private var active = true

    fun mark() { active = true }

    /** Read and reset: each heartbeat reports activity since the previous one. */
    fun consume(): Boolean {
        val value = active
        active = false
        return value
    }
}
