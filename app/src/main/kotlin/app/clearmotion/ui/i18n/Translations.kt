package app.clearmotion.ui.i18n

import app.clearmotion.ai.AiAction
import app.clearmotion.ai.CaptionPosition
import app.clearmotion.editor.EditorPanel
import app.clearmotion.editor.StylePart
import app.clearmotion.export.ExportKind
import app.clearmotion.model.MediaFillMode
import java.util.Locale

object AppTranslations {
    val languages: List<LanguageOption> = listOf(
        LanguageOption("en", "English"),
        LanguageOption("es", "Español"),
        LanguageOption("fr", "Français"),
        LanguageOption("de", "Deutsch"),
        LanguageOption("pt", "Português"),
        LanguageOption("id", "Bahasa Indonesia"),
        LanguageOption("ja", "日本語"),
        LanguageOption("ko", "한국어"),
        LanguageOption("zh", "简体中文"),
        LanguageOption("ar", "العربية"),
        LanguageOption("hi", "हिन्दी"),
        LanguageOption("ru", "Русский"),
    )

    private val byCode: Map<String, Strings> = mapOf(
        "en" to StringsEn,
        "es" to StringsEs,
        "fr" to StringsFr,
        "de" to StringsDe,
        "pt" to StringsPt,
        "id" to StringsId,
        "ja" to StringsJa,
        "ko" to StringsKo,
        "zh" to StringsZh,
        "ar" to StringsAr,
        "hi" to StringsHi,
        "ru" to StringsRu,
    )

    fun normalizeCode(code: String): String = when (val lower = code.lowercase(Locale.ROOT).substringBefore('-').substringBefore('_')) {
        "in" -> "id" // Legacy Android Locale code for Indonesian
        else -> lower
    }

    fun forCode(code: String): Strings = byCode[normalizeCode(code)] ?: StringsEn

    fun effectiveCode(setting: String, systemLocale: Locale = Locale.getDefault()): String {
        val candidate = if (setting == "system" || setting.isBlank()) systemLocale.language else setting
        val normalized = normalizeCode(candidate)
        return if (normalized in byCode) normalized else "en"
    }

    fun resolve(setting: String, systemLocale: Locale = Locale.getDefault()): Strings =
        byCode[effectiveCode(setting, systemLocale)] ?: StringsEn

    fun localeFor(setting: String, systemLocale: Locale = Locale.getDefault()): Locale {
        if (setting == "system" || setting.isBlank()) {
            val normalized = normalizeCode(systemLocale.language)
            return if (normalized == systemLocale.language) systemLocale else Locale.forLanguageTag(normalized)
        }
        return Locale.forLanguageTag(normalizeCode(setting))
    }

    fun isRtl(setting: String, systemLocale: Locale = Locale.getDefault()): Boolean =
        effectiveCode(setting, systemLocale) == "ar"

    fun nativeName(code: String, strings: Strings): String =
        if (code == "system") strings.followSystem else languages.firstOrNull { it.code == normalizeCode(code) }?.nativeName ?: code
}

fun Strings.panelTitle(panel: EditorPanel): String = when (panel) {
    EditorPanel.Tools -> ""
    EditorPanel.Speed -> timeRemapping
    EditorPanel.MoveTransform -> transform
    EditorPanel.ColorFill -> fillAndColor
    EditorPanel.EditShape -> editShape
    EditorPanel.EditText -> editText
    EditorPanel.BorderShadow -> frameAndShadow
    EditorPanel.Blending -> opacityAndBlendMode
    EditorPanel.Effects -> effects
    EditorPanel.Camera -> cameraOptions
}

fun Strings.stylePartLabel(part: StylePart): String = when (part) {
    StylePart.ColorFill -> pasteFillColor
    StylePart.BorderShadow -> pasteFrameShadow
    StylePart.Blending -> pasteOpacityBlend
}

fun Strings.exportKindTitle(kind: ExportKind): String =
    exportKindTitles[kind.name] ?: kind.name

fun Strings.mediaFillModeLabel(mode: MediaFillMode): String = when (mode) {
    MediaFillMode.Fill -> fill
    MediaFillMode.Fit -> fit
    MediaFillMode.Stretch -> stretch
}

fun Strings.precomposeLabel(xmlValue: String, fallback: String): String = when (xmlValue) {
    "dynamicResolution" -> adaptiveResolution
    "fixedResolution" -> lockedResolution
    else -> fallback
}

fun Strings.retimingLabel(xmlValue: String, fallback: String): String = when (xmlValue) {
    "freeze" -> freeze
    "stretch" -> stretch
    "loop" -> loop
    "loop-stretch" -> repeatAndStretch
    "blank" -> blank
    else -> fallback
}

fun Strings.captionPositionLabel(pos: CaptionPosition): String = when (pos) {
    CaptionPosition.Top -> posTop
    CaptionPosition.Middle -> posMiddle
    CaptionPosition.Bottom -> posBottom
}

fun Strings.aiActionTitle(action: AiAction): String = when (action) {
    AiAction.Background -> removeBackground
    AiAction.Noise -> reduceNoise
    AiAction.Video -> removeBackgroundVideo
}

fun Strings.aiUnavailableReason(reason: String?): String? = when (reason) {
    null -> null
    "Select an image layer" -> selectImageLayer
    "Select an audio layer" -> selectAudioLayer
    "Coming soon" -> comingSoon
    else -> reason
}

fun Strings.effectCategoryName(id: String, fallback: String): String = effectCategories[id] ?: fallback

fun Strings.blendCategoryName(id: String): String = blendCategories[id] ?: id

fun Strings.blendModeName(id: String, fallback: String): String = blendModes[id] ?: fallback

fun Strings.easingLabel(english: String): String = easingLabels[english] ?: english

fun Strings.fontCategoryName(id: Int, fallback: String): String = fontCategories[id] ?: fallback

fun Strings.fontLanguageName(id: Int, fallback: String): String = fontLanguages[id] ?: fallback

fun Strings.shapeParamLabel(english: String): String = shapeParams[english] ?: english

fun Strings.resolutionLabel(shortSide: Int, fallback: String): String = resolutions[shortSide] ?: fallback

fun Strings.backgroundLabel(name: String): String = backgrounds[name] ?: name

fun Strings.themeDisplayLabel(id: String, label: String): String =
    if (id == "custom") {
        val inner = label.removePrefix("Custom").trim()
        if (inner.startsWith("(") && inner.endsWith(")")) customThemeFormat(inner.substring(1, inner.length - 1))
        else custom
    } else label
