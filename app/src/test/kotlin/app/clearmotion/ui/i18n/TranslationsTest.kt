package app.clearmotion.ui.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TranslationsTest {
    private val expectedCodes = listOf("en", "es", "fr", "de", "pt", "id", "ja", "ko", "zh", "ar", "hi", "ru")

    @Test
    fun registersAllTwelveLanguagesAndNormalizesLegacyIndonesian() {
        assertEquals(expectedCodes, AppTranslations.languages.map { it.code })
        assertEquals("id", AppTranslations.normalizeCode("in"))
        assertEquals("id", AppTranslations.normalizeCode("in_ID"))
        assertEquals("zh", AppTranslations.normalizeCode("zh-Hans-CN"))
        assertSame(StringsId, AppTranslations.forCode("in"))
        assertSame(StringsEn, AppTranslations.forCode("xx"))
    }

    @Test
    fun resolvesFollowSystemAndFallbackToEnglish() {
        assertEquals("fr", AppTranslations.effectiveCode("system", Locale.FRENCH))
        assertEquals("id", AppTranslations.effectiveCode("system", Locale.forLanguageTag("in-ID")))
        assertEquals("en", AppTranslations.effectiveCode("system", Locale.forLanguageTag("sv-SE")))
        assertSame(StringsJa, AppTranslations.resolve("system", Locale.JAPANESE))
        assertSame(StringsEn, AppTranslations.resolve("", Locale.forLanguageTag("nl")))
        assertEquals("de", AppTranslations.localeFor("de", Locale.US).language)
        assertEquals("id", AppTranslations.localeFor("system", Locale.forLanguageTag("in")).language)
        assertEquals(StringsEs.followSystem, AppTranslations.nativeName("system", StringsEs))
        assertEquals("日本語", AppTranslations.nativeName("ja", StringsEn))
    }

    @Test
    fun detectsArabicAsRightToLeftOnly() {
        assertTrue(AppTranslations.isRtl("ar", Locale.US))
        assertTrue(AppTranslations.isRtl("ar-EG", Locale.US))
        assertTrue(AppTranslations.isRtl("system", Locale.forLanguageTag("ar")))
        for (code in expectedCodes.filter { it != "ar" }) {
            assertFalse("Expected $code to be LTR", AppTranslations.isRtl(code, Locale.forLanguageTag("ar")))
        }
        assertFalse(AppTranslations.isRtl("system", Locale.US))
    }

    @Test
    fun everyLocaleHasNonBlankStringsAndMatchingMapKeys() {
        val stringGetters = Strings::class.java.declaredMethods
            .filter { it.name.startsWith("get") && it.parameterCount == 0 && it.returnType == String::class.java }
            .sortedBy { it.name }
        val mapGetters = Strings::class.java.declaredMethods
            .filter { it.name.startsWith("get") && it.parameterCount == 0 && it.returnType == Map::class.java }
            .sortedBy { it.name }

        assertTrue("Expected String getters on Strings", stringGetters.isNotEmpty())
        assertTrue("Expected Map getters on Strings", mapGetters.isNotEmpty())

        val englishMaps = mapGetters.associate { it.name to (it.invoke(StringsEn) as Map<*, *>) }

        for (lang in AppTranslations.languages) {
            val table = AppTranslations.forCode(lang.code)
            for (getter in stringGetters) {
                val value = getter.invoke(table) as? String
                assertTrue("${lang.code}.${getter.name} must be non-blank", !value.isNullOrBlank())
            }
            for (getter in mapGetters) {
                val map = getter.invoke(table) as Map<*, *>
                val enMap = englishMaps.getValue(getter.name)
                assertEquals("${lang.code}.${getter.name} keys must match English", enMap.keys, map.keys)
                for ((k, v) in map) {
                    val text = v as? String
                    assertTrue("${lang.code}.${getter.name}[$k] must be non-blank", !text.isNullOrBlank())
                }
            }
        }
    }
}
