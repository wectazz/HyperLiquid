# Совместимость

Цель: только HyperOS 4. Android API 37 выбран по манифесту SystemUI, а не предположению о номере HyperOS.

| APK | SHA-256 |
| --- | --- |
| `MiuiSystemUI.apk` | `3ce5d355370b661da1b040e5316b12ed244d5ea0b71bf6ac5cd343e63d12191c` |
| `MIUISystemUIPlugin.apk` | `f51c9be69a2d2898d1c42fe1fc2f9374cd20178b1261cb9f7a3faf3dba86955c` |

| Компонент | Пакет | versionName | versionCode | min / target SDK |
| --- | --- | --- | --- | --- |
| SystemUI | com.android.systemui | 17.03.260226.r | 202602260 | 37 / 37 |
| Plugin | miui.systemui.plugin | 18.3.2.91.0 | 183029100 | 34 / 36 |

Это список статически исследованных файлов, **не список протестированных прошивок**. Разные target SDK сами по себе не доказывают несовместимость или принадлежность одному OTA. 10 декабря 2026 через ADB подтверждена прошивка OS4.0.1.0.XNLCNXM на duchamp, API 37. Хеш установленного SystemUI отличается от присланного, плагин совпадает. Отдельная проверка свойства HyperOS пока отсутствует.

С 0.2.2 блокировка по хешам обоих APK удалена по явному запросу пользователя. Хеши выше — справочная информация об исследованных файлах. Поиск классов и точных сигнатур сохраняется; отсутствие класса/метода приводит к отказу соответствующего хука. Изменения поведения метода с прежней сигнатурой статически не исключаются. Структурный/DexKit поиск пока не реализован. Ни HyperOS 3, ни другие прошивки, ни обновления 2027 года не заявлены как поддерживаемые.

Нужен LSPosed с Modern LibXposed API 102. Пользователь подтвердил LSPosed API 102 (7954). На duchamp подтверждено исполнение хуков 0.2.4 и 0.3.0; это не подтверждает качество всех переходов. В 0.3.0 пользователь сообщил о чрезмерной раскачке на минимуме и слабом отличии большинства пресетов от стока. Собственных JNI-библиотек нет.

В 0.2.0 добавлен профиль `IslandSwipeAnimator.swipeUpExpandedAnimation(float)` из той же проверенной пары APK. Его регистрация отдельно отражается в диагностическом отчёте. Эффект относится к штатной ветке Expanded → BigIsland при свайпе вверх. Блюр зависит от флага поддержки MiBlurCompat на устройстве; принудительного обхода проверки или системного blur нет.

С 0.3.0 добавлены точные хуки IslandAnimProperties.toAnimState и IslandTransitionExecutor.execute для геометрии штатных состояний и переходов. В 0.3.1 исправлено преобразование массы в native пружину; пользователь подтвердил заметную разницу скорости Snappy и Silky после повторного выбора. Все переходы и пресеты пока не проверены.

## 0.4.0

Новые native методы: AnimState.getFloat(FloatProperty), FolmeStyle.getTarget(), IAnimTarget.getVelocity(FloatProperty); сигнатуры проверяются по DEX. UI и конфигурация мигрируют на duration/bounce, прежние численные настройки сохраняются в пределах новых диапазонов. Эффект карточки зависит от попадания в native collapse-ветку и аппаратной поддержки MiBlurCompat. Произвольная локальная деформация и полноэкранная анимация MiuiHome не поддерживаются этой сборкой. Отдельный root-модуль пользователь не выбрал; формат остаётся APK/Modern LibXposed.

## 0.4.5

Новые точные точки плагина: calculateBigIslandY, getExpandedViewY, DynamicIslandContentView.setAlpha(float), ExpandedStateHandler.setCurrent(DynamicIslandContentView), IslandPropertyUpdater.updateBigIsland/updateSmallIsland/updateExpanded. Контур, native Drawable и outline продолжает рисовать Xiaomi. Компенсация прямых дочерних View и перенос Y требуют проверки каждого шаблона; 0.4.1/0.4.3/0.4.4 были отклонены пользователем из-за регрессий, оценка 0.4.5 ожидается. Формат APK/Modern LibXposed сохраняется; takeover окна из Rust-лаунчера не реализован.

## Откат 0.4.6

Точки calculateBigIslandY/getExpandedViewY/setAlpha/ExpandedStateHandler удалены из модуля вместе с экспериментом высоты. Высота, соседи и background вновь управляются Xiaomi. ForegroundHooks использует точные updateBigIsland/updateSmallIsland/updateExpanded; внешний вид содержимого по-прежнему требует проверки шаблонов.

## 0.4.7

ForegroundHooks и компенсация дочерних View удалены. BackgroundSyncHooks использует точный IslandPropertyUpdater.updateContainer(IslandAnimProperties), getBackgroundView и set/getActualLeft/Top/Width/Height. Native методы и упаковка проверены по DEX. Визуальный результат требует проверки на телефоне; высота карточки остаётся штатной.

## 0.4.9

Добавлена ограниченная upward-свайпом привязка native корней expanded/big/small через существующий updateExpanded. Используются getExpandedView/getBigIslandView/getSmallIslandView и isAnimating. На duchamp пользователь подтвердил исправление свайпа сразу открытого таймера. Масштабированные/вращающиеся промежуточные родители отступают к native; все другие шаблоны и полноэкранный переход лаунчера не считаются проверенными.
