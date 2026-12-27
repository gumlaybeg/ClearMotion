package app.absentmotion.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

data class Palette(
    val TopBar: Color,
    val PreviewBg: Color,
    val TimelineBg: Color,
    val Panel: Color,
    val PanelInset: Color,
    val Button: Color,
    val Field: Color,
    val FieldHi: Color,
    val Chosen: Color,
    val Well: Color,
    val Deepest: Color,
    val Line: Color,
    val MenuLine: Color,
    val KeyDigit: Color,
    val KeySymbol: Color,
    val Scrim: Color,
    val PressEditor: Color,
    val OnDark: Color,
    val OnDarkDim: Color,
    val Caption: Color,
    val Faint: Color,
    val Inactive: Color,
    val OnScrim: Color,
    val Accent: Color,
    val AccentLit: Color,
    val AccentGlow: Color,
    val AccentDeep: Color,
    val OnAccent: Color,
    val Cool: Color,
    val CoolDeep: Color,
    val Gold: Color,
    val Warning: Color,
    val Bookmark: Color,
    val LayerBar: Color,
    val LayerBarStripe: Color,
    val TextBar: Color,
    val TextBarStripe: Color,
    val AudioBar: Color,
    val AudioWave: Color,
    val OnBar: Color,
    val OnAudioBar: Color,
    val HomeBg: Color,
    val Card: Color,
    val SheetBg: Color,
    val Navy: Color,
    val HomeAccent: Color,
    val OnNavy: Color,
    val OnNavyAccent: Color,
    val NavyHi: Color,
    val NavyLine: Color,
    val HomeInk: Color,
    val HomeMid: Color,
    val HomeDim: Color,
    val HomeFaint: Color,
    val HomeLine: Color,
    val HomePanel: Color,
    val HomeDrawer: Color,
    val SwitchOff: Color,
    val Thumb: Color,
    val MenuScrim: Color,
    val PressHome: Color,
) {
    fun toMap(): Map<String, Color> = linkedMapOf(
        "TopBar" to TopBar,
        "PreviewBg" to PreviewBg,
        "TimelineBg" to TimelineBg,
        "Panel" to Panel,
        "PanelInset" to PanelInset,
        "Button" to Button,
        "Field" to Field,
        "FieldHi" to FieldHi,
        "Chosen" to Chosen,
        "Well" to Well,
        "Deepest" to Deepest,
        "Line" to Line,
        "MenuLine" to MenuLine,
        "KeyDigit" to KeyDigit,
        "KeySymbol" to KeySymbol,
        "Scrim" to Scrim,
        "PressEditor" to PressEditor,
        "OnDark" to OnDark,
        "OnDarkDim" to OnDarkDim,
        "Caption" to Caption,
        "Faint" to Faint,
        "Inactive" to Inactive,
        "OnScrim" to OnScrim,
        "Accent" to Accent,
        "AccentLit" to AccentLit,
        "AccentGlow" to AccentGlow,
        "AccentDeep" to AccentDeep,
        "OnAccent" to OnAccent,
        "Cool" to Cool,
        "CoolDeep" to CoolDeep,
        "Gold" to Gold,
        "Warning" to Warning,
        "Bookmark" to Bookmark,
        "LayerBar" to LayerBar,
        "LayerBarStripe" to LayerBarStripe,
        "TextBar" to TextBar,
        "TextBarStripe" to TextBarStripe,
        "AudioBar" to AudioBar,
        "AudioWave" to AudioWave,
        "OnBar" to OnBar,
        "OnAudioBar" to OnAudioBar,
        "HomeBg" to HomeBg,
        "Card" to Card,
        "SheetBg" to SheetBg,
        "Navy" to Navy,
        "HomeAccent" to HomeAccent,
        "OnNavy" to OnNavy,
        "OnNavyAccent" to OnNavyAccent,
        "NavyHi" to NavyHi,
        "NavyLine" to NavyLine,
        "HomeInk" to HomeInk,
        "HomeMid" to HomeMid,
        "HomeDim" to HomeDim,
        "HomeFaint" to HomeFaint,
        "HomeLine" to HomeLine,
        "HomePanel" to HomePanel,
        "HomeDrawer" to HomeDrawer,
        "SwitchOff" to SwitchOff,
        "Thumb" to Thumb,
        "MenuScrim" to MenuScrim,
        "PressHome" to PressHome,
    )

    companion object {
        val Names: List<String> = listOf(
            "TopBar",
            "PreviewBg",
            "TimelineBg",
            "Panel",
            "PanelInset",
            "Button",
            "Field",
            "FieldHi",
            "Chosen",
            "Well",
            "Deepest",
            "Line",
            "MenuLine",
            "KeyDigit",
            "KeySymbol",
            "Scrim",
            "PressEditor",
            "OnDark",
            "OnDarkDim",
            "Caption",
            "Faint",
            "Inactive",
            "OnScrim",
            "Accent",
            "AccentLit",
            "AccentGlow",
            "AccentDeep",
            "OnAccent",
            "Cool",
            "CoolDeep",
            "Gold",
            "Warning",
            "Bookmark",
            "LayerBar",
            "LayerBarStripe",
            "TextBar",
            "TextBarStripe",
            "AudioBar",
            "AudioWave",
            "OnBar",
            "OnAudioBar",
            "HomeBg",
            "Card",
            "SheetBg",
            "Navy",
            "HomeAccent",
            "OnNavy",
            "OnNavyAccent",
            "NavyHi",
            "NavyLine",
            "HomeInk",
            "HomeMid",
            "HomeDim",
            "HomeFaint",
            "HomeLine",
            "HomePanel",
            "HomeDrawer",
            "SwitchOff",
            "Thumb",
            "MenuScrim",
            "PressHome",
        )

        fun from(colours: Map<String, Color>, base: Palette = AbsentMotion): Palette = Palette(
            TopBar = colours["TopBar"] ?: base.TopBar,
            PreviewBg = colours["PreviewBg"] ?: base.PreviewBg,
            TimelineBg = colours["TimelineBg"] ?: base.TimelineBg,
            Panel = colours["Panel"] ?: base.Panel,
            PanelInset = colours["PanelInset"] ?: base.PanelInset,
            Button = colours["Button"] ?: base.Button,
            Field = colours["Field"] ?: base.Field,
            FieldHi = colours["FieldHi"] ?: base.FieldHi,
            Chosen = colours["Chosen"] ?: base.Chosen,
            Well = colours["Well"] ?: base.Well,
            Deepest = colours["Deepest"] ?: base.Deepest,
            Line = colours["Line"] ?: base.Line,
            MenuLine = colours["MenuLine"] ?: base.MenuLine,
            KeyDigit = colours["KeyDigit"] ?: base.KeyDigit,
            KeySymbol = colours["KeySymbol"] ?: base.KeySymbol,
            Scrim = colours["Scrim"] ?: base.Scrim,
            PressEditor = colours["PressEditor"] ?: base.PressEditor,
            OnDark = colours["OnDark"] ?: base.OnDark,
            OnDarkDim = colours["OnDarkDim"] ?: base.OnDarkDim,
            Caption = colours["Caption"] ?: base.Caption,
            Faint = colours["Faint"] ?: base.Faint,
            Inactive = colours["Inactive"] ?: base.Inactive,
            OnScrim = colours["OnScrim"] ?: base.OnScrim,
            Accent = colours["Accent"] ?: base.Accent,
            AccentLit = colours["AccentLit"] ?: base.AccentLit,
            AccentGlow = colours["AccentGlow"] ?: base.AccentGlow,
            AccentDeep = colours["AccentDeep"] ?: base.AccentDeep,
            OnAccent = colours["OnAccent"] ?: base.OnAccent,
            Cool = colours["Cool"] ?: base.Cool,
            CoolDeep = colours["CoolDeep"] ?: base.CoolDeep,
            Gold = colours["Gold"] ?: base.Gold,
            Warning = colours["Warning"] ?: base.Warning,
            Bookmark = colours["Bookmark"] ?: base.Bookmark,
            LayerBar = colours["LayerBar"] ?: base.LayerBar,
            LayerBarStripe = colours["LayerBarStripe"] ?: base.LayerBarStripe,
            TextBar = colours["TextBar"] ?: base.TextBar,
            TextBarStripe = colours["TextBarStripe"] ?: base.TextBarStripe,
            AudioBar = colours["AudioBar"] ?: base.AudioBar,
            AudioWave = colours["AudioWave"] ?: base.AudioWave,
            OnBar = colours["OnBar"] ?: base.OnBar,
            OnAudioBar = colours["OnAudioBar"] ?: base.OnAudioBar,
            HomeBg = colours["HomeBg"] ?: base.HomeBg,
            Card = colours["Card"] ?: base.Card,
            SheetBg = colours["SheetBg"] ?: base.SheetBg,
            Navy = colours["Navy"] ?: base.Navy,
            HomeAccent = colours["HomeAccent"] ?: base.HomeAccent,
            OnNavy = colours["OnNavy"] ?: base.OnNavy,
            OnNavyAccent = colours["OnNavyAccent"] ?: base.OnNavyAccent,
            NavyHi = colours["NavyHi"] ?: base.NavyHi,
            NavyLine = colours["NavyLine"] ?: base.NavyLine,
            HomeInk = colours["HomeInk"] ?: base.HomeInk,
            HomeMid = colours["HomeMid"] ?: base.HomeMid,
            HomeDim = colours["HomeDim"] ?: base.HomeDim,
            HomeFaint = colours["HomeFaint"] ?: base.HomeFaint,
            HomeLine = colours["HomeLine"] ?: base.HomeLine,
            HomePanel = colours["HomePanel"] ?: base.HomePanel,
            HomeDrawer = colours["HomeDrawer"] ?: base.HomeDrawer,
            SwitchOff = colours["SwitchOff"] ?: base.SwitchOff,
            Thumb = colours["Thumb"] ?: base.Thumb,
            MenuScrim = colours["MenuScrim"] ?: base.MenuScrim,
            PressHome = colours["PressHome"] ?: base.PressHome,
        )

        val AbsentMotion = Palette(
            TopBar = Color(0xFF1C1C1E),
            PreviewBg = Color(0xFF000000),
            TimelineBg = Color(0xFF141416),
            Panel = Color(0xFF1C1C1E),
            PanelInset = Color(0xFF242426),
            Button = Color(0xFF2C2C2E),
            Field = Color(0xFF333336),
            FieldHi = Color(0xFF3E3E42),
            Chosen = Color(0xFF4A4A4F),
            Well = Color(0xFF151517),
            Deepest = Color(0xFF0A0A0C),
            Line = Color(0xFF2C2C2E),
            MenuLine = Color(0xFF38383A),
            KeyDigit = Color(0xFF3A3A3C),
            KeySymbol = Color(0xFF28282A),
            Scrim = Color(0xF00B0B0D),
            PressEditor = Color(0x18FFFFFF),
            OnDark = Color(0xFFF5F5F7),
            OnDarkDim = Color(0xFFB0B0B8),
            Caption = Color(0xFFC7C7CC),
            Faint = Color(0xFF98989F),
            Inactive = Color(0xFF636366),
            OnScrim = Color(0xFFFFFFFF),
            Accent = Color(0xFF66B2FF),
            AccentLit = Color(0xFF4DA3FF),
            AccentGlow = Color(0xFF99CCFF),
            AccentDeep = Color(0xFF1A3A5C),
            OnAccent = Color(0xFF0B1622),
            Cool = Color(0xFF70D7FF),
            CoolDeep = Color(0xFF1C3F52),
            Gold = Color(0xFFFFD60A),
            Warning = Color(0xFFFF8A82),
            Bookmark = Color(0xFFFF7EB6),
            LayerBar = Color(0xFF45C4B0),
            LayerBarStripe = Color(0xFF3BB5A2),
            TextBar = Color(0xFFFFD60A),
            TextBarStripe = Color(0xFFEFC600),
            AudioBar = Color(0xFF5E5CE6),
            AudioWave = Color(0xFFDAD9FF),
            OnBar = Color(0xFF0C1418),
            OnAudioBar = Color(0xFFFFFFFF),
            HomeBg = Color(0xFFF2F2F7),
            Card = Color(0xFFFFFFFF),
            SheetBg = Color(0xFFE5E5EA),
            Navy = Color(0xFF1C1C1E),
            HomeAccent = Color(0xFF007AFF),
            OnNavy = Color(0xFFFFFFFF),
            OnNavyAccent = Color(0xFF66B2FF),
            NavyHi = Color(0xFF2C2C2E),
            NavyLine = Color(0xFF38383A),
            HomeInk = Color(0xFF000000),
            HomeMid = Color(0xFF55555B),
            HomeDim = Color(0xFF5C5C62),
            HomeFaint = Color(0xFFAEAEB2),
            HomeLine = Color(0xFFD1D1D6),
            HomePanel = Color(0xFFEBEBF0),
            HomeDrawer = Color(0xFFF8F8FA),
            SwitchOff = Color(0xFFD1D1D6),
            Thumb = Color(0xFFFFFFFF),
            MenuScrim = Color(0xCCF2F2F7),
            PressHome = Color(0x10000000),
        )

        val Daylight = Palette(
            TopBar = Color(0xFFFFFFFF),
            PreviewBg = Color(0xFFE5E5EA),
            TimelineBg = Color(0xFFF2F2F7),
            Panel = Color(0xFFF8F8FA),
            PanelInset = Color(0xFFEEEEF2),
            Button = Color(0xFFE5E5EA),
            Field = Color(0xFFF2F2F7),
            FieldHi = Color(0xFFE5E5EA),
            Chosen = Color(0xFFD1D1D6),
            Well = Color(0xFFE5E5EA),
            Deepest = Color(0xFFC7C7CC),
            Line = Color(0xFFD1D1D6),
            MenuLine = Color(0xFFE5E5EA),
            KeyDigit = Color(0xFFEEEEF2),
            KeySymbol = Color(0xFFE0E0E6),
            Scrim = Color(0xF00B0B0D),
            PressEditor = Color(0x10000000),
            OnDark = Color(0xFF000000),
            OnDarkDim = Color(0xFF48484A),
            Caption = Color(0xFF3A3A3C),
            Faint = Color(0xFF636366),
            Inactive = Color(0xFFAEAEB2),
            OnScrim = Color(0xFFFFFFFF),
            Accent = Color(0xFF0055B3),
            AccentLit = Color(0xFF007AFF),
            AccentGlow = Color(0xFF004099),
            AccentDeep = Color(0xFFCFE4FF),
            OnAccent = Color(0xFFFFFFFF),
            Cool = Color(0xFF005E80),
            CoolDeep = Color(0xFFC2EBFA),
            Gold = Color(0xFF8C5A00),
            Warning = Color(0xFFB31921),
            Bookmark = Color(0xFFBF246B),
            LayerBar = Color(0xFF45C4B0),
            LayerBarStripe = Color(0xFF3BB5A2),
            TextBar = Color(0xFFFFD60A),
            TextBarStripe = Color(0xFFEFC600),
            AudioBar = Color(0xFF5E5CE6),
            AudioWave = Color(0xFFDAD9FF),
            OnBar = Color(0xFF0C1418),
            OnAudioBar = Color(0xFFFFFFFF),
            HomeBg = Color(0xFFF2F2F7),
            Card = Color(0xFFFFFFFF),
            SheetBg = Color(0xFFE5E5EA),
            Navy = Color(0xFF1C1C1E),
            HomeAccent = Color(0xFF0055B3),
            OnNavy = Color(0xFFFFFFFF),
            OnNavyAccent = Color(0xFF66B2FF),
            NavyHi = Color(0xFF2C2C2E),
            NavyLine = Color(0xFF38383A),
            HomeInk = Color(0xFF000000),
            HomeMid = Color(0xFF55555B),
            HomeDim = Color(0xFF5C5C62),
            HomeFaint = Color(0xFFAEAEB2),
            HomeLine = Color(0xFFD1D1D6),
            HomePanel = Color(0xFFEBEBF0),
            HomeDrawer = Color(0xFFF8F8FA),
            SwitchOff = Color(0xFFD1D1D6),
            Thumb = Color(0xFFFFFFFF),
            MenuScrim = Color(0xCCF2F2F7),
            PressHome = Color(0x10000000),
        )

        val BuiltIn: List<Pair<String, Palette>> = listOf("AbsentMotion" to AbsentMotion, "Daylight" to Daylight)
    }

    fun withDarkMode(): Palette {
        val editor = if (TopBar.luminance() > 0.5f) AbsentMotion else this
        return editor.copy(
            HomeBg = Color(0xFF000000),
            Card = Color(0xFF1C1C1E),
            SheetBg = Color(0xFF1C1C1E),
            Navy = Color(0xFF3A3A3C),
            HomeAccent = Color(0xFF0A84FF),
            OnNavy = Color(0xFFFFFFFF),
            OnNavyAccent = Color(0xFF66B2FF),
            NavyHi = Color(0xFF48484A),
            NavyLine = Color(0xFF525256),
            HomeInk = Color(0xFFF5F5F7),
            HomeMid = Color(0xFFB0B0B8),
            HomeDim = Color(0xFFA8A8B2),
            HomeFaint = Color(0xFF8E8E93),
            HomeLine = Color(0xFF38383A),
            HomePanel = Color(0xFF2C2C2E),
            HomeDrawer = Color(0xFF121214),
            SwitchOff = Color(0xFF39393D),
            Thumb = Color(0xFFFFFFFF),
            MenuScrim = Color(0xCC000000),
            PressHome = Color(0x18FFFFFF),
        )
    }
}

