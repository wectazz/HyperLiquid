# Анализ предоставленных APK

## Уточнение 0.4.13

Удержание формирует границы left-dx/top-dy/right+dx/bottom+dy с dx=width×pressExpansion/2, dy=height×pressExpansion/2 и общий scale=1+pressExpansion. Координата центра не меняется. Старый ключ сжатия не мигрируется в рост. Бюджет smallReturnDamping изменён на 0,08×targetSize/(startSize-targetSize): пользователь посчитал 1,5% незаметным. Скорость по-прежнему не сбрасывается, stiffness/mass не меняются, жёсткого покадрового clamp нет.

## Сжатие музыкального круга 0.4.12

Запись 19-44-26-622: 472 кадра, 576×1280, средняя частота 54,66 кадра/с. Просмотрены 24 обзорных и 30 подробных кадров верхней области. На 6,78 с и 8,10 с музыкальный круг после collapse заметно уже своей конечной ширины; это отдельный перелёт после карточки, а не только press-сжатие. Первоначальное предположение об общей силе нажатия не соответствовало этим кадрам.

Для пружины из покоя M=exp(-πζ/√(1-ζ²)). При большой разнице expanded→small даже M≈0,05 даёт десятки пикселей отрицательного размера. smallReturnDamping ограничивает M бюджетом 0,015×targetSize/(startSize-targetSize), переводит его в ζ=-ln(M)/√(π²+ln²(M)) и берёт максимум с выбранным затуханием по обеим осям. Меняется только geometry easing перехода с SmallIslandAlpha≈1 и ExpandedAlpha=0; остальные переходы и пресс сохраняют выбранную пружину. Нет покадрового clamp и сброса скорости. Бюджет аналитически относится к нулевой начальной скорости, а не гарантирует предел при произвольной скорости жеста; тест дополнительно покрывает скорости ±0,5ω×distance.

## Нажатие и прерывание 0.4.11

IslandGestureAnimator.onPressBigIsland/onPressExpanded формируют AnimState напрямую: clip-границы с отступом 2,5% с каждой стороны и scale=0,95, затем вызывают Folme.to без IslandTransitionExecutor. SmallIsland использует отступ 5% и scale=0,9. Исходный SCALE_EASE — критическая пружина с response=1×islandAnimScale. Этим объясняется, почему подмена переходов не распространялась на удержание. Точное внутреннее поведение Dynamic Island Apple из WWDC23 не выводится: источник описывает общую модель и непрерывность позиции/скорости, а не значения press-анимации острова.

PressSpringHooks ограничивает подмену easing областью onPress/resetPress конкретного delegate и потока. Три native private press-target на телефонах задают симметричный clip с силой из настроек и согласованный scale содержимого. Используются исходные координаты, FolmeStyle.to и native emptyAnimListener с наследуемым onUpdate; фон/outline/текст рисует Xiaomi. Отдельных setTo/cancel/fromSpeed и рисующих View нет. На планшете сохраняются исходные targets/listeners с дополнительной защитой от смены layout. ResetPress остаётся Xiaomi; общий хук toAnimState в этой области пропускается, чтобы переключатель нажатия действительно возвращал native easing.

В 0.4.10 изменялся только easing штатного сжатия, пользователь признал отклик слабым. В 0.4.11 начальная сила 10% вместо 5% у big/expanded и диапазон 4–18%. Тест проверяет совпадение центра, относительных размеров и отсутствия дополнительного смещения содержимого. Другой тест проверяет прерывание нажатия через 30/80/200/1000 мс с сохранением позиции и скорости и устойчивым возвратом.

Новая запись 19-28-56-310: 183 кадра, 576×1280, средняя частота 54,82 кадра/с. Просмотрены 32 обзорные выборки. Удалён сброс tracked-привязки на ACTION_DOWN: он мог передать ещё движущееся содержимое независимым native transforms. Это конкретное изменение пути прерывания, а не доказательство отсутствия всех подёргиваний.

## Привязка свайпа 0.4.9

Пользователь отделил проблему свайпа вверх от нормально работающего переключения карточек по нажатию. CollapseContentSyncHooks получает конкретный real content view от адаптера swipeUpExpandedAnimation после валидации геометрии. Только этот View временно отслеживается через WeakHashMap.

