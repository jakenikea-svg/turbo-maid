package dev.turbomaid.core.privacy

/**
 * Detects directories in shared storage that look like leftovers of
 * uninstalled apps (e.g. "com.example.game" at the storage root).
 *
 * Matching is conservative on two axes:
 * - the directory name must look like an Android package name;
 * - an installed package protects itself AND anything it is a dot-boundary
 *   prefix of ("com.keeper" installed protects "com.keeper.x" but not
 *   "com.keeperx.x").
 */
class LeftoverMatcher(
    private val packageLike: Regex = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$"),
) {

    fun isLeftover(dirName: String, installedPackages: Set<String>): Boolean {
        if (!packageLike.matches(dirName)) return false
        if (dirName in installedPackages) return false
        val isProtected = installedPackages.any { pkg -> dirName.startsWith("$pkg.") }
        return !isProtected
    }
}
