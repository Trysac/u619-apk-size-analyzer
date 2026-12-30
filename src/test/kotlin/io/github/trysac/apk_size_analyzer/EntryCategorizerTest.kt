package io.github.trysac.apk_size_analyzer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class EntryCategorizerTest {
    @Test
    fun `native library inside an ABI folder reports that ABI`() {
        assertEquals("arm64-v8a", EntryCategorizer.abi("lib/arm64-v8a/libfoo.so"))
        assertEquals("arm64-v8a", EntryCategorizer.abi("base/lib/arm64-v8a/libfoo.so"))
    }

    @Test
    fun `native library without an ABI folder does not report a fake ABI`() {
        assertNull(EntryCategorizer.abi("lib/libfoo.so"))
        assertNull(EntryCategorizer.abi("lib/"))
    }

    @Test
    fun `folders nested inside assets do not change the category`() {
        assertEquals(Category.ASSETS, EntryCategorizer.categorize("assets/www/res/logo.png"))
        assertEquals(Category.ASSETS, EntryCategorizer.categorize("base/assets/lib/tool.js"))
        assertEquals(Category.ASSETS, EntryCategorizer.categorize("assets/plugin/classes.dex"))
        assertEquals(Category.OTHER, EntryCategorizer.categorize("com/example/res/table.bin"))
    }

    @Test
    fun `AAB resource table and manifest are resources in any module`() {
        assertEquals(Category.RESOURCES, EntryCategorizer.categorize("base/resources.pb"))
        assertEquals(Category.RESOURCES, EntryCategorizer.categorize("camera/manifest/AndroidManifest.xml"))
        assertEquals(Category.DEX, EntryCategorizer.categorize("camera/dex/classes2.dex"))
    }

    @Test
    fun `root entries of an APK keep their category`() {
        assertEquals(Category.DEX, EntryCategorizer.categorize("classes.dex"))
        assertEquals(Category.RESOURCES, EntryCategorizer.categorize("resources.arsc"))
        assertEquals(Category.RESOURCES, EntryCategorizer.categorize("AndroidManifest.xml"))
        assertEquals(Category.SIGNATURE, EntryCategorizer.categorize("META-INF/CERT.RSA"))
        assertEquals(Category.OTHER, EntryCategorizer.categorize("META-INF/services/example"))
    }
}
