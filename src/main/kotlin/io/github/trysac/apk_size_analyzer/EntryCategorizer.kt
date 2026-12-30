package io.github.trysac.apk_size_analyzer

private val SIGNATURE_EXTENSIONS: List<String> = listOf(".RSA", ".DSA", ".EC", ".SF", ".MF")
private val APP_DEX_NAME: Regex = Regex("""(?:dex/)?classes\d*\.dex""")
private val ROOT_FOLDERS: Set<String> = setOf("res", "assets", "lib", "META-INF", "dex", "manifest")
private val RESOURCE_FILES: Set<String> =
    setOf("resources.arsc", "resources.pb", "AndroidManifest.xml", "manifest/AndroidManifest.xml")

/** Classifies ZIP entry names according to Android packaging conventions. */
internal object EntryCategorizer {
    /** Returns the [Category] of an entry with the given [name]. */
    fun categorize(name: String): Category {
        val path = modulePath(name)
        return when {
            APP_DEX_NAME.matches(path) -> Category.DEX
            path.startsWith("res/") || path in RESOURCE_FILES -> Category.RESOURCES
            path.startsWith("assets/") -> Category.ASSETS
            path.startsWith("lib/") -> Category.NATIVE
            isSignature(name) -> Category.SIGNATURE
            else -> Category.OTHER
        }
    }

    /**
     * Extracts the ABI from a native library path such as `lib/arm64-v8a/libfoo.so`.
     * Returns `null` when the library is not inside an ABI folder, such as `lib/libfoo.so`.
     */
    fun abi(name: String): String? {
        val segments = modulePath(name).split('/')
        return if (segments.size > 2 && segments[0] == "lib") segments[1] else null
    }

    /**
     * Returns the path inside the module: an AAB keeps each module in its own top-level folder, such as
     * `base/res/`, while an APK has `res/` at the root. Deeper folders with those names, such as
     * `assets/www/res/`, belong to their parent.
     */
    private fun modulePath(name: String): String =
        if (name.substringBefore('/') in ROOT_FOLDERS) name else name.substringAfter('/')

    /** Returns `true` for signature entries under `META-INF/`. */
    private fun isSignature(name: String): Boolean =
        name.startsWith("META-INF/") && SIGNATURE_EXTENSIONS.any { name.endsWith(it) }
}
