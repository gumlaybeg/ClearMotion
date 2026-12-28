package app.clearmotion.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf

data class LanguageOption(val code: String, val nativeName: String)

interface Strings {
    // Common
    val ok: String
    val cancel: String
    val close: String
    val back: String
    val done: String
    val next: String
    val skip: String
    val getStarted: String
    val delete: String
    val rename: String
    val duplicate: String
    val export: String
    val importLabel: String
    val search: String
    val clearSearch: String
    val more: String
    val retry: String
    val apply: String
    val add: String
    val preview: String
    val play: String
    val pause: String
    val undo: String
    val redo: String
    val custom: String
    val none: String
    val all: String
    val refresh: String
    val open: String
    val exit: String
    val unsupportedFileType: String
    val importFailed: String
    val stepOf: (Int, Int) -> String
    val fpsFormat: (Int) -> String

    // Home & WideHome
    val appName: String
    val projects: String
    val assets: String
    val templates: String
    val newProject: String
    val receiveFromPhone: String
    val settings: String
    val searchProjects: String
    val searchAssets: String
    val yourProjects: String
    val yourAssets: String
    val sortByName: String
    val sortByDate: String
    val sortName: String
    val sortDate: String
    val deleteAssetQuestion: String
    val deleteProjectQuestion: String
    val importProjectFile: String
    val chooseFile: String
    val importComplete: String
    val duplicateAsset: String
    val deleteAsset: String
    val noMatchesFound: String
    val nothingMatchedFormat: (String) -> String
    val noAssetsSavedYet: String
    val noProjectsYet: String
    val projectsEmptyPrefix: String
    val projectsEmptyHighlight: String
    val assetsEmptyPrefix: String
    val assetsEmptyHighlight: String
    val tutorialSettingsTitle: String
    val tutorialSettingsBody: String
    val tutorialBrowseTitle: String
    val tutorialBrowseBody: String
    val tutorialTemplatesTitle: String
    val tutorialTemplatesBody: String
    val tutorialCreateTitle: String
    val tutorialCreateBody: String

    // Settings Drawer
    val draftQualityPreview: String
    val demoMode: String
    val openXmlProjects: String
    val newLayerLength: String
    val darkMode: String
    val theme: String
    val playbackResampling: String
    val appTutorial: String
    val about: String
    val demoModeOnTitle: String
    val demoModeOnBody: String
    val removeCaptionModel: String
    val importThemeFile: String
    val customThemeFormat: (String) -> String
    val couldNotReadFile: String
    val couldNotOpenFile: String
    val notAThemeFile: String
    val language: String
    val followSystem: String
    val resamplingLow: String
    val resamplingHigh: String
    val resamplingUltra: String

    // About
    val versionFormat: (String) -> String
    val aboutLicenceLine: String
    val aboutIndependentNote: String
    val aboutCompatibilityNote: String
    val openSourceLicences: String
    val projectHomePage: String
    val loading: String
    val licencesReadError: String

    // New Project Sheet & Project Settings
    val newAsset: String
    val newProjectFormat: (Int) -> String
    val createAsset: String
    val createProject: String
    val projectUpper: String
    val assetUpper: String
    val clearTitleField: String
    val customAspectRatio: String
    val frameRate: String
    val background: String
    val resolution: String
    val assetResolution: String
    val canvasSize: String
    val link: String
    val precompose: String
    val retiming: String
    val editorTutorial: String
    val resolutions: Map<Int, String>
    val backgrounds: Map<String, String>

    // Templates Tab & Template Editor
    val myTemplates: String
    val myPresets: String
    val noTemplates: String
    val noPresets: String
    val deleteTemplateQuestion: String
    val deleteAll: String
    val deleteAllPresetsQuestion: String
    val deletePresetQuestion: String
    val openAsProject: String
    val useTemplate: String
    val dragAcrossToSelect: String
    val tapAgainToSwapHint: String
    val tapCornerToScaleHint: String
    val mediaSlots: String
    val tapToPickMedia: String
    val tapAgainToSwap: String
    val leaveEditorTitle: String
    val leaveEditorBody: String
    val keepEditing: String
    val finishedSwappingTitle: String
    val finishedSwappingBody: String
    val keepEditingTemplate: String
    val goToTimeline: String
    val videoFrozenTitle: String
    val videoFrozenBody: String
    val replace: String
    val scale: String