object Am {
    var palette: Palette by mutableStateOf(Palette.AbsentMotion)

    val editorIsLight: Boolean get() = palette.TopBar.luminance() > 0.5f
    val homeIsLight: Boolean get() = palette.HomeBg.luminance() > 0.5f
    val HomeTitle: Color get() = if (homeIsLight) palette.Navy else palette.HomeInk

    val TopBar: Color get() = palette.TopBar
    val PreviewBg: Color get() = palette.PreviewBg
    val TimelineBg: Color get() = palette.TimelineBg
    val Panel: Color get() = palette.Panel
    val PanelInset: Color get() = palette.PanelInset
    val Button: Color get() = palette.Button
    val Field: Color get() = palette.Field
    val FieldHi: Color get() = palette.FieldHi
    val Chosen: Color get() = palette.Chosen
    val Well: Color get() = palette.Well
    val Deepest: Color get() = palette.Deepest
    val Line: Color get() = palette.Line
    val MenuLine: Color get() = palette.MenuLine
    val KeyDigit: Color get() = palette.KeyDigit
    val KeySymbol: Color get() = palette.KeySymbol
    val Scrim: Color get() = palette.Scrim
    val PressEditor: Color get() = palette.PressEditor

    val OnDark: Color get() = palette.OnDark
    val OnDarkDim: Color get() = palette.OnDarkDim
    val Caption: Color get() = palette.Caption
    val Faint: Color get() = palette.Faint
    val Inactive: Color get() = palette.Inactive
    val OnScrim: Color get() = palette.OnScrim

