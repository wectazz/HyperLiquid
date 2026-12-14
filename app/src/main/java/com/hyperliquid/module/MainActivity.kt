package com.hyperliquid.module

import android.content.Intent
import android.app.LocaleManager
import android.os.LocaleList
import android.os.Bundle
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassMaterials
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.content.edit
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.*
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.*
import top.yukonga.miuix.kmp.preference.*
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class DropdownSession(
    val bounds: Rect, val items: List<String>, val selected: Int, val applyChoice: (Int) -> Unit,
) {
    var open by mutableStateOf(true)
    var choice: Int? = null
}

@Composable
private fun DropdownRow(
    title: String, items: List<String>, selectedIndex: Int, show: (DropdownSession) -> Unit,
    summary: String? = null, onSelectedIndexChange: (Int) -> Unit,
) {
    var anchor by remember { mutableStateOf(Rect.Zero) }
    val haptic = LocalHapticFeedback.current
    BasicComponent(title = title, summary = summary, endActions = {
        Row(Modifier.onGloballyPositioned { anchor = it.boundsInWindow() }, verticalAlignment = Alignment.CenterVertically) {
            val color = MiuixTheme.colorScheme.onSurfaceVariantActions
            Text(items[selectedIndex], modifier = Modifier.padding(end = 8.dp).weight(1f, fill = false),
                fontSize = MiuixTheme.textStyles.body2.fontSize, color = color)
            DropdownArrowEndAction(actionColor = color)
        }
    }, role = androidx.compose.ui.semantics.Role.DropdownList, onClick = {
        if (!anchor.isEmpty) {
            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
            show(DropdownSession(anchor, items, selectedIndex, onSelectedIndexChange))
        }
    })
}

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("settings", 0) }
    private val appearance by lazy { getSharedPreferences("appearance", 0) }
    private val customSettings by lazy { getSharedPreferences("custom_settings", 0) }
    private val appVersion by lazy { packageManager.getPackageInfo(packageName, 0).versionName.orEmpty() }

    private val settingListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        contentResolver.notifyChange(android.net.Uri.parse("content://com.hyperliquid.module.settings"),null)
    }
    override fun onDestroy() { prefs.unregisterOnSharedPreferenceChangeListener(settingListener);super.onDestroy() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        migrateSpringSettings(prefs)
        if (customSettings.all.isNotEmpty()) migrateSpringSettings(customSettings)
        if (prefs.getString("preset", null) !in Presets.names) {
            prefs.edit().putString("preset", if (prefs.getBoolean("enabled", false)) "Кастом" else "Сток").apply()
            if (prefs.contains("enabled")) saveCustomSettings()
        }
        prefs.registerOnSharedPreferenceChangeListener(settingListener)
        enableEdgeToEdge()
        setContent {
            var theme by rememberSaveable { mutableIntStateOf(appearance.getInt("theme", 0)) }
            val dark = when (theme) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MiuixTheme(colors = if (dark) darkColorScheme() else lightColorScheme()) {
                Screen(theme) { selection ->
                    theme = selection
                    appearance.edit().putInt("theme", selection).apply()
                }
            }
        }
    }

    @Composable
    private fun Screen(theme: Int, onThemeChange: (Int) -> Unit) {
        val pagerState = rememberPagerState(pageCount = { 4 })
        val page = pagerState.currentPage
        var generation by remember { mutableIntStateOf(0) }
        var preset by remember { mutableStateOf(prefs.getString("preset", "Сток") ?: "Сток") }
        var showDiagnostics by remember { mutableStateOf(false) }
        var showReset by remember { mutableStateOf(false) }
        var showRestart by remember { mutableStateOf(false) }
        var restarting by remember { mutableStateOf(false) }
        var includePre by remember { mutableStateOf(appearance.getBoolean("includePrereleases", false)) }
        var retry by remember { mutableIntStateOf(0) }
        var checking by remember { mutableStateOf(true) }
        var releases by remember { mutableStateOf<List<GithubRelease>?>(null) }
        var dismissed by rememberSaveable { mutableStateOf<String?>(null) }
        LaunchedEffect(retry) {
            checking = true
            releases = try {
                UpdateChecker.fetch()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            checking = false
        }
        val update = remember(releases, includePre) {
            releases?.let { ReleaseVersion.newest(appVersion, it, includePre) }
        }
        val scope = rememberCoroutineScope()
        val titles = listOf("HyperLiquid", getString(R.string.nav_physics), getString(R.string.nav_gestures), getString(R.string.nav_settings))
        val labels = listOf(getString(R.string.nav_home), getString(R.string.nav_physics), getString(R.string.nav_gestures), getString(R.string.nav_settings))
        val destinations = remember(labels) {
            listOf(MiuixIcons.Symbol.HomeScreen, MiuixIcons.Symbol.Activity,
                MiuixIcons.Symbol.XiaomiOneFingerLink,
                MiuixIcons.Symbol.Settings).mapIndexed { i, symbol ->
                GlassNavigationItem(symbol.toImageVector(), label = labels[i])
            }
        }
        val backdrop = rememberLayerBackdrop()
        var dropdown by remember { mutableStateOf<DropdownSession?>(null) }
        val panelBackdrop = rememberLayerBackdrop()
        val colors = MiuixTheme.colorScheme
        val dark = colors.surface.luminance() < 0.5f
        val background = Brush.linearGradient(listOf(colors.surface, colors.primary.copy(alpha = 1f).let {
            androidx.compose.ui.graphics.lerp(colors.surface, it, 0.12f)
        }, colors.surface))
        // Each destination retains its own scroll position and collapsing title state.
        val listStates = List(4) { rememberLazyListState() }
        val behaviors = List(4) { MiuixScrollBehavior() }
        val behavior = behaviors[page]
        val custom = {
            preset = "Кастом"; prefs.edit().putString("preset", preset).apply()
            saveCustomSettings()
        }

        Scaffold(topBar = {
            GlassTopAppBar(
                title = titles[page],
                subtitle = if (page == 0) getString(R.string.island_animations) else "",
                backdrop = backdrop,
                style = GlassDefaults.style(dark),
                // Keep both action surfaces glassy even under the expanded title.
                // The independent scroll behavior still controls title collapse.
                isContentScrolled = true,
                scrollBehavior = behavior,
                actions = {
                    GlassIconButton(
                        onClick = { if (!restarting) showRestart = true },
                        modifier = Modifier.alpha(if (restarting) .45f else 1f)
                            .semantics { if (restarting) disabled() },
                        backdrop = backdrop,
                        // Inherit Miuix material, theme lighting and the native bloom rim.
                    ) {
                        Icon(imageVector = MiuixIcons.Symbol.Refresh.toImageVector(), contentDescription = getString(R.string.restart_systemui))
                    }
                    Spacer(Modifier.width(8.dp))
                    GlassIconButton(
                        onClick = { showDiagnostics = true },
                        backdrop = backdrop,
                        // Inherit Miuix material, theme lighting and the native bloom rim.
                    ) {
                        Icon(imageVector = MiuixIcons.Symbol.Info.toImageVector(), contentDescription = getString(R.string.diagnostics))
                    }
                },
            )
        }) { padding ->
            Box(Modifier.fillMaxSize()) {
                // Panels sample only this opaque background; never their own recorded content.
                Box(Modifier.matchParentSize().layerBackdrop(panelBackdrop).background(background))
                // Capture all moving pages once; neighboring pages must not overwrite one shared backdrop.
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize().layerBackdrop(backdrop),
                ) { destination ->
                LazyColumn(
                    state = listStates[destination],
                    modifier = Modifier.fillMaxSize()
                        .nestedScroll(behaviors[destination].nestedScrollConnection)
                        .background(background),
                    contentPadding = PaddingValues(
                        start = 12.dp, end = 12.dp,
                        top = padding.calculateTopPadding(),
                        bottom = 112.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                    ),
                ) {
                    item {
                        key(destination, generation) {
                            when (destination) {
                                0 -> {
                                    Section(getString(R.string.module_section), panelBackdrop) {
                                        Toggle("enabled", "HyperLiquid", getString(R.string.enable_summary), false, custom)
                                        DropdownRow(
                                            show = { dropdown = it },
                                            title = getString(R.string.profile), summary = getString(R.string.profile_summary),
                                            items = listOf(getString(R.string.profile_stock), getString(R.string.profile_video), getString(R.string.profile_custom)),
                                            selectedIndex = Presets.names.indexOf(preset).coerceAtLeast(0),
                                            onSelectedIndexChange = { index ->
                                                val name = Presets.names[index]
                                                if (name == "Кастом") restoreCustomSettings()
                                                else applyPreset(name, Presets.configurations.getValue(name))
                                                generation++
                                                preset = name
                                            },
                                        )
                                    }
                                    Section(getString(R.string.connection), panelBackdrop) {
                                        val diagnostics = getSharedPreferences("diagnostics", 0)
                                        BasicComponent(
                                            title = if (diagnostics.contains("status")) getString(R.string.report_available) else getString(R.string.waiting_systemui),
                                            summary = if (diagnostics.contains("status")) getString(R.string.report_saved)
                                                else getString(R.string.injection_pending),
                                        )
                                        ArrowPreference(title = getString(R.string.diagnostics), onClick = { showDiagnostics = true })
                                    }
                                    Footnote(getString(R.string.settings_next_touch))
                                }
                                1 -> {
                                    Section(getString(R.string.spring), panelBackdrop) {
                                        Range("duration", getString(R.string.duration), getString(R.string.duration_summary), .15f, 1.2f, .42f, custom)
                                        Range("bounce", getString(R.string.bounce), getString(R.string.bounce_summary), -1f, .6f, .32f, custom)
                                    }
                                    Section(getString(R.string.liquid_physics), panelBackdrop) {
                                        Toggle("liquidBridge",getString(R.string.bridge),getString(R.string.bridge_summary),true,custom)
                                        Toggle("liquid_split",getString(R.string.liquid_split),"",true,custom)
                                        Toggle("liquid_merge",getString(R.string.liquid_merge),"",true,custom)
                                        for (knob in LiquidSettings.knobs) {
                                            val id=resources.getIdentifier("liquid_"+knob.key.lowercase(),"string",packageName)
                                            Range("liquid_"+knob.key,getString(id),"",knob.low,knob.high,knob.default,custom)
                                        }
                                    }
                                    Footnote(getString(R.string.same_motion))
                                }
                                2 -> {
                                    Section(getString(R.string.press), panelBackdrop) {
                                        Toggle("pressSpring", getString(R.string.spring_press), getString(R.string.press_summary), true, custom)
                                        Range("pressExpansion", getString(R.string.press_growth), getString(R.string.press_growth_summary), .02f, .12f, .04f, custom)
                                    }
                                    Section(getString(R.string.collapse_section), panelBackdrop) {
                                        Toggle("collapse", getString(R.string.collapse_card), getString(R.string.collapse_summary), true, custom)
                                        Toggle("collapseBlur", getString(R.string.content_blur), getString(R.string.blur_summary), true, custom)
                                    }
                                    Section(getString(R.string.window_return), panelBackdrop) {
                                        Toggle("windowReturn",getString(R.string.window_return),getString(R.string.window_return_summary),true,custom)
                                        Range("firstArrivalSpeed",getString(R.string.first_arrival_speed),getString(R.string.first_arrival_speed_summary),.5f,2f,1f,custom)
                                        Range("sideArrivalAdvance",getString(R.string.side_arrival_advance),getString(R.string.side_arrival_advance_summary),0f,2f,.6f,custom)
                                        Toggle("windowBlur",getString(R.string.content_blur),getString(R.string.window_blur_summary),true,custom)
                                    }
                                    Section(getString(R.string.motion), panelBackdrop) {
                                        Range("elasticity", getString(R.string.swipe_sensitivity), getString(R.string.swipe_summary), 0f, 1f, .35f, custom)
                                    }
                                    Footnote(getString(R.string.native_rendering))
                                }
                                3 -> {
                                    Section(getString(R.string.appearance), panelBackdrop) {
                                        val localeManager = getSystemService(LocaleManager::class.java)
                                        val locales = localeManager.applicationLocales
                                        val language = if (locales.isEmpty) 0 else when (locales[0]?.language) { "ru" -> 1; "en" -> 2; else -> 0 }
                                        DropdownRow(
                                            show = { dropdown = it },
                                            title = getString(R.string.language),
                                            items = listOf(getString(R.string.language_system), "Русский", "English"),
                                            selectedIndex = language,
                                            onSelectedIndexChange = { index ->
                                                localeManager.applicationLocales = LocaleList.forLanguageTags(listOf("", "ru", "en")[index])
                                            },
                                        )
                                        DropdownRow(
                                            show = { dropdown = it },
                                            title = getString(R.string.theme), items = listOf(getString(R.string.theme_system), getString(R.string.theme_light), getString(R.string.theme_dark)),
                                            selectedIndex = theme, onSelectedIndexChange = onThemeChange,
                                        )
                                    }
                                    Section(getString(R.string.updates), panelBackdrop) {
                                        ArrowPreference(
                                            title = getString(R.string.check_updates),
                                            summary = when {
                                                checking -> getString(R.string.checking_updates)
                                                releases == null -> getString(R.string.updates_unavailable)
                                                update != null -> getString(R.string.update_versions, appVersion, update)
                                                else -> getString(R.string.no_updates, appVersion)
                                            },
                                            enabled = !checking,
                                            onClick = { checking = true; dismissed = null; retry++ },
                                        )
                                        SwitchPreference(
                                            title = getString(R.string.include_prereleases),
                                            summary = getString(R.string.prerelease_summary),
                                            checked = includePre,
                                            onCheckedChange = {
                                                includePre = it
                                                appearance.edit { putBoolean("includePrereleases", it) }
                                            },
                                        )
                                    }
                                    Section(getString(R.string.management), panelBackdrop) {
                                        Toggle("recorderIsland", getString(R.string.recorder_island),
                                            getString(R.string.recorder_island_hint), true) {}
                                        ArrowPreference(
                                            title = if (restarting) getString(R.string.waiting_root) else getString(R.string.restart_systemui),
                                            summary = getString(R.string.restart_summary),
                                            enabled = !restarting, onClick = { showRestart = true },
                                        )
                                        ArrowPreference(title = getString(R.string.diagnostics), summary = getString(R.string.last_hook_report), onClick = { showDiagnostics = true })
                                        ArrowPreference(title = getString(R.string.export_report), onClick = { shareDiagnostics() })
                                        ArrowPreference(title = getString(R.string.restore_stock), summary = getString(R.string.restore_summary), onClick = { showReset = true })
                                    }
                                    Section(getString(R.string.about), panelBackdrop) {
                                        BasicComponent(title = "HyperLiquid", summary = appVersion)
                                        BasicComponent(title = getString(R.string.compatibility), summary = getString(R.string.compatibility_summary))
                                        BasicComponent(title = getString(R.string.ui_library_label), summary = "Compose Miuix 0.9.5-rc05")
                                    }
                                    Footnote(getString(R.string.experimental_note))
                                }
                            }
                        }
                    }
                }
                }
                GlassNavigationBar(
                    items = destinations,
                    selectedIndex = if (pagerState.isScrollInProgress) pagerState.targetPage else page,
                    onSelect = { destination -> scope.launch { pagerState.animateScrollToPage(destination) } },
                    backdrop = backdrop,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp, vertical = 8.dp),
                )
                // Keep the original bounds through exit, even if the row is recycled.
                dropdown?.let { menu ->
                    val haptic = LocalHapticFeedback.current
                    key(menu) {
                        GlassDropdownPopup(show = menu.open, onDismissRequest = { menu.open = false },
                            anchorBounds = menu.bounds, backdrop = backdrop) {
                            DisposableEffect(menu) {
                                onDispose {
                                    scope.launch {
                                        if (dropdown === menu && !menu.open) {
                                            dropdown = null
                                            menu.choice?.let(menu.applyChoice)
                                        }
                                    }
                                }
                            }
                            menu.items.forEachIndexed { index, label ->
                                GlassPopupItem(text = label, selected = index == menu.selected, onClick = {
                                    if (menu.open) {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        menu.choice = index
                                        menu.open = false
                                    }
                                })
                            }
                        }
                    }
                }
            }
            GlassDialog(
                backdrop = backdrop,
                show = !checking && update != null && dismissed != update && !showRestart && !showDiagnostics && !showReset,
                title = getString(R.string.update_available),
                summary = getString(R.string.update_versions, appVersion, update.orEmpty()),
                onDismissRequest = { dismissed = update },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassDialogButton(
                        modifier = Modifier.fillMaxWidth(), role = GlassDialogButtonRole.Primary,
                        onClick = {
                            update?.let { tag ->
                                dismissed = tag
                                try {
                                    startActivity(Intent(Intent.ACTION_VIEW, UpdateChecker.releasePage(tag)))
                                } catch (_: android.content.ActivityNotFoundException) {
                                    Toast.makeText(this@MainActivity, R.string.no_browser, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                    ) { Text(getString(R.string.open_release), style = MiuixTheme.textStyles.button) }
                    GlassDialogButton(onClick = { dismissed = update }, modifier = Modifier.fillMaxWidth()) {
                        Text(getString(R.string.later), style = MiuixTheme.textStyles.button)
                    }
                }
            }
            GlassDialog(
                backdrop = backdrop,
                show = showRestart, title = getString(R.string.restart_question),
                summary = getString(R.string.restart_warning),
                onDismissRequest = { showRestart = false },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassDialogButton(
                        onClick = {
                            if (!restarting) {
                                showRestart = false
                                restarting = true
                                scope.launch {
                                    try {
                                        val result = withContext(Dispatchers.IO) { SystemUiRestart.execute(cacheDir) }
                                        val message = when (result) {
                                            SystemUiRestart.Result.COMMAND_SENT -> getString(R.string.restart_sent)
                                            SystemUiRestart.Result.DENIED_OR_FAILED -> getString(R.string.restart_denied)
                                            SystemUiRestart.Result.TIMED_OUT -> getString(R.string.restart_timeout)
                                            SystemUiRestart.Result.ROOT_UNAVAILABLE -> getString(R.string.restart_unavailable)
                                        }
                                        Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                                    } finally { restarting = false }
                                }
                            }
                        }, enabled = !restarting, modifier = Modifier.fillMaxWidth(),
                        role = GlassDialogButtonRole.Primary,
                    ) { Text(getString(R.string.restart), style = MiuixTheme.textStyles.button) }
                    GlassDialogButton(onClick = { showRestart = false }, modifier = Modifier.fillMaxWidth()) {
                        Text(getString(R.string.cancel), style = MiuixTheme.textStyles.button)
                    }
                }
            }
            GlassDialog(
                backdrop = backdrop,
                show = showDiagnostics, title = getString(R.string.diagnostics),
                summary = diagnosticsText(), onDismissRequest = { showDiagnostics = false },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassDialogButton(onClick = { shareDiagnostics() }, modifier = Modifier.fillMaxWidth(), role = GlassDialogButtonRole.Primary) {
                        Text(getString(R.string.export), style = MiuixTheme.textStyles.button)
                    }
                    GlassDialogButton(onClick = { showDiagnostics = false }, modifier = Modifier.fillMaxWidth()) {
                        Text(getString(R.string.close), style = MiuixTheme.textStyles.button)
                    }
                }
            }
            GlassDialog(
                backdrop = backdrop,
                show = showReset, title = getString(R.string.restore_question),
                summary = getString(R.string.restore_warning),
                onDismissRequest = { showReset = false },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassDialogButton(onClick = {
                        prefs.edit().clear().apply(); customSettings.edit().clear().apply()
                        preset = "Сток"; generation++; showReset = false
                    }, modifier = Modifier.fillMaxWidth(), role = GlassDialogButtonRole.Destructive) {
                        Text(getString(R.string.reset), style = MiuixTheme.textStyles.button)
                    }
                    GlassDialogButton(onClick = { showReset = false }, modifier = Modifier.fillMaxWidth()) {
                        Text(getString(R.string.cancel), style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }
    }

    @Composable
    private fun Section(title: String, backdrop: Backdrop, content: @Composable ColumnScope.() -> Unit) {
        SmallTitle(text = title, insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp))
        val dark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
        Column(
            modifier = Modifier.fillMaxWidth().glassPanel(
                backdrop = backdrop,
                shape = GlassShape(24.dp),
                material = GlassMaterials.puredThinGlass(dark),
                stroke = null,
                shading = false,
            ),
            content = content,
        )
    }

    @Composable
    private fun Footnote(text: String) {
        Text(text, color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            style = MiuixTheme.textStyles.footnote1, modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp))
    }

    @Composable
    private fun Toggle(key: String, title: String, summary: String, default: Boolean, onCustom: () -> Unit) {
        var checked by remember { mutableStateOf(prefs.getBoolean(key, default)) }
        SwitchPreference(title = title, summary = summary, checked = checked, onCheckedChange = {
            checked = it; prefs.edit().putBoolean(key, it).apply(); onCustom()
        })
    }

    @Composable
    private fun Range(key: String, title: String, summary: String, low: Float, high: Float, default: Float, onCustom: () -> Unit) {
        var value by remember { mutableFloatStateOf(prefs.getFloat(key, default).coerceIn(low, high)) }
        SliderPreference(title = title, summary = summary, value = value, valueText = "%.2f".format(value),
            valueRange = low..high, onValueChange = {
                value = it; prefs.edit().putFloat(key, it).apply(); onCustom()
            })
    }

    private fun migrateSpringSettings(settings: android.content.SharedPreferences) {
        if (settings.contains("duration")) return
        val duration = CollapseGeometry.springResponse(settings.getFloat("stiffness", 250f).toDouble(), settings.getFloat("mass", 1f).toDouble())
        settings.edit().putFloat("duration", duration.coerceIn(.15f, 1.2f))
            .putFloat("bounce", (1f - settings.getFloat("damping", .72f)).coerceIn(-1f, .6f)).apply()
    }

    private fun saveCustomSettings() {
        val editor = customSettings.edit().clear()
        for ((key, value) in prefs.all) when (value) {
            is Boolean -> editor.putBoolean(key, value)
            is Float -> editor.putFloat(key, value)
        }
        editor.apply()
    }

    private fun restoreCustomSettings() {
        if (customSettings.all.isEmpty()) applyPreset("Кастом", Presets.configurations.getValue("Как на видео"))
        else {
            val editor = prefs.edit().putString("preset", "Кастом")
            for ((key, value) in customSettings.all) when (value) {
                is Boolean -> editor.putBoolean(key, value)
                is Float -> editor.putFloat(key, value)
            }
            editor.apply()
        }
    }

    private fun applyPreset(name: String, c: Config) {
        prefs.edit().putString("preset", name).putBoolean("enabled", c.enabled)
            .putFloat("duration", CollapseGeometry.springResponse(c.stiffness, c.mass))
            .putFloat("bounce", (1 - c.damping).toFloat())
            .putFloat("stiffness", c.stiffness.toFloat()).putFloat("damping", c.damping.toFloat())
            .putFloat("mass", c.mass.toFloat()).putFloat("elasticity", c.elasticity.toFloat())
            .putBoolean("collapse", c.collapse).putBoolean("collapseBlur", c.collapseBlur)
            .putBoolean("windowReturn",c.windowReturn).putBoolean("windowBlur",c.windowBlur)
            .putFloat("firstArrivalSpeed",c.firstArrivalSpeed)
            .putFloat("sideArrivalAdvance",c.sideArrivalAdvance)
            .putBoolean("pressSpring", c.pressSpring).putFloat("pressExpansion", c.pressExpansion)
            .putBoolean("liquidBridge", c.liquidBridge)
            .putBoolean("liquid_split",c.liquid.split).putBoolean("liquid_merge",c.liquid.merge).also { editor ->
                for ((key,value) in c.liquid.preferenceValues()) editor.putFloat(key,value)
            }.apply()
    }

    private fun diagnosticsText(): String {
        val d = getSharedPreferences("diagnostics", 0)
        val timestamp = d.getLong("time", 0)
        val date = if (timestamp == 0L) getString(R.string.no_reports) else DateFormat.format("dd.MM.yyyy HH:mm", timestamp).toString()
        return (d.getString("status", null) ?: getString(R.string.injection_unknown)) + "\n\n" + date +
            "\n" + getString(R.string.report_explanation)
    }

    private fun shareDiagnostics() {
        val text = "HyperLiquid $appVersion\n" + diagnosticsText() + "\n" + prefs.all
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), getString(R.string.diagnostics)))
    }

}
