# Анализ предоставленных APK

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

Доказательство: `DynamicIslandPluginController.java:94` приводит `plugin` к `NotificationDynamicIslandPlugin`, создаёт `DynamicIslandPluginHolder`, вызывает `notificationDynamicIslandPlugin.getDynamicIslandContent()`. Это точка получения classloader реального плагина. Наблюдатель устанавливается синхронно, тяжёлая проверка SHA-256 и установка визуальных хуков выполняются в рабочем потоке. Существующие экземпляры после этого перехватываются на следующем вызове метода.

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
