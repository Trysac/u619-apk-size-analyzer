package io.github.trysac.apk_size_analyzer

/**
 * Categories used to classify entries inside an APK or AAB archive.
 *
 * Each category has a display name used in budget files and command-line output.
 *
 * @property displayName name used in budget files and command-line output
 */
public enum class Category(
    public val displayName: String,
) {
    /** DEX files (`classes*.dex`). */
    DEX("dex"),

    /** Resources such as `res/`, `resources.arsc`, and the manifest. */
    RESOURCES("resources"),

    /** Native libraries under `lib/`. */
    NATIVE("native"),

    /** Assets under `assets/`. */
    ASSETS("assets"),

    /** Signature files under `META-INF/`. */
    SIGNATURE("signature"),

    /** Everything else. */
    OTHER("other"),
}