    // Export
    val exportProject: String
    val availableSpace: String
    val estimatedFileSize: String
    val keepCopyAsTemplate: String
    val info: String
    val exportResolution: String
    val codec: String
    val quality: String
    val qualityLow: String
    val qualityHigh: String
    val format: String
    val size: String
    val projectBundle: String
    val projectBundleInfo: String
    val templateInfo: String
    val exportFailed: String
    val nothingToExport: String
    val mediaMissing: String
    val mediaMissingBodyFormat: (String) -> String
    val notEnoughStorage: String
    val notEnoughStorageBody: String
    val exportingVideo: String
    val exportingGif: String
    val exportingSequence: String
    val exporting: String
    val keepScreenOn: String
    val savedToStorage: String
    val previous: String
    val shareVideo: String
    val shareGif: String
    val shareFrameSequence: String
    val shareImage: String
    val shareProjectXml: String
    val share: String
    val exportKindTitles: Map<String, String>
    val keepingOriginalMedia: String
    val forWorkflowIntegrations: String

    // Editor Chrome & Coach Marks
    val exitToProjectList: String
    val projectSettings: String
    val exportAndShare: String
    val deleteLayer: String
    val layerMenu: String
    val skipBack: String
    val skipForward: String
    val copyAndPaste: String
    val previewMode: String
    val dragToAdjust: String
    val volume: String
    val addKeyframesFirst: String
    val addKeyframesFirstBody: String
    val edTutorialPreviewTitle: String
    val edTutorialPreviewBody: String
    val edTutorialAddTitle: String
    val edTutorialAddBody: String
    val edTutorialTimelineTitle: String
    val edTutorialTimelineBody: String
    val edTutorialPlaybarTitle: String
    val edTutorialPlaybarBody: String
    val edTutorialTopbarTitle: String
    val edTutorialTopbarBody: String

    // Editor Menus, Multi-Select & Structure
    val saveToMyAssets: String
    val flipHorizontally: String
    val flipVertically: String
    val fitToCanvas: String
    val fillTheCanvas: String
    val stretchToCanvas: String
    val releaseClippingMask: String
    val createClippingMask: String
    val convertToOutline: String
    val extractAudio: String
    val markBeats: String
    val mediaInfo: String
    val resetFormat: (String) -> String
    val resetTransform: String
    val location: String
    val rotation: String
    val skew: String
    val selectAllLayers: String
    val duplicateLayer: String
    val duplicateLayersFormat: (Int) -> String
    val savePreset: String
    val copyLayer: String
    val copyLayersFormat: (Int) -> String
    val withItsStyle: String
    val pasteLayer: String
    val pasteLayersFormat: (Int) -> String
    val pasteStyle: String
    val setIntroEnd: String
    val setOutroStart: String
    val camera: String
    val nullLayer: String
    val emptyGroup: String
    val assetProject: String
    val extendClipEnds: String
    val extendClipStarts: String
    val moveClipEnds: String
    val moveClipStarts: String
    val alignClipStarts: String
    val distributeClipStarts: String
    val alignClipEnds: String
    val cancelSelection: String
    val oneLayerSelected: String
    val layersSelectedFormat: (Int) -> String
    val group: String
    val groupAndMask: String
    val groupAndExclude: String
    val deleteSelectedLayers: String
    val alignmentOptions: String
    val groupOptions: String
    val distributeVertically: String
    val distributeHorizontally: String
    val pasteFillColor: String
    val pasteFrameShadow: String
    val pasteOpacityBlend: String

    // Mark Beats
    val oneBookmarkOnTimeline: String
    val bookmarksOnTimelineFormat: (Int) -> String
    val sensitivity: String
    val low: String
    val balanced: String
    val high: String
    val minBeatGap: String
    val msFormat: (Int) -> String
    val detectionMode: String
    val beatGrid: String
    val allPeaks: String
    val readingAudio: String
    val detectingBeats: String
    val noNewBeatsFound: String
    val beatsMarkedFormat: (Int) -> String
    val failedToDetectBeats: String
    val clearAll: String

    // Add Popup, Media/Audio Tabs, Element UI, Layer Tools
    val addLayer: String
    val tabShape: String
    val tabMedia: String
    val tabAudio: String
    val tabObjectAsset: String
    val tabTemplate: String
    val viewAll: String
    val freehandBrush: String
    val penTool: String
    val textTool: String
    val captions: String
    val browseFiles: String
    val pickPhotoVideo: String
    val allowMedia: String
    val allowMore: String
    val showAll: String
    val textToSpeech: String
    val textToSpeechTwoLine: String
    val browseAudio: String
    val pickAudio: String
    val allowAudio: String
    val savedToMyAssetsToast: String
    val emptyAssetCollection: String
    val assetProperties: String
    val openOriginalAsset: String
    val convertToGroup: String
    val unlinkFromAsset: String
    val missingAssetBody: String
    val rebuildSourceProject: String
    val presets: String
    val ai: String
    val fillAndColor: String
    val frameAndShadow: String
    val opacityAndBlendMode: String
    val transform: String
    val editShape: String
    val editText: String
    val editPoints: String
    val editDrawing: String
    val cameraOptions: String
    val effects: String
    val timeRemapping: String
    val removeEveryKeyframe: String