После native updateExpanded текущие clip start/top/end/bottom используются для transform корневых expanded/big/small View: scaleX=clipWidth/layoutWidth, scaleY=clipHeight/layoutHeight; translation=clipStart-layoutOrigin-pivot*(1-scale). Учитываются смещения родителей до real holder. При неизвестном масштабированном/вращающемся родителе, нулевом размере или невалидной геометрии сохраняется native результат. Alpha/blur и native callbacks не заменяются этой привязкой. Тест проверяет совпадение всех четырёх преобразованных углов с текущим контуром на всём пути Expanded → Big.

0.4.8 отслеживала только expanded View и завершала привязку при его исчезновении. Логи подтверждали сотен кадров применения, однако запись Screenrecorder-2026-12-10-19-21-08-339.mp4 (2,058 с) показывала смещение уже компактного текста. В 0.4.9 привязка продолжается для big/small формы; дополнительные смещения её левой/правой областей обнуляются только внутри этого сценария. После завершения анимации привязка снимается. Очистка на новом ACTION_DOWN, существовавшая в 0.4.9, удалена в 0.4.11. Обычный tap-to-expand сам по себе не активирует привязку.

Пользователь подтвердил синхронность именно этого сценария в 0.4.9. Это не доказательство корректности всех шаблонов, orientations, многозадачности или полноэкранного handoff лаунчера.

## Синхронизация 0.4.7

Запись пользователя Screenrecorder-2026-12-10-19-08-52-149.mp4: 9,809 с, 576×1280, средняя частота 52,71 кадра/с. Просмотрены 40 обзорных выборок и начало раскрытия 0,56–0,935 с с шагом 25 мс. В начале перехода виден отдельный чёрный силуэт; пользователь уточнил, что содержимое должно двигаться вместе с островом, а не оставаться независимо зафиксированным.

ForegroundHooks/ContentTransform удалены. Формально правильное обратное преобразование не соответствовало требуемой визуальной связи и применялось к целым дочерним поддеревьям, а не только к тексту. Также удалены добавочные импульсы только для clip-границ и замена X/Y конечных scale одним min-значением. Эти вмешательства могли разъединять форму поверхности, маску и содержимое. Остались native цели и общие параметры Folme; в адаптере свайпа scaleX=clipWidth/expandedWidth, scaleY=clipHeight/expandedHeight.

В исходниках IslandPropertyUpdater.updateContainer существующий DynamicIslandBackgroundView получает actual-координаты лишь внутри getOutline. BackgroundSyncHooks после исходного updateContainer повторяет ту же формулу translation+clip для уже существующего background и вызывает invalidate. ActualWidth/ActualHeight — правая/нижняя координата, не размеры. При невалидном прямоугольнике или трёх ошибках синхронизация отступает к Xiaomi. Телеметрия frames/staleBounds показывает число обновлений и отличавшихся до синхронизации границ, но не считается доказательством устранения визуального дефекта. Альфа, native Drawable, outline provider, поля Y и соседи не меняются.

## Откат высоты 0.4.6

После пользовательской проверки 0.4.5 перенос карточки к камере целиком отменён по явному запросу. Описанные ниже CardPositionHooks, подмена expandedViewY, маска соседей и синхронизация native background являются историей эксперимента и отсутствуют в текущем коде. ForegroundHooks с компенсацией дочернего масштаба сохранён отдельно.

## Общая координата, содержимое и фон 0.4.5

DynamicIslandBaseContentView.calculateBigIslandY вычисляет islandViewMarginTop и отдельную expandedViewY ниже статус-бара. В логах устройства: cameraY=59, islandTop=9, expandedViewY=132. Изменение только getter привело к скачку при нажатии: onPressExpanded читал прежнее значение после AOT inlining. Теперь после native calculateBigIslandY сохраняется исходное значение и меняется само поле expandedViewY. Getter обслуживает уже созданные до установки хука View. При обновлении настроек записи в View отправляются через post на UI-поток; «Сток» восстанавливает исходное Y.

DynamicIslandWindowView держит DynamicIslandBackgroundView отдельным соседним View. DynamicIslandContentView.setAlpha обновляет и content, и этот фон. Маска соседей действует в точном override setAlpha, а setCurrent ExpandedStateHandler повторно применяет запомненные native alpha; при закрытии они возвращаются. Для updateContainer и двух вызывающих обработчиков сделан адресный deoptimize, подтверждённый true на телефоне.