    val Accent: Color get() = palette.Accent
    val AccentLit: Color get() = palette.AccentLit
    val AccentGlow: Color get() = palette.AccentGlow
    val AccentDeep: Color get() = palette.AccentDeep
    val OnAccent: Color get() = palette.OnAccent

    val Cool: Color get() = palette.Cool
    val CoolDeep: Color get() = palette.CoolDeep
    val Gold: Color get() = palette.Gold
    val Warning: Color get() = palette.Warning
    val Bookmark: Color get() = palette.Bookmark
    val LayerBar: Color get() = palette.LayerBar
    val LayerBarStripe: Color get() = palette.LayerBarStripe
    val TextBar: Color get() = palette.TextBar
    val TextBarStripe: Color get() = palette.TextBarStripe
    val AudioBar: Color get() = palette.AudioBar
    val AudioWave: Color get() = palette.AudioWave
    val OnBar: Color get() = palette.OnBar
    val OnAudioBar: Color get() = palette.OnAudioBar

    val HomeBg: Color get() = palette.HomeBg
    val Card: Color get() = palette.Card
    val SheetBg: Color get() = palette.SheetBg
    val Navy: Color get() = palette.Navy
    val HomeAccent: Color get() = palette.HomeAccent
    val OnNavy: Color get() = palette.OnNavy
    val OnNavyAccent: Color get() = palette.OnNavyAccent
    val NavyHi: Color get() = palette.NavyHi
    val NavyLine: Color get() = palette.NavyLine
    val HomeInk: Color get() = palette.HomeInk
    val HomeMid: Color get() = palette.HomeMid
    val HomeDim: Color get() = palette.HomeDim
    val HomeFaint: Color get() = palette.HomeFaint
    val HomeLine: Color get() = palette.HomeLine
    val HomePanel: Color get() = palette.HomePanel
    val HomeDrawer: Color get() = palette.HomeDrawer
    val SwitchOff: Color get() = palette.SwitchOff
    val Thumb: Color get() = palette.Thumb
    val MenuScrim: Color get() = palette.MenuScrim
    val PressHome: Color get() = palette.PressHome
}
