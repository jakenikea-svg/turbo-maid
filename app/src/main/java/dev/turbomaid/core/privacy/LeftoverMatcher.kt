package dev.turbomaid.core.privacy

/**
 * Detects directories on shared storage that look like leftover data of
 * uninstalled apps (e.g. `com.keeper.cache`).
 *
 * A name is "package-like" when it matches the dotted lowercase pattern
 * `^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$`. A package-like directory is a
 * leftover when it is not installed itself and no installed package owns it
 * as a sub-path (dot-boundary aware: installed `com.keeper` protects
 * `com.keeper.anything` but not `com.keeperx.anything`).
 */
object LeftoverMatcher {

    private val PACKAGE_LIKE = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")

    fun looksLikePackage(name: String): Boolean = PACKAGE_LIKE.matches(name)

    fun findLeftovers(
        dirNames: List<String>,
        installedPackages: Set<String> = emptySet(),
    ): List<String> = dirNames.filter { isLeftover(it, installedPackages) }

    fun isLeftover(name: String, installedPackages: Set<String>): Boolean {
        if (!looksLikePackage(name)) return false
        if (name in installedPackages) return false
        return installedPackages.none { name.startsWith("$it.") }
    }
}