IslandPropertyUpdater.updateContainer меняет actualLeft/Top/Width/Height фонового View лишь внутри getOutline. После updateExpanded эти четыре координаты теперь явно синхронизируются по той же native формуле translation+clip, затем инвалидируется существующий фон. ActualWidth/ActualHeight здесь означают правую/нижнюю координату drawable, а не размеры. 0.4.4 ошибочно гасила native background по alpha раскрытого содержимого; это сделало карточку прозрачной. Затухание удалено.

Отключение transform-анимации целого BigIsland/Expanded View в 0.4.3 убрало нужное движение поверхности. Вместо этого ForegroundHooks сохраняет native transform родителя, а прямым детям задаёт обратный масштаб. Translation компенсируется вокруг pivot родителя, чтобы сохранялись размер и положение дочернего якоря. Тест проверяет композицию преобразований. При масштабе меньше 0,1 компенсация не применяется, чтобы не создавать неограниченные обратные значения. Это не гарантия одинакового поведения всех шаблонов Xiaomi; оценка на телефоне ещё нужна.

## Полноэкранные часы и музыка

Logcat реального сценария показывает AppExpandedToBigIsland часов и BigIslandToSmallIsland музыки. Target часов Rect(361,9–806,115), музыки Rect(818,9–924,115). Следовательно, штатный приоритет меняет главный остров; эффект слияния в сохраняющийся музыкальный остров не получен.

В SystemUI найден штатный протокол прерывания: LauncherProxyServiceDelegate.onDynamicAnimInterruptBySystemUI → DynamicIslandAnimInterruptInfo с appSc/elementSc и текущими скоростями → DynamicWindowAnimator и finishDynamicIslandInterruptAnim. Исследованный путь по умолчанию переводит окно в раскрытую карточку (close_to_expanded), а не в уже существующий музыкальный остров. Этот takeover не включён в модуль: не согласованы последовательность состояний, цель и завершение SurfaceControl. Одной подмены Rect недостаточно для корректного поведения. Утверждать абсолютную невозможность через SystemUI без патча Rust по этим данным нельзя, но работающей реализации пока нет.

## Профили, карточка и импульс 0.4.0

