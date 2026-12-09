package com.hyperliquid.module

import android.content.Intent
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
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassMaterials
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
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

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("settings", 0) }
    private val appearance by lazy { getSharedPreferences("appearance", 0) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        var page by rememberSaveable { mutableIntStateOf(0) }
        var generation by remember { mutableIntStateOf(0) }
        var preset by remember { mutableStateOf(prefs.getString("preset", "Stock") ?: "Stock") }
        var showDiagnostics by remember { mutableStateOf(false) }
        var showReset by remember { mutableStateOf(false) }
        var showRestart by remember { mutableStateOf(false) }
        var restarting by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val titles = listOf("HyperLiquid", "Физика", "Жидкость", "Жесты", "Настройки")
        val labels = listOf("Главная", "Физика", "Жидкость", "Жесты", "Настройки")
        val destinations = remember {
            listOf(MiuixIcons.Symbol.HomeScreen, MiuixIcons.Symbol.Activity,
                MiuixIcons.Symbol.SoundWave, MiuixIcons.Symbol.XiaomiOneFingerLink,
                MiuixIcons.Symbol.Settings).mapIndexed { i, symbol ->
                GlassNavigationItem(symbol.toImageVector(), label = labels[i])
            }
        }
        val backdrop = rememberLayerBackdrop()
        val panelBackdrop = rememberLayerBackdrop()
        val colors = MiuixTheme.colorScheme
        val background = Brush.linearGradient(listOf(colors.surface, colors.primary.copy(alpha = 1f).let {
            androidx.compose.ui.graphics.lerp(colors.surface, it, 0.12f)
        }, colors.surface))
        // Each destination retains its own scroll position and collapsing title state.
        val listStates = List(5) { rememberLazyListState() }
        val behaviors = List(5) { MiuixScrollBehavior() }
        val listState = listStates[page]
        val behavior = behaviors[page]
        val custom = { preset = "Custom"; prefs.edit().putString("preset", preset).apply(); Unit }

        Scaffold(topBar = {
            GlassTopAppBar(
                title = titles[page],
                subtitle = if (page == 0) "Анимации HyperIsland" else "",
                backdrop = backdrop,
                isContentScrolled = listState.canScrollBackward,
                scrollBehavior = behavior,
                actions = {
                    GlassIconButton(onClick = { showDiagnostics = true }, stroke = null) {
                        Icon(imageVector = MiuixIcons.Symbol.Info.toImageVector(), contentDescription = "Диагностика")
                    }
                },
            )
        }) { padding ->
            Box(Modifier.fillMaxSize()) {
                // Panels sample only this opaque background; never their own recorded content.
                Box(Modifier.matchParentSize().layerBackdrop(panelBackdrop).background(background))
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize()
                        .nestedScroll(behavior.nestedScrollConnection)
                        .layerBackdrop(backdrop)
                        .background(background),
                    contentPadding = PaddingValues(
                        start = 12.dp, end = 12.dp,
                        top = padding.calculateTopPadding(),
                        bottom = 112.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                    ),
                ) {
                    item {
                        key(page, generation) {
                            when (page) {
                                0 -> {
                                    Section("Модуль", panelBackdrop) {
                                        Toggle("enabled", "HyperLiquid", "Улучшенные анимации системного острова", false, custom)
                                        GlassDropdownPreference(
                                            backdrop = backdrop,
                                            title = "Пресет", summary = "Характер движения и растяжения",
                                            items = Presets.configurations.keys.toList() + "Custom",
                                            selectedIndex = (Presets.configurations.keys.toList() + "Custom").indexOf(preset).coerceAtLeast(0),
                                            onSelectedIndexChange = { index ->
                                                val name = (Presets.configurations.keys.toList() + "Custom")[index]
                                                Presets.configurations[name]?.let { applyPreset(name, it); generation++ }
                                                preset = name
                                            },
                                        )
                                    }
                                    Section("Подключение", panelBackdrop) {
                                        val diagnostics = getSharedPreferences("diagnostics", 0)
                                        BasicComponent(
                                            title = if (diagnostics.contains("status")) "Есть отчёт SystemUI" else "Ожидает SystemUI",
                                            summary = if (diagnostics.contains("status")) "Отчёт установки хуков сохранён. Текущее соединение не проверено."
                                                else "Инъекция пока не подтверждена",
                                        )
                                        ArrowPreference(title = "Диагностика", onClick = { showDiagnostics = true })
                                    }
                                    Footnote("Настройки применяются к SystemUI при следующем касании острова.")
                                }
                                1 -> {
                                    Section("Пружина", panelBackdrop) {
                                        Range("stiffness", "Жёсткость", "Скорость возврата к исходной форме", 50f, 800f, 250f, custom)
                                        Range("damping", "Демпфирование", "Сила затухания и выраженность отскока", .2f, 2f, .72f, custom)
                                        Range("mass", "Масса", "Ощущение веса при движении", .2f, 3f, 1f, custom)
                                    }
                                    Footnote("Новая цель сохраняет текущую скорость пружины.")
                                }
                                2 -> {
                                    Section("Форма", panelBackdrop) {
                                        Toggle("liquid", "Жидкий хвост", "Перемычка при растяжении фона", true, custom)
                                        Range("bridge", "Толщина перемычки", "Плотность жидкой формы", .1f, 1f, .45f, custom)
                                    }
                                    Section("Освещение", panelBackdrop) {
                                        Toggle("highlights", "Контурный блик", "Мягкий свет вдоль края острова", false, custom)
                                    }
                                    Footnote("Разделение нескольких системных активностей ещё не реализовано.")
                                }
                                3 -> {
                                    Section("Сворачивание в остров", panelBackdrop) {
                                        Toggle("collapse", "Сужение карточки", "Ширина и высота уменьшаются при свайпе вверх", true, custom)
                                        Toggle("collapseBlur", "Блюр содержимого", "Штатное размытие Xiaomi при сворачивании, если поддерживается устройством", true, custom)
                                    }
                                    Section("Движение", panelBackdrop) {
                                        Range("elasticity", "Растяжение", "Насколько далеко фон следует за пальцем", 0f, 1f, .35f, custom)
                                        Range("velocity", "Инерция", "Импульс после отпускания пальца", 0f, 1f, .3f, custom)
                                    }
                                    Footnote("Штатные действия жестов сохраняются. Растягивается фон; текст и иконки сохраняют форму.")
                                }
                                4 -> {
                                    Section("Оформление", panelBackdrop) {
                                        GlassDropdownPreference(
                                            backdrop = backdrop,
                                            title = "Тема", items = listOf("Системная", "Светлая", "Тёмная"),
                                            selectedIndex = theme, onSelectedIndexChange = onThemeChange,
                                        )
                                    }
                                    Section("Управление", panelBackdrop) {
                                        ArrowPreference(
                                            title = if (restarting) "Ожидание root…" else "Перезапустить SystemUI",
                                            summary = "Завершить процесс через root; Android запустит его заново",
                                            enabled = !restarting, onClick = { showRestart = true },
                                        )
                                        ArrowPreference(title = "Диагностика", summary = "Последний отчёт установки хуков", onClick = { showDiagnostics = true })
                                        ArrowPreference(title = "Экспорт отчёта", onClick = { shareDiagnostics() })
                                        ArrowPreference(title = "Вернуть Stock", summary = "Отключить эффекты и сбросить параметры", onClick = { showReset = true })
                                    }
                                    Section("О модуле", panelBackdrop) {
                                        BasicComponent(title = "HyperLiquid", summary = "0.2.1 • Experimental")
                                        BasicComponent(title = "Совместимость", summary = "HyperOS 4 • проверенная пара APK")
                                        BasicComponent(title = "Интерфейс", summary = "Compose Miuix 0.9.5-rc05")
                                    }
                                    Footnote("На устройстве HyperOS 4 не проверено. Для полного отключения выключите HyperLiquid в LSPosed и перезагрузитесь.")
                                }
                            }
                        }
                    }
                }
                GlassNavigationBar(
                    items = destinations, selectedIndex = page, onSelect = { page = it },
                    backdrop = backdrop,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            GlassDialog(
                backdrop = backdrop, stroke = null,
                show = showRestart, title = "Перезапустить SystemUI?",
                summary = "Статус-бар и системная навигация ненадолго исчезнут. Понадобится root-доступ.",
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
                                            SystemUiRestart.Result.COMMAND_SENT -> "Команда завершения SystemUI выполнена"
                                            SystemUiRestart.Result.DENIED_OR_FAILED -> "Root не выдан либо команда завершилась ошибкой"
                                            SystemUiRestart.Result.TIMED_OUT -> "Время ожидания root истекло. Повторите вручную"
                                            SystemUiRestart.Result.ROOT_UNAVAILABLE -> "Не удалось запустить su. Нужен root-доступ"
                                        }
                                        Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
                                    } finally { restarting = false }
                                }
                            }
                        }, enabled = !restarting, modifier = Modifier.fillMaxWidth(),
                        role = GlassDialogButtonRole.Primary,
                    ) { Text("Перезапустить", style = MiuixTheme.textStyles.button) }
                    GlassDialogButton(onClick = { showRestart = false }, modifier = Modifier.fillMaxWidth()) {
                        Text("Отмена", style = MiuixTheme.textStyles.button)
                    }
                }
            }
            GlassDialog(
                backdrop = backdrop,
                stroke = null,
                show = showDiagnostics, title = "Диагностика",
                summary = diagnosticsText(), onDismissRequest = { showDiagnostics = false },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassDialogButton(onClick = { shareDiagnostics() }, modifier = Modifier.fillMaxWidth(), role = GlassDialogButtonRole.Primary) {
                        Text("Экспортировать", style = MiuixTheme.textStyles.button)
                    }
                    GlassDialogButton(onClick = { showDiagnostics = false }, modifier = Modifier.fillMaxWidth()) {
                        Text("Закрыть", style = MiuixTheme.textStyles.button)
                    }
                }
            }
            GlassDialog(
                backdrop = backdrop,
                stroke = null,
                show = showReset, title = "Вернуть Stock?",
                summary = "Эффекты будут отключены, параметры анимации сброшены.",
                onDismissRequest = { showReset = false },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassDialogButton(onClick = {
                        prefs.edit().clear().apply(); preset = "Stock"; generation++; showReset = false
                    }, modifier = Modifier.fillMaxWidth(), role = GlassDialogButtonRole.Destructive) {
                        Text("Сбросить", style = MiuixTheme.textStyles.button)
                    }
                    GlassDialogButton(onClick = { showReset = false }, modifier = Modifier.fillMaxWidth()) {
                        Text("Отмена", style = MiuixTheme.textStyles.button)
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

    private fun applyPreset(name: String, c: Config) {
        prefs.edit().putString("preset", name).putBoolean("enabled", c.enabled)
            .putFloat("stiffness", c.stiffness.toFloat()).putFloat("damping", c.damping.toFloat())
            .putFloat("mass", c.mass.toFloat()).putFloat("elasticity", c.elasticity.toFloat())
            .putFloat("velocity", c.velocity.toFloat()).putBoolean("liquid", c.liquid)
            .putFloat("bridge", c.bridge.toFloat()).putBoolean("highlights", c.highlights)
            .putBoolean("collapse", c.collapse).putBoolean("collapseBlur", c.collapseBlur).apply()
    }

    private fun diagnosticsText(): String {
        val d = getSharedPreferences("diagnostics", 0)
        val timestamp = d.getLong("time", 0)
        val date = if (timestamp == 0L) "Отчётов пока нет" else DateFormat.format("dd.MM.yyyy HH:mm", timestamp).toString()
        return (d.getString("status", null) ?: "Инъекция не подтверждена") + "\n\n" + date +
            "\nОтчёт отражает установку хуков, а не текущую активность процесса."
    }

    private fun shareDiagnostics() {
        val text = "HyperLiquid 0.2.1 experimental\n" + diagnosticsText() + "\n" + prefs.all
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Диагностика"))
    }

}