    // Media Info, Captions, Voice, Presets, Fonts, Text, Drawing, Points
    val miName: String
    val miDimensions: String
    val miFrameRate: String
    val miDuration: String
    val miFormat: String
    val miSize: String
    val miSampleRate: String
    val swapMediaFile: String
    val autoCaptions: String
    val wholeProject: String
    val source: String
    val auto: String
    val english: String
    val font: String
    val colour: String
    val outline: String
    val position: String
    val wordsPerCaption: String
    val generate: String
    val notNow: String
    val download: String
    val downloadingSpeechModel: String
    val readingTheAudio: String
    val cancelled: String
    val unableToMakeCaptions: String
    val notEnoughMemorySound: String
    val autoCaptionsUnavailable: String
    val downloadFailed: String
    val typeSomethingToRead: String
    val voiceReadBackFailed: String
    val unableToMakeVoice: String
    val typeWhatVoiceSays: String
    val voice: String
    val speed: String
    val pitch: String
    val loadingVoices: String
    val noOfflineVoices: String
    val makingVoice: String
    val tryAPreset: String
    val presetApplied: String
    val noPresetsSavedYet: String
    val noPresetsHint: String
    val presetDeleted: String
    val renamePreset: String
    val presetStored: String
    val nameIt: String
    val imported: String
    val favorite: String
    val fontsFormat: (String) -> String
    val allFonts: String
    val filteredFonts: String
    val menu: String
    val typeHereToSearch: String
    val sorting: String
    val popular: String
    val alphabetical: String
    val languagesLabel: String
    val allLanguages: String
    val importFonts: String
    val loadingFont: String
    val removeImportedFontQuestion: String
    val deleteFont: String
    val couldNotLoadFont: String
    val fontImportFailedBody: String
    val fontLoadFailedBody: String
    val alignment: String
    val enterYourTextHere: String
    val showAllFonts: String
    val dragToMovePoint: String
    val dragToAimPoint: String
    val dragToAddPoint: String
    val angle: String
    val distance: String
    val contourFormat: (Int) -> String
    val posTop: String
    val posMiddle: String
    val posBottom: String
    val fontCategories: Map<Int, String>
    val fontLanguages: Map<Int, String>

    // Effects, AI & Panels
    val effectsLibrary: String
    val standardSettings: String
    val favourite: String
    val recent: String
    val selectImageLayer: String
    val selectAudioLayer: String
    val comingSoon: String
    val removeBackground: String
    val reduceNoise: String
    val removeBackgroundVideo: String
    val copyEffects: String
    val pasteEffect: String
    val pasteEffects: String
    val addEffect: String
    val effectInfo: String
    val resetToDefaults: String
    val copyEffect: String
    val pasteEffectValues: String
    val visibility: String
    val reorder: String
    val dragToMoveLayer: String
    val width: String
    val height: String
    val xSkew: String
    val ySkew: String
    val cameraView: String
    val focusBlur: String
    val fog: String
    val perspective: String
    val orthographic: String
    val viewAngle: String
    val zoom: String
    val focusDistance: String
    val depthOfField: String
    val blurStrength: String
    val near: String
    val far: String
    val color: String
    val selectMedia: String
    val fill: String
    val fit: String
    val stretch: String
    val stroke: String
    val start: String
    val end: String
    val border: String
    val inside: String
    val center: String
    val outside: String
    val addBorder: String
    val shadow: String
    val alpha: String
    val copyCurve: String
    val pasteCurve: String
    val applyCurveToAll: String
    val disableOvershoot: String
    val enableOvershoot: String
    val adaptiveResolution: String
    val lockedResolution: String
    val freeze: String
    val loop: String
    val repeatAndStretch: String
    val blank: String
    val effectCategories: Map<String, String>
    val blendCategories: Map<String, String>
    val blendModes: Map<String, String>
    val easingLabels: Map<String, String>
    val shapeParams: Map<String, String>
}

val LocalStrings = staticCompositionLocalOf<Strings> { StringsEn }