Изучены официальные [WWDC23 Animate with springs](https://developer.apple.com/videos/play/wwdc2023/10158/), [SwiftUI Spring](https://developer.apple.com/documentation/swiftui/spring.md) и [CASpringAnimation](https://developer.apple.com/documentation/quartzcore/caspringanimation.md). Используется указанное пользователем преобразование duration/bounce: m=1, k=(2π/d)², c=4π(1-b)/d. Пример Apple d=0,5, b=0,3 даёт k≈157,9 и c≈17,6. Внутренний Config.damping — безразмерный ratio, не коэффициент c. Отрицательный bounce в нашей модели следует указанной линейной формуле; побитовое совпадение со всеми режимами закрытых реализаций Apple не заявляется. Duration не является временем жёсткой остановки.

Spring.configure, retarget и impulse не обнуляют текущее положение/скорость. На экране продолжает работать native Folme, а Kotlin Spring служит аналитической моделью и проверкой. AnimTaskStackRunner сохраняет animData.velocity, если fromSpeed не задан; общий перехват Folme не добавлен.

NativeSpringHooks распознаёт collapse по expandedAlpha>0, целевому alpha=0 и уменьшенным scaleX/Y. Только тогда target получает одинаковый масштаб по осям; alpha и blur получают критически затухающие пружины с response 1,35× и 0,7× основного. Четыре clip-границы используют исходные цели Xiaomi и native spring, а не Bézier. Для них считывается текущая скорость через FolmeStyle.getTarget и IAnimTarget.getVelocity. Небольшая ограниченная доля вертикальной скорости распределяется в неодинаковые импульсы границ; горизонтальная скорость задаёт асимметрию. Это приближение связанного движения native контура, не измеренная передача импульса от окна лаунчера и не точечная вмятина/SDF.

Отдельно прочитан MiuiHome с телефона: RELEASE-8.01.02.9258, versionCode 801029258, APK без DEX, libapp_launcher.so (Rust), libapp.so (Dart AOT). В .gnu_debugdata Rust-библиотеки найдены внутренние символы WindowTransitionAgent/SfAnimAgent. Наличие символа само по себе не подтверждает ABI или пригодность для хука. Обычный Java-хук сворачивания полноэкранного приложения не найден. Лаунчер и его файлы на телефоне не изменялись. Полноэкранное сворачивание по жесту «Домой» остаётся за пределами текущих SystemUI-хуков.

## Преобразование массы, 0.3.1

SpringOperator.getParameters вычисляет decay=2*omega*damping*nativeMass, но FolmeCore.doPhysicsCalculation передаёт этот коэффициент в updateValues без деления на nativeMass. Частота колебаний при этом рассчитывается через omega и damping без массы. Передавать пользовательскую массу и в response, и третьим фактором некорректно: при массе 0,2 экспоненциальное затухание замедлялось в пять раз, при 1,4 усиливалось в 1,4 раза. Теперь оба наших хука используют [damping, 2π*sqrt(mass/stiffness), 1]. Проверка сравнивает вычисление native underdamped-ветки с независимой моделью Spring на массах 0,2–3.

Низкое демпфирование 0,2 само по себе даёт заметный отскок и после исправления. Минимум всех ползунков не означает минимум эффекта: жёсткость и масса частично компенсируются.

## Штатные пружины состояний и переходов, 0.3.0

Новые точные точки: IslandAnimProperties.toAnimState(boolean):AnimState и IslandTransitionExecutor.execute(AnimState,AnimConfig,AnimState,boolean,Function0,Function1,Function1,Function1,Function2,boolean):void. Их сигнатуры, AnimConfig.copy и setSpecial(FloatProperty,AnimSpecialConfig) проверяются по DEX.

Прежний хук задавал пружину только в swipeUpExpandedAnimation. IslandSwipeAnimator.resetSwipe запускает отдельные resetToBig/resetToSmall/resetToExpanded, строящие targetState через toAnimState. Общие переходы используют IslandTransitionExecutor.execute с собственной конфигурацией. Поэтому отправленные цели во время движения пальца не доказывали изменение завершения.

AnimConfig содержит общую ease и индивидуальные AnimSpecialConfig по именам свойств; индивидуальные ease перекрывают общую. NativeSpringHooks оформляет новые native targetState и копию конфигурации execute, задавая новую ease только координатам, clip-границам и scale/translation. Alpha/blur/цветовые ease сохраняются.

AnimConfig.copy выполняет shallow copy special-карты. Каждая изменяемая special-запись создаётся заново; сохраняются delay, flags, fromSpeed, startImmediately, minDuration, tintMode, tag и hasSetSafeValue/minValue/maxValue. Это не изменяет cached-конфигурацию Xiaomi. Callbacks остаются у исходного executor; execute с noAnim=true не подменяется. Глобальные Folme/View методы не перехватываются.

## Метод

JADX CLI 1.5.7, извлечение строк DEX стандартным Python, `aapt2 dump badging` из Android Build Tools 36.0.0, SHA-256. Исходные APK не изменялись. Полная декомпиляция SystemUI и плагина сохранена локально в `analysis/systemui` и `analysis/plugin`; плагин имеет 34 ошибки декомпиляции других методов. Это не означает успешный анализ каждого метода. Используемые ниже небольшие методы декомпилированы; неподтверждённые методы не перехватываются.

## Разделение компонентов

SystemUI содержит интерфейсы `com.android.systemui.plugins.miui.dynamicisland.DynamicIslandContent` и `NotificationDynamicIslandPlugin`. У последнего action `com.android.systemui.action.PLUGIN_MIUI_DYNAMIC_ISLAND`, version 1. Реальная отрисовка находится в `MIUISystemUIPlugin.apk`, а не в основном APK.

### Загрузчик

`com.android.systemui.statusbar.notification.DynamicIslandPluginController`

```text
void onPluginLoaded(com.android.systemui.plugins.Plugin,
                    android.content.Context,
                    com.android.systemui.plugins.PluginLifecycleManager)
```

Доказательство: `DynamicIslandPluginController.java:94` приводит `plugin` к `NotificationDynamicIslandPlugin`, создаёт `DynamicIslandPluginHolder`, вызывает `notificationDynamicIslandPlugin.getDynamicIslandContent()`. Это точка получения classloader реального плагина. Наблюдатель устанавливается синхронно, установка визуальных хуков выполняется в рабочем потоке. С 0.2.2 classloader берётся из переданного plugin Context; проверка SHA-256 удалена по запросу пользователя. Существующие экземпляры после этого перехватываются на следующем вызове метода.

### Фон

`miui.systemui.dynamicisland.DynamicIslandBackgroundView extends FrameLayout` — `classes2.dex` плагина.

```text
void onDraw(android.graphics.Canvas)
int actualLeft, actualTop, actualWidth, actualHeight
float backgroundAlpha
int stokeWidth
Drawable drawable
void setActualLeft(int), setActualTop(int), setActualWidth(int), setActualHeight(int)
void alphaAnimation(float)
```

В `onDraw` штатный drawable получает bounds `(actualLeft-stokeWidth, actualTop-stokeWidth, actualWidth+stokeWidth, actualHeight+stokeWidth)`. Следовательно, несмотря на названия, `actualWidth` и `actualHeight` используются как правая и нижняя координаты. Модуль учитывает эту семантику и величину отступа stroke; оформление самого штатного drawable пока не воспроизводится.

`alphaAnimation(float)` вызывает `FolmeKt.getFolme(this).to(AnimState, AnimConfig)` и обновляет alpha drawable через `scheduleUpdate()`. `miuix.animation` действительно присутствует. Модуль сохраняет штатный источник `backgroundAlpha`.

### Жесты и иерархия

`miui.systemui.dynamicisland.window.DynamicIslandWindowView`

```text
boolean dispatchTouchEvent(android.view.MotionEvent) // строка 3262
void dispatchDraw(android.graphics.Canvas)          // строка 3255, не перехватывается
```

`dispatchTouchEvent` публикует событие в штатный coroutine flow и возвращает `super.dispatchTouchEvent(motionEvent)`. Модуль наблюдает событие и всегда вызывает оригинал один раз. В том же классе (`:1741`) `dynamicIslandContentView.getBackgroundView()` добавляется через `addView(backgroundView)`. Содержимое и фон являются раздельными View.

### Геометрия и состояния

`miui.systemui.dynamicisland.anim.ui.animator.IslandPropertyUpdater` обновляет фон через `setActualWidth((int)(view.getTranslationX()+f2))` и аналогично height; также управляет outline/blur содержимого. Этот контроллер не заменяется.

`miui.systemui.dynamicisland.event.DynamicIslandState` содержит реальные состояния `Init`, `Hidden`, `Empty`, `SmallIsland`, `BigIsland`, `ShowOnceBigIsland`, `Expanded`, `AppExpanded`, `SubAppExpanded`, `MiniWindowExpanded`, `SubMiniWindowExpanded`, `Deleted`.

`DynamicIslandContent.DynamicIslandViewChangedListener` предоставляет `onNormalIslandViewCallback(View, Bundle)`, `onUpdateAnimView(View, View, View)` и callbacks fake-view. Они не используются как неподтверждённые альтернативные хуки.

SystemUI также содержит `DynamicIslandSceneHandler`, `DynamicIslandGestureMonitor`, `DynamicIslandWindowAnimController`, `MiuiIslandMediaControllerImpl`, `StatusBarIslandControllerImpl`; подмена их жизненного цикла в текущей версии отсутствует.

## Что не установлено

Не подтверждены поведение в прошивке, соответствие APK одному OTA, доступность classloader и plugin Context во время запуска на устройстве. Дополнительный APK для найденного фона не нужен: реализация есть в двух предоставленных файлах. Build fingerprint телефона не предоставлен. Заявления о полной замене анимаций всех состояний или готовности Liquid Split & Merge не делаются.

## Сворачивание раскрытой карточки, 0.2.0

Новая точка: `miui.systemui.dynamicisland.anim.ui.animator.IslandSwipeAnimator.swipeUpExpandedAnimation(float): void`, приватный метод, `IslandSwipeAnimator.java:305`.

Доказательство причины фиксированной ширины: метод передаёт `EXPANDED_SCALE_X = 1`, оставляет `CONTAINER_CLIP_START_PROGRESS = coords.getExpandedStart()` и `CONTAINER_CLIP_END_PROGRESS = coords.getExpandedEnd()`. Изменяются нижняя граница, `EXPANDED_SCALE_Y`, вертикальный сдвиг, alpha и `EXPANDED_BLUR`. `onSwipeExpandedToBig` вызывает этот метод только при преобладающем отрицательном вертикальном смещении; горизонтальная ветка отдельная.

Адаптер заменяет только этот метод. Не перехватывает глобальные Folme/AnimState/View API. Он строит native `AnimState`, передаёт его в существующий `folme.to(Object, AnimConfig[])` и сохраняет штатный `DynamicIslandAnimListener(delegate)` с его onBegin/onUpdate/onCancel/onComplete. Исходная анонимная реализация слушателя для этого метода не имеет дополнительных override.

Начальные границы берутся из `IslandCoordinateCalculator.getExpandedStart/End/Top/Bottom`, конечные — из `getBigIslandStart/End/Top/Bottom`. `ExpandedEnd = ExpandedStart + expandedViewWidth`, `ExpandedBottom = ExpandedTop + expandedViewHeight`. Обе оси и положение контейнера изменяются вместе. Содержимое получает согласованные масштабы X/Y и смещения; перед сильным уменьшением затухает и, при включённой настройке, получает native expanded blur. Результат жеста, отмена и финальные переходы владельца состояния не заменяются.

API native-интеграции подтверждены исходниками и DEX: `AnimState.add(FloatProperty,float,long[])`, `FolmeStyle.to(Object,AnimConfig[])`, конструктор `DynamicIslandAnimListener(DynamicIslandAnimationDelegate)`.

Блюр применяется существующим `IslandPropertyUpdater.updateExpanded(props)`: `updateContentBlur(expandedView, props.getExpandedBlur())` вызывается только при `MiBlurCompat.getSUPPORT_BLUR_BY_DEVICE_LEVEL()`. Значение множится на 40 в `updateContentBlur`. Адаптер не отключает проверку поддержки устройства. При выключенной настройке передаётся ноль. Это не блюр всей SystemUI.

Неоднозначное выражение `ratio(int,int)` из декомпиляции не копируется: новый нормированный прогресс определён в собственном `CollapseGeometry` и тестируется отдельно. При невалидных размерах, несовместимых сигнатурах или ошибках адаптер оставляет оригинальное поведение; после трёх ошибок исполнения прекращает подмену. На телефоне этот новый хук не проверен.

## Исправление двойного фона, 0.2.3

## Трассировка private-хука, 0.2.4

Для отслеживания фактических вызовов добавлен наблюдатель `IslandSwipeAnimator.onSwipe(DynamicIslandContentView,DynamicIslandState,DynamicIslandState,float,float):void`.

Цепочка вызывающих методов подтверждена исходниками: `IslandGestureAnimator.onSwipe` → `IslandSwipeAnimator.onSwipe` → `dispatchSwipe` → `onSwipeExpandedToBig(float,float)` → `swipeUpExpandedAnimation(float)`. Для первых четырёх методов вызывается API 102 deoptimize. Это мера против возможного ART inlining, а не установленная по логам причина дефекта. Результат каждого вызова учитывается отдельно.

Официальная семантика: [LibXposed deoptimize](https://libxposed.github.io/api/io/github/libxposed/api/XposedInterface.html#deoptimize(java.lang.reflect.Executable)).

Прежний хук DynamicIslandBackgroundView.onDraw полностью удалён. Удалены также LiquidRenderer и IslandMotion. Xiaomi имеет одновременно отдельный фон и фон/outline контейнера содержимого: IslandPropertyUpdater.updateContainer меняет drawable, outline и actual-границы. Несогласованная собственная отрисовка могла давать второй контур, поэтому больше не используется.

Остались три точки: загрузчик плагина, наблюдение dispatchTouchEvent для чтения настроек и native swipeUpExpandedAnimation. Модуль не рисует остров и не добавляет View/Window. Свойства AnimState поступают в штатный Folme, который обновляет исходную иерархию Xiaomi.

AnimConfig.setEase(int,float[]) найден в плагине. FolmeEase/EaseManager определяют -2 как spring / SPRING_PHY; FolmeCore использует SpringOperator. SpringOperator.getParameters трактует факторы как damping ratio, response period и mass: omega=2π/response, k=omega²*m. Поэтому response=2π*sqrt(mass/stiffness). Тест восстановления жёсткости проверяет только преобразование response. Он не обнаруживал описанную выше ошибку native затухания; с 0.3.1 добавлен отдельный регрессионный тест.

Визуальное устранение двойного контура и поведение native пружины на телефоне после этого изменения ещё не подтверждены.
