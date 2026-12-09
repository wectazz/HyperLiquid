# Интерфейс HyperLiquid

## Библиотека

Compose Miuix 0.9.5-rc05. Версии miuix-ui, miuix-preference, miuix-glass и miuix-icons-symbol закреплены вместе. Стеклянные материалы приходят через miuix-material — зависимость miuix-glass.

## Используемые компоненты

| Элемент приложения | Реальный API Miuix |
| --- | --- |
| Верхняя панель со сворачиваемым заголовком | GlassTopAppBar |
| Кнопка диагностики в верхней панели | GlassIconButton |
| Плавающая нижняя навигация | GlassNavigationBar / GlassNavigationItem |
| Панели групп настроек | Modifier.glassPanel, GlassShape, GlassMaterials; stroke = null |
| Пресеты и выбор темы | GlassDropdownPreference |
| Диагностика и подтверждение сброса | GlassDialog |
| Действия диалогов | GlassDialogButton: Primary для экспорта, Normal для закрытия, Destructive для сброса |
| Переключатели и ползунки | SwitchPreference / SliderPreference |
| Строки действий и информации | ArrowPreference / BasicComponent |
| Заголовки групп и текст | SmallTitle / Text |
| Иконки | MiuixIcons.Symbol, toImageVector |

В выбранной версии нет подтверждённых API `MiuixIcons.Glass` и `GlassSegmentedTabRow` из присланной таблицы: документация указывает `MiuixIcons.Symbol` и `GlassTabRow`. Имена `GlassPanel` / `GlassSurface` в этой таблице соответствуют функциям-модификаторам `glassPanel` / `glassSurface`, а не обязательным одноимённым Composable. Не добавляем выдуманные классы. Неиспользуемые тулбары, FAB и вкладки не вставляем в экраны без назначения.

## Отрисовка

Отдельный backdrop содержит только непрозрачный фон страницы для Glass-панелей. Второй записывает содержимое списка для верхнего бара, навигации и всплывающих окон. Панели не записывают сами себя в источник собственного размытия. Материал панели выбирается по активной теме приложения.

Предпросмотр полностью удалён по просьбе пользователя: нет View, AndroidView, обработчиков касаний и пункта предпросмотра в приложении. В SystemUI работает только native адаптер; самостоятельный Canvas-рендерер также удалён.

Начиная с 0.1.3 обводки панелей настроек, диалогов и верхней кнопки диагностики отключены. Между кнопками диалогов — 12 dp. Верхняя кнопка использует Symbol.Info вместо часов Symbol.Activity.

Заголовки SmallTitle имеют горизонтальный отступ 16 dp вместо стандартных 28 dp, чтобы совпадать с текстом строк внутри панелей.

## Проверки

В разделе «Жесты» доступны выключатели сужения раскрытой карточки и блюра содержимого. Оба относятся к адаптеру Expanded → BigIsland; аппаратную поддержку блюра определяет Xiaomi.

В «Настройки → Управление» добавлена кнопка перезапуска SystemUI. Подтверждение — GlassDialog с основной синей GlassDialogButton. Команда root выполняется вне UI-потока, на время ожидания повторное нажатие недоступно. Статус-бар и системная навигация временно исчезают. Действие не меняет настройки модуля и не вызывается автоматически.

Эмулятор не запускать. Собрать APK, проверить Lint, отдать пользователю для оценки на телефоне. Не выдавать сборку за подтверждение визуальной корректности.

## Источники

- [Glass Surfaces](https://compose-miuix-ui.github.io/miuix/guide/glass)
- [GlassDialog](https://compose-miuix-ui.github.io/miuix/components/glass/glassdialog)
- [GlassDropdownPreference](https://compose-miuix-ui.github.io/miuix/components/glass/glassdropdownpreference)
- [Icon System](https://compose-miuix-ui.github.io/miuix/guide/icons)
- [Референсы тёмной темы](https://github.com/compose-miuix-ui/miuix/tree/main/assets/dark)

## Параметры после удаления собственного фона

С 0.2.3 «Физика» управляет пружиной Folme именно native свайпа вверх. В «Жесты» остаются сужение, native blur и чувствительность. «Жидкость» показывает статус ещё не реализованного native split/merge. Переключатели декоративного хвоста, перемычки, блика и отдельной инерции удалены, а не оставлены без действия.
