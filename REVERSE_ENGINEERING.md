# Анализ предоставленных APK

## 0.6.39: сборочная инфраструктура

Новая иконка и workflow не меняют хуки/сигнатуры, native геометрию, анимации или протокол SystemUI. Runtime APK hash gates не добавлены. Release non-minified, Modern API остаётся compileOnly. Production signing настраивается через environment; ключей в исходниках нет. Подробности — docs/RELEASING.md.

13 декабря: пользователь решил оставить 0.6.38 без дальнейшего изменения разделения («оставляй»). Оставшееся замечание не объявлено исправленным; версия APK не менялась.

## Коррекция темпа перемычки — 0.6.38

Пользователь не увидел соединение при manual merge 0.6.37 и просил раньше; разрешение joined сдвинуто на age≥12 мс и gap≤min(mergeThreshold+0,08,length). Это не меняет момент native hide и не добавляет forced bridge через весь исходный зазор.

По запросу ускорено именно SDF-движение: NECK_RESPONSE=0,18 и tipRetraction base response=0,14. Прежняя constant-speed connected ширина, инверсия actual endpoints, target внутрь и отсутствие двойного pressure fade сохранены. Native capsule springs и geometry timing не изменены. В свежем PID24122 видны естественные liquid complete, neck velocity около −185 px/s; пользователь всё ещё отметил разделение, уточнение участка ожидается.

## Позднее сближение и конечное втягивание — 0.6.37

Свежий PID22513 показал remaining 0,3798→0,0779→0,0135→0,00214→0,000328→0,0000489; до нуля spring приближалась асимптотически. Пользователь просил быстрее закончить этот остаток, сохранив втягивание, и немного отложить merge.

Manual begin больше не устанавливает joined=true. Joined разрешён при age≥25 мс и gap≤mergeThreshold; только после этого включается также overlapSmoothing. Дальше работает обычная formation pressure spring без специального ускорения или mergeFormation. Это geometric proximity gate, а не мгновенная готовая перемычка через весь idle gap.

После pinch-off target tipRetraction остаётся 0 до remaining<0,2; затем становится -0,08 и удерживается до следующего begin. Retarget не сбрасывает velocity. detachedSmoothing ограничивает наружный reach нулём: ниже контура движение продолжается внутрь native fill и ничего наружного не отсекается. Connected linear governor, фиксированный tempo и прежний underlap не изменены.

## Фактическая длина кончиков вместо pressure fade — 0.6.36

Пользователь отклонил merge-эксперимент 0.6.35 и попросил откатить его; отдельная mergeFormation удалена, pressure response снова (0,035+0,015·viscosity)/sqrt(tension). Более широкий зазор и учёт времени от commit сохранены.

В логе PID21239 есть uninterrupted split 02:19:10.648→02:19:11.785 без нового press до 02:19:17.580: scene завершилась по residual, не была обрезана касанием. В другом подробно записанном split 02:18:51.157→51.223 k упало 67,07→11,26 за 66 мс. Это численное свидетельство быстрого pressure fade; соответствие конкретному воспринимаемому кадру остаётся визуальной проверкой.

После pinch-off теперь отдельная критически затухающая tipRetraction (response 0,20·(0,8+0,3·viscosity)/sqrt(tension)) задаёт remaining 1→0. SDF нулевые facing endpoints обеих самостоятельных фигур вычисляются в текущей средней горизонтали; желаемые точки кончиков лежат на remaining/2 длины зазора. Для каждой точки требуемое k=da+db+2sqrt(da·db), итог — меньший из двух k с cap ниже текущего saddle. Так контролируется видимая геометрия, а не её нелинейный косвенный параметр. x/v spring сохраняются при retarget.

Повторное умножение detached k на handoff удалено; handoff возвращает только деформацию тела. remaining≤0,0001 завершает влияние k, когда фактический кончик уже ниже субпиксельной величины. Native fill handoff всё ещё ждёт малого residual и скорости. При обратном движении зазора cap запрещает повторную шейку. Connected width governor/NECK_RESPONSE=0,26 и native капсулы не заменены новым overlay.

## Уточнение по короткой записи — 0.6.35

Screenrecorder-2026-12-13-02-13-43-973 просмотрен целиком; декодирован 81 исходный кадр, timestamps 0–1,306 с, контейнер 1,323 с. source_fps=90000 из metadata не принят за реальную частоту. Вторая половина показывает выход правой и соединение перед разрывом; пользователь отдельно уточнил: merge появляется резко, split должен быстрее разрываться и плавно втягиваться.

В 0.6.34 pressure response ~0,011 с позволял уже первому кадру получить большую толщину. В 0.6.35 добавлена отдельная normalised mergeFormation spring (durationBounce(0,12;0)); её x ограничивает фактическую ширину через forNeckWidth, пока между телами положительный зазор. Она продвигается аналитически с реальным dt и сохраняет x/v при retarget. При геометрическом перекрытии native тел остаётся прежняя плавная overlap-геометрия. Под пальцем этот процесс не запускается.

Production NECK_RESPONSE теперь 0,26 с, независимо от пользовательских duration. После линейного прохода нуля signed pressure continuation использует k(0)·exp(12·w/minHeight), вместо exp(24·w/minHeight). Ускоряется именно connected-этап, а отделённые кончики получают более мягкий хвост; finished по-прежнему требует малого contour residual и установившегося handoff, не жёсткого таймера.

## Раннее соединение и непрерывный конец — 0.6.34

В begin новой LiquidPair lastTime оставался NaN, поэтому первый sample терял реальное время между commit и dispatchDraw: dt=0. Теперь lastTime устанавливается при begin и физическое время учитывается с первого кадра. Только manual merge использует formation response (0,010 + 0,002·viscosity)/sqrt(tension), остальное formation-поведение не ускорено. Короткая analytically solved spring не заменена интерполятором; касание по-прежнему запрещает scene draw.

В split rawK рассчитывался через forNeckWidth(max(0, signedWidth)). После пересечения нуля это фиксировало rawK на saddle, а ограничение saddle·0,999 и handoff со стартовой нулевой скоростью оставляли почти соединённые кончики в начале возврата. Теперь signedWidth продолжает прежнюю линейную траекторию. Для отрицательного w применяется k(w)=k(0)·exp(24·w/minHeight), непрерывное продолжение ниже топологического порога. Existing cap после разрыва по-прежнему запрещает повторное соединение; handoff оставлен для деформации и полного возврата штатного фона. Это явный constant-speed governor пользователя с геометрическим продолжением, не утверждение о модели Apple.

Native space теперь original +4 dp вместо +2 dp. Изменяется тот же native field, без отдельного translation только картинки; layout, цели Folme и hit regions используют общий зазор.

## Три действия и пропущенное слияние — 0.6.33

После установки пользователь подтвердил обе проверки. В новом PID14293 все 15 просмотренных hide-secondary получили merge target и scene begin; пять compact commit сняли блокировку card settling. Это подтверждение конкретного исправления, а не всей native очереди 3+.

Запись Screenrecorder-2026-12-13-01-54-35-855 просмотрена целиком. Верхняя область разобрана с шагом 1/15 с; окна 10,80–11,60, 16,55–17,35 и 31,25–32,05 с дополнительно проверены с шагом 1/60 с. Видны таймер, секундомер и музыка, при этом одновременно показаны основная и одна правая.

В журнале PID8040 в 01:54:47.276 hide-secondary получает native merge target и absorption, но scene begin отсутствует. Это соответствует оставшейся блокировке settling предыдущей карточки. В 01:55:07.929 hide-secondary не получает даже merge target: otherPrimary(package) отвергает основную того же приложения «Часы». Наличие третьего Hidden root также обнаружило хрупкое условие candidates.size==2; отдельного счётчика кандидатов старая версия не имела, поэтому это подтверждено кодом, а не измеренным runtime count.

Для compact merge теперь используется primary по отличающемуся content View. Явный compact commit после проверки штатного Expanded-handler прекращает ожидание предыдущего card tail, не запускает эффект под пальцем и не меняет обычный card-return. Scene members выбираются из committed before/after topology и outgoing merging identity, сохраняются на сцену и ограничивают scoped suppression двумя участниками. Остальные native roots продолжают штатную отрисовку. Package-фильтр fullscreen-протокола не изменён.

## Выход Small под основной — 0.6.32

Пользователь подтвердил непрерывное смещение карточки и hide-all в 0.6.30. Позднее появление затрагивало также explicit restore/fullscreen, поэтому в 0.6.31 весь CapsuleReveal/его callback-path удалён. Native container alpha больше не умножается на дополнительную reveal spring. Пользователь отметил нормальную скорость, но перекрытие основной.

Одна только перестановка Z недостаточна при active SDF: общий силуэт рисуется до детей, а штатная заливка основной подавлена. Поэтому Small имеет Z=Main.z−1 и owned RuntimeShader RenderEffect на исходном BackgroundView. Shader переводит p из координат render node в window-space через текущую 2×2 matrix/offset и считает signed distance до скруглённого Main rect. content.eval(p) умножается на smoothstep(-0,7;0,7;distance): внутри основной Small скрыта, снаружи сохраняется без alpha-задержки. Маска движется вместе с actual Main, включая pulse, и не сдвигает содержимое отдельно от контура.

Эффект включён только при пересечении valid AABB (BridgeGeometry.overlaps) и отключён для ordinary card-cycle/expanded/landscape/tablet/config off. При неизменных uniforms RenderEffect не пересоздаётся. После выхода mask снимается; прежний Z возвращается, только если native переход ещё не изменил forced Z. Ошибка shader приводит к cleanup и штатному поведению, после трёх ошибок повторов нет. Поддержанный native BackgroundView не использует RenderEffect сам; объект маски не переносится на другие View.

Проверены сигнатуры setRenderEffect/createRuntimeShaderEffect в android-37.2 SDK и исходный BackgroundView. Журнал LSPosed оказался ротирован после 4 MiB: актуальный modules_2026-12-12T21:18:29.864747.log содержит PID32698, прежний файл оставлен как исторический. В актуальном журнале есть restore/hide-all, ошибок компиляции маски в просмотренном PID-фрагменте нет. Пользователь подтвердил итоговый underlap.

## Card return без повторного входа — 0.6.30

Видео 20-51-58-255.mp4 просмотрено целиком через Video Understanding; дополнительно изучен верхний срез 1,15–1,70 с с шагом 1/30 с. Обрезанную обложку в Small при ≈1,3 с пользователь подтвердил как проблему. Затем целиком просмотрено видео 20-59-53-506.mp4: после hide видна карточка таймера, а при возврате около 3 с обложка заходит на цифры и Small повторно выходит наружу.

Ранее cardBlocks/ordinaryCardCycles снимались сразу при исчезновении Expanded. Frozen visibleTopologies ещё содержал одну компактную активность; native 1→2 во время возврата запускал лишний custom Arrival/bridge. Теперь обычный цикл сохраняется до !hasExpanded && ни один живой Big/Small delegate не isAnimating. Пока он активен, visible baseline обновляется каждый кадр и extra scene не запускается. Hidden/deleted roots не удерживают ожидание. Fullscreen AppExpanded — отдельный сценарий, его side-arrival не отключён.

В 0.6.28 whole-cover reveal убрал вертикальный clip основной: alpha вводился после выхода круга. В 0.6.29 ожидалось также bigTemplate.alpha<0,02 и smallTemplate.alpha>0,02; пользователь описал исчезновение. По последнему запросу 0.6.30 during cardReturn обходит reveal, сохраняет delegate.containerAlpha и native Big→Small motion. Plain-Small режим привязан к этой entry и не сбрасывается на окончании card-cycle; иначе после settled снова возникало бы позднее затемнение. Cleanup проверяется и в setState, и при draw других ролей, чтобы cached Small reveal не переживал Big.

Layout sync пропускается во время ordinary card-cycle; после него original bigIslandChangedAnimation вызывается только при несовпадении actual edges или Big content width с getBigIslandRect(null). Это избегает лишнего перезапуска уже правильного native перехода.

Новый main-left hide-all выполняется только при отсутствии Small и наличии Hidden. Big.current=null, Hidden.handleReplacedState(primary,true), remembered=user-hidden primary, state queue stop. Primary не помечается merging: Small-only override getHiddenAnimState не превращает её в круг. Default-camera restore допускает SwipeRight (и прежний SwipeLeft), возвращая saved primary в Big, оставляя прежнюю вторичную в Hidden.

## Layout и ложная rim-шейка 0.6.27

Журнал PID9456 показывает равномерное падение измеренной толщины 29,85→23,69→17,16→10,68→4,21 px при постоянной скорости ≈−98,10 px/s. Поэтому повторное изменение governor само по себе не отвечало на визуальную претензию. Shader применял AA/rim к ненормализованному implicit union-field и расширял coverage до +rim/2. У седловой точки малый градиент позволял положительному rim-offset визуально соединять уже разделённый нулевой контур.

Теперь AGSL локально оценивает градиент через центральные разности с шагом ±0,5 px у |d|<4 и использует d/max(|grad|,0,001). Coverage привязан к d=0, rim находится внутри [-rim,0]. Цвет/ширина берутся из native стиля. CPU fallback нормализует тот же field и clip-ит stroke внутрь Path (strokeWidth=2·nativeWidth), сохраняя физическую границу разделения.

При ручной смене Small ранее keepPrimary пропускал Big→Big, однако native content layout нуждался в обновлении hasSmallIsland. Обводка могла уже следовать новому clip, а layout обложки — прежнему варианту. В window dispatch отслеживается (primary identity, Small present); при смене coalesced post вызывает original bigIslandChangedAnimation, включающий updateBigIslandLayout и правильные native geometry targets. Не создаётся новый background/overlay, не компенсируются отдельные дети. Callback откладывается до завершения fullscreen handoff/отпускания, отменяется для expanded/landscape/tablet/config off.

В журнале PID19057 зафиксирован timer: before [414,9,806,115], native target [361,9,806,115], contentWidth=392 до layout animation; затем обратный target [414,9,806,115] при contentWidth=445. Music: before [440,9,778,115], target [413,9,754,115], contentWidth=335. Это подтверждает различающиеся варианты native layout и необходимость их синхронизации, а не произвольного расширения фона слева.

Rubber получает дополнительный positiveLimit=min(12% ширины, gap−4dp). При отсутствии соседнего Small предел прежний. Это сохраняет соседний root на месте и не превращает idle-жест под пальцем в контакт/перемычку. Пользователь подтвердил все три исправления.

## Signed rubber и constant-speed neck 0.6.26

IslandStretch раньше выбирал edge один раз по первому fx и передавал в spring abs(fx). Поэтому даже краткий начальный MOVE в противоположную сторону фиксировал неверный pivot на весь жест. Теперь IslandRubber ретаргетит sign(dx)·rubber(abs(dx),0,12·width), IslandStretch использует знак текущего x. При нулевом переходе scale возвращается к baseline, что позволяет сменить pivot без конечного скачка. Release запоминает текущую опорную сторону; отрицательная фаза возвращающей пружины даёт сжатие, а не расширение противоположного края.

На скриншоте показана ещё соединённая шейка, которую пользователь описал как сохраняющуюся почти полсекунды. Прежний critical-spring governor имел меняющуюся скорость и retarget цели при колебаниях native gap. Теперь width вычисляется аналитически из начала формирования: w=w0+v·(time−start), v=−w0/connectedDuration. Это точное равномерное движение, без Euler/Bézier. Inverse forNeckWidth каждый кадр подбирает k к фактической текущей геометрии, поэтому контролируется настоящая толщина, а не один pressure-параметр. begin при продолжающемся соединённом split не сбрасывает clock/velocity. После pinch-off прежние tip/handoff springs сохранены. Этот governor — явное исключение для постоянного сужения, остальные физические пружины не заменены.

## Default-camera и опасный native fallback 0.6.25

В журнале PID2304 на 20:08:17 есть manual hide, на 20:08:18 — restore; после второго hide 20:08:19 в 20:08:21 выполняется ветка default-camera с primary==null. Значит, на этом этапе основная ячейка уже пуста. Исключений в рассмотренном фрагменте нет; это не доказывает конкретные touch-флаги, поэтому они добавлены в журнал.

В исходниках TouchInteractor отдельно вычисляет downInDefault и downInBigIsland/downInSmallIsland. Touch.primary теперь нормализуется pure policy: !small && (big || defaultArea). Эту цель используют preview, reset и commit. До исправления default=true при big=small=false давал NATIVE в commit и запускал общий native SwipeEventCoordinator. При пустой основной остаётся прежний специальный возврат из camera area. Диагностика пишет принятое решение и состояния, без содержимого уведомлений.

Новый журнал PID5927 подтвердил сам default-only случай: два restore с big=false/small=false/default=true прошли через исправленную policy. В выборке 13 скрытий и 13 восстановлений без NATIVE decision; визуальная обратная связь ещё ожидается.

## Исправление main-right 0.6.24

SecondarySwipePolicy больше не имеет HIDE_PRIMARY; соответствующая ветка с clear Big/Small и продвижением удалена. Оба направления основной выбирают RESTORE при Hidden и свободном Small, иначе STRETCH. Они используют прежний единый restore-путь через Hidden list и Small handler; Big остаётся на месте. Preview использует ту же policy, поэтому основной вправо не запускает native скрытие. Подсказка UI уточняет отличие от принятого ранее скриншота.

## Направленные compact-жесты 0.6.23

Touch-context берётся из известных downInBigIsland/downInSmallIsland/downInDefault и ограничен вызовом DynamicIslandTouchInteractor.onTouchEvent. В SwipeEventCoordinator.handleSwipe горизонтальные compact previews больше не отправляются всем native handlers сразу: это меняло общую очередь, хотя пользователь трогал конкретную капсулу. Направление физического движения и touched slot определяют shared policy. На release handleAppEvent вызывает original Hidden/Small handlers, а продвижение Small→Big использует точный setCurrent/addState, обходя auto-arrival-routing.

Скрытая выбирается сначала из remembered user-hidden, затем из настоящих Hidden в hiddenList; Empty не берётся. Основная вправо: clear Big/Small current, Hidden.handleReplacedState(primary,true), promote secondary через Big setCurrent/addState. Правая влево сохраняет прежний custom merge. Основная влево восстанавливает только при свободном правом слоте; правая вправо меняет себя на Hidden-activity, сохраняя старую правую в Hidden. Повторный Big→Big при keepPrimary не отправляется. Если последняя основная скрыта, default-camera left возвращает сохранённую активность в Big.

getHiddenAnimState manual-merge override теперь ограничен isMerging: скрытая основная не превращается в малый круг только из-за общего userHidden-флага. Правила перемычки/fixed tempo не изменены.

IslandRubber использует exact Spring: follow duration 0,20/bounce 0, release 0,28/0,18, target=rubber(abs(dx),0,12·width). При retarget не сбрасываются x/v. IslandStretch меняет scaleX исходного background-root с pivot на противоположном крае; контур, текст и иконки двигаются единым блоком. Это не inverse-компенсация детей, не новый фон и не системный overlay. Callback проверяет состояние/attached/config, восстанавливает scale/pivot и удаляет себя при завершении. ACTION_CANCEL не коммитит новый compact swap/hide.

## Появление до fade 0.6.22

sideArrivalAdvance теперь clamped в 0–2 и в Config, и в motion; UI использует тот же диапазон. Формулы прежние: alphaThreshold=0,10+0,75·a, scaleLimit=1,10+1,50·a. При a>1,2 alphaThreshold>1, поэтому arrival может начаться до fade; scale-барьер продолжает действовать (4,1·targetScale на максимуме). Spring/fade-параметры и ветка первого острова сохранены. Значения 0–1 не мигрируют и ведут себя как раньше.

## Настройка sideArrivalAdvance 0.6.21

Float sideArrivalAdvance хранится вместе с остальными prefs, передаётся существующим SettingsProvider и читается Config.from с finite/clamp 0–1 (fallback 0,60). Применение профиля пишет default; общий custom snapshot уже сохраняет Float-значения. ContentObserver обновляет Config, следующий Scene фиксирует параметр на весь свой полёт.

Для occupied-target при a=sideArrivalAdvance alphaThreshold=0,10+0,75·a, scaleLimit=1,10+1,50·a. При a=0,60 получаются 0,55 и 2,0 — прежнее поведение. Оба ограничения меняются монотонно, чтобы scale не блокировал alpha. Первый остров игнорирует параметр. Frame, blur, spring geometry и fade не зависят от него.

## Ограничение масштаба arrival 0.6.20

Поднятие alpha-порога с 0,30 до 0,55 само по себе не сдвигало readyForArrival в тестовом полёте: scale<=1,35·targetScale оставался последним барьером. Для occupied-target он поднят до 2·targetScale; первый target сохраняет 1,35. Регрессионный тест теперь требует первого ready при alpha 0,30–0,55 на 60/120 Гц. x/y/scale springs и fade не изменены, сдвинут только native compact handoff.

## Сдвиг side arrival 0.6.19

readyForArrival различает уже занятую основную (waitForPosition=false) и первое появление. Для занятого target порог alpha повышен с 0,15 до 0,30, scale<=targetScale*1,35 оставлен. Это запускает штатный close_app_end/native compact раньше внутри того же fade, не меняя аналитические x/y/scale, blur или время начала fade. Первый остров использует прежние 0,15. Delegate containerAlpha может отсутствовать до инициализации content; reader проверяет null и использует view.alpha.

## Порядок arrival и маски 0.6.18

В dispatchDraw 0.6.17 beforeDraw/occlusion исполнялся до обнаружения второй видимой compact-капсулы. Затем Arrival устанавливал root.translationX внутрь основной. В первом кадре использовалась маска от старого положения, а в следующем — уже от нового. Дополнительный nativeAlpha*visibleFraction менял alpha целого content-view, включая его штатную заливку; при переходе между scoped SDF и native фоном это могло дать прозрачность. Теперь occlusion расположен после инициализации/шага Arrival. Для Small emergence оставлен spatial clip и native containerAlpha, bodyAlpha всегда читает delegate containerAlpha.

0.6.17 также принудительно подняла positional damping до critical и ожидала область ±25% targetWidth/Height как до fade, так и при readyForArrival. На реальном журнале второй compact подготавливается лишь через ≈0,54 с. 0.6.18 возвращает выбранные параметры cx/cy/scale. Pending.existingPrimary отключает позиционный барьер для занятой основной; при первом острове барьер остаётся только до начала fade, затем готовность не теряется при отскоке центра. Входящие скорости сохраняются.

## Видимость merge и посадка первого острова 0.6.17

LiquidPair может переиспользоваться до завершения предыдущего split. begin сохраняет x/velocity handoff и ретаргетит его в 1; при недавнем split фактический вес остаётся близким к нулю. Пока он восстанавливается, Small уже входит внутрь Big, поэтому новый connectMerge визуально почти не заметен. У активного ручного merge до retiring visibility-weight равен 1; union/neck/tip/radius-пружины не сбрасываются. В остальных состояниях остаётся штатное сглаженное handoff-завершение.

WindowReturnMotion ранее запускал alpha по progress масштаба, а readyForArrival проверял alpha и scale без позиции. Центр мог ещё двигаться, в то время как SystemUI уже показывал native капсулу. Теперь обе проверки учитывают target-center область ±25% targetWidth/Height. Для центрирования используется damping не ниже 2·sqrt(k·m), масштаб получает исходные параметры bounce. Это аналитическая модель, без Bézier/Euler и без сброса входящих vx/vy/scaleVelocity.

Pending запоминает, существовала ли другая основная до arm. Landing-impact отправляется только ей. schedule игнорирует изменения, где и baseline, и current содержат менее двух компактных корней: один новый Big сам по себе не должен запускать liquid pair и лишний scale-pulse. Высота раскрытой карточки остаётся штатной, отменённый перенос к камере не возвращён.

## Основная не скрывается свайпом влево, 0.6.16

В прежнем адаптере основной SwipeLeft перехватывался только при отсутствии Hidden в списке. После ручного hide музыки условие становилось ложным и выполнялись native Big/Hidden preview и handleAppEvent, меняющие/скрывающие основную. На записи видны пустые тела и исчезновение всей группы. По явному ответу пользователя условие hiddenList удалено в обоих местах: preview основной влево подавлен; release вызывает только NativeIslandSlots.impact. Свайп вправо для возврата скрытой вторичной сохранён.

Единая заливка ручного merge берётся из более широкой native фигуры основной для обеих частей SDF. Контур по-прежнему один, native fills подавляются лишь внутри draw-scope и восстанавливаются. Настройки и содержимое активностей не заменяются.

## Двусторонняя видимость 0.6.15

В 0.6.14 clipBounds возвращался к исходному при Hidden → Small, тогда как actual-круг ещё был внутри основного. Поэтому на записи восстановления обложка оказывалась поверх 00:13. Для Small введён проход перед dispatchDraw после вычисления spring translation: clip по основному краю и content alpha × видимая доля. При полном выходе восстанавливаются исходный clip и native alpha. Для ручного Hidden применяется тот же геометрический коэффициент; завершение containment сохранено.

Shader/SDF должен видеть фон вторичного даже при скрытой обложке. Поэтому bodyAlpha читает native containerAlpha для маскируемого/входящего содержимого; topology и appearance также используют эту величину. Меняется только видимость, не положение/scale дочернего содержимого. После отключения эффекта или выхода из Small сохранённый clip восстанавливается. Координаты обеих фигур теперь переводятся root.matrix → root.left/top + window screen position; прежний getLocationOnScreen(root) повторно учитывал pivot-сдвиг пружины.

Inverse solve сглаживания возвращает 0, если желаемое сечение уже внутри пересёкшихся фигур. Для connectMerge добавлен ограниченный пространственный вклад k=0,25·min(height)·sin(π·depth), где depth — нормированное горизонтальное пересечение; вне (0,1) вклад равен нулю. Он следует реальной spring-геометрии, не заменяет движение временным Bézier. Автоматический merge, split и постоянный темп шейки не менялись.

## Геометрическое поглощение 0.6.14

Последнее сообщение пользователя о наложении подтверждает, что исправленный private-вызов 0.6.13 даёт движение, но прежнее завершение по обёртке callbacks не гарантирует скрытие. Причина отсутствия исполнения callback не установлена; не объявляется доказанным ART inlining. Wrapper и его weak-map состояния удалены.

Вместо этого updateContainer после native обновления вычисляет screen X границ из getLocationOnScreen + props.containerClipStart/End. Пока фигура входит, clipBounds содержимого ограничивается областью справа от основного контура. После полного горизонтального containment выставляются alpha=0 у delegate/content/background-root; это удерживается при дальнейших Hidden-обновлениях. Исходный clipBounds и alpha root сохраняются и восстанавливаются в setState при выходе из Hidden. Пакет/таймер не останавливаются, inverse transform содержимого не добавляется.

Для ручного release-hide до native commit ставится marker merging. LiquidPair.begin получает connectMerge=true только у этого merge: joined уже активен при первом sample, поэтому unionSpring формирует шейку в имеющемся небольшом зазоре. Ранее threshold 0,08 разрешал соединение лишь после сближения менее ~8,5 px, оставляя короткое окно видимости. Остальные merge используют прежний threshold, под пальцем сцена не стартует, отдельная длительность не возвращается. Marker снимается после поглощения либо выхода из Hidden.

## Доступ и отмена fullscreen promotion 0.6.13

getSmallIslandAnimState является private final в фактическом плагине. getDeclaredMethod находит его, но Method.invoke без isAccessible=true выбрасывает IllegalAccessException. Этот дефект 0.6.12 подтверждён журналом, а не предположением по видео. Остальные вызываемые методы в этом адаптере проверены по исходникам; private методы, переданные только module.hook/deoptimize, напрямую invoke не вызываются.

Пользователь уточнил правило заново: все возвращающиеся fullscreen-окна должны добавляться справа с перемычкой, не отнимать основную. Удалены promoteOnReturn/promoting/pendingPromotions, эвристика aspect ratio native close-target и запоминание secondaryPackage ради promotion. NativeIslandSlots сохраняет прежнюю основную перед открытием; returnPrimary направляет входящую в native Small. landed используется только для блокировки слишком раннего feedback при полёте. Предыдущий раздел про callback позднего обмена — история отменённого варианта.

Профиль, общая пружина, постоянный темп перемычки и уменьшенный внешний blur не менялись. Перемычка/выход второй запускаются прежним наблюдением перехода к двум видимым native корням.

## Порядок смены и рост 0.6.12

Рывок мог усиливаться несколькими независимыми сигналами: scene.begin и landing добавляли импульс root-пружине, а сохранённая Pulse продолжала менять scale старого root после Big → Small. Старый Spring.resting с abs(x-target)<0,05 также слишком груб для величины масштаба. IslandFeedback использует аналитические шаги oscillator и событие retarget на 85% цели; внутренних Euler/Bézier нет. Повторный запрос сохраняет x/velocity и меняет только target. На смене роли root пульс завершается с восстановлением scale/pivot.

NativeIslandSlots отдельно хранит намерение promotion и факт landing. Пока окно летит, SideArrival удерживает выбранную активность справа и запоминает callback native обмена с оригинальными handler/hiddenList (View/handler через слабые ссылки). При alpha <0,15 и scale ≤1,35 targetScale callback вызывает native Big.handleReplacedState/stop, после чего отправляется close_app_end. BaseViewAction.handleCloseAnimEndForView сам только обновляет видимость, поэтому для поздней смены недостаточно одного close_app_end. После завершения/открытия pending callback удаляется.

Для ручного Hidden getSmallIslandAnimState поставляет полный native clip и SMALL_ISLAND_SCALE вместо shrink-цели Hidden. Его побочный эффект Z=1 отменяется обратно на Z=0, чтобы круг уходил под основной контур. Конечный центр сохраняет внутри основной полный радиус круга. Штатные complete/cancel и очистка alpha сохранены. Поведение под пальцем остаётся без перемычки.

## Ручное скрытие 0.6.11

Причина вида из записи: under-finger onSwipeSmallIslandToHiddenAnimation уменьшает обе оси и SMALL_ISLAND_ALPHA на прежнем месте; createHiddenProperties после отпускания также оставляет SmallIslandX и задаёт уменьшенный круг. Это штатное затухание, не поглощение основным островом.

Для ручного hide preview подавлен. Только для пользовательского Hidden перехватывается getHiddenAnimState: CONTAINER_X направляется к primary.right − 0,55 × smallWidth относительно центра экрана; исходный Hidden clip шириной 0,6 × smallWidth оказывается внутри основной. CONTAINER_ALPHA/SMALL_ISLAND_ALPHA сохранены равными 1, SMALL_ISLAND_BLUR=0; spring-конфигурацию и callbacks обрабатывает штатный executor. При complete/cancel, если состояние всё ещё Hidden, alpha delegate/content/background-root обнуляется; исходный callback затем вызывается. При переходе из Hidden исходная alpha root восстанавливается. Это не отдельный слой острова и не компенсация содержимого.

Основной свайп влево с отсутствующим Hidden подавляется и в preview, и при commit. Порог/распознавание остаются Xiaomi; на release посылается только существующий impact-сигнал. Пустые Empty в hiddenList исключены. Поведение при реальном Hidden оставлено прежним.

## Внешнее окружение и Hidden 0.6.10

Прежней Xiaomi setShadowSettings пользователю было недостаточно. Дополнительно к внутреннему effect-child создаются три NO_COLOR_FILL child appSc с расширенными границами и alpha 0,22/0,44/0,66. Максимальный внешний отступ 96 screen px пересчитывается в локальные координаты масштаба (с пределом 2400 local px); native crop appSc расширяется, чтобы эффект не отсекался родителем. BackgroundBlurRadius до 96 воздействует на фон под прозрачными слоями. Это backdrop blur вокруг окна; оно не является копией размытого содержимого за краями карточки. Непрозрачный фон/новое окно не добавляются.

DynamicIslandTouchInteractor хранит downInSmallIsland/downInBigIsland и на ACTION_UP после native проверки порога отправляет SwipeLeft/SwipeRight. ThreadLocal ограничивает перехват SwipeEventCoordinator текущим native touch-dispatch. Для вторичной влево Small.current очищается и HiddenStateHandler.handleReplacedState(view, hiddenList, true) сохраняет активность. Big остаётся тем же. Вправо по основной возвращается сохранённый слабой ссылкой Hidden view, если он ещё находится в native списке, а Small свободен. Используются native addState/changeToState/stop для применения; пакет и таймер не останавливаются. Состояние manual-hidden блокирует автоматическую маршрутизацию в Small от обновления данных до явного восстановления/открытия.

Под пальцем не создаётся перемычка: меняется только native preview-target Small → Hidden. Новая геометрическая сцена разрешена после native commit Small ↔ Hidden. SDF может использовать настоящий анимирующийся Hidden root до его native исчезновения. Возврат hidden-preview под пальцем подавлен до отпускания, чтобы основная не менялась местами. Правильность compositor clipping/касания остаётся предметом проверки на телефоне.

## Реализация возврата 0.6.9 — 12 декабря

Историческое исследование ниже относится к состоянию 0.5.18. Теперь хук DynamicIslandController$onAppToRecent$2 передаёт управление appSc/elementSc через DynamicIslandWindowAnimController и LauncherProxyServiceDelegate. Сохраняется первая штатная request_close_position: повторный запрос во время close мог возвращать прямоугольник камеры. Dagger Lazy читается через get(), не Kotlin getValue().

В полученной DynamicIslandAnimInterruptInfo используются taskBounds, размеры, центр и скорости. WindowReturnMotion аналитически обновляет центр и log(scale), сохраняя скорость масштаба на входе. Прозрачность завершается отдельной критической пружиной; сохранение входящей alpha/radius velocity не заявлено. В конце скрытие родительской поверхности и прозрачного fake-host завершается до освобождения лаунчера. Передача elementSc той же геометрии устраняет источник полноэкранного fake-island кадра в исследованных записях, но не гарантирует отсутствия любых вспышек во всех шаблонах.

Попытки self blur на task leash в 0.6.6 не дали видимого результата. В 0.6.7 SurfaceControl.Builder.setEffectLayer создаёт NO_COLOR_FILL child реального appSc. setBackgroundBlurRadius размывает содержимое под ним; crop, corner и scale следуют родительскому окну. Подписи проверены в framework.jar телефона. В 0.6.9 setShadowSettings(length, RGBA, offsetX, offsetY, outset, numOfLayers) формирует усиленную внешнюю мягкую тень. Ореол не является расширенной копией пикселей карточки. При cleanup тень сбрасывается, child отделяется и освобождается; чужие поверхности не release().

NativeIslandSlots сохраняет слабые ссылки на видимую основную/вторичную активность. Основная запоминается при open_app_start до штатной смены состояний; при закрытии pin используется и для цели полёта, и для распределения Big/Small. Если пользователь открыл существующую вторичную активность либо раскрыл карточку, возврат продвигает её в BigIsland. Если open_app_start пришёл после смены видимости, дополнительным признаком служит первая штатная цель request_close_position: компактный кружок (отношение ширины к высоте менее 1,4) при наличии сохранённой другой основной капсулы. Это ограниченная эвристика для двух проверенных native слотов, не универсальная классификация шаблонов. Обмен выполняется через штатные changeToState/addState; собственный контент не создаётся. Native Small.current очищается при переносе его view в Big, чтобы следующий replace не скрыл ту же view.

IslandBridgeHooks наблюдает переход от менее двух к двум видимым компактным корням. Обычный цикл раскрытия карточки и касание блокируют перемычку. Начало сцены и draw используют один timestamp. Появление справа привязано к текущему краю основной капсулы и нормированной пружине: положительное смещение, ранее наблюдавшееся в логе, больше не толкает капсулу в неверную сторону.

## Возврат полноэкранного окна: повторная проверка 11 декабря

После повторения пользователем жестов на 0.5.18 снят системный logcat. Для com.android.deskclock в 21:27:10 и 21:27:15 подтверждены request_close_position, target Rect(361,9–806,115), onAnimBackToDynamicIslandStart и End. Нативный переход действительно проходит через протокол SystemUI ↔ лаунчер. Для второй активности отдельно наблюдалась цель Rect(824,9–930,115) и onDynamicAnimChangeEndPosition.

MiuiOverviewProxy.onTransact принимает: 61 — DynamicIslandAnimInterruptInfo, 62/63 — начало/конец возврата. В launcher delegate 101 запрашивает прерывание, 103 завершает передачу; изменение цели отправляет пакет и Rect. Обработчик полученной info сохраняет appSc/elementSc и текущие скорости, но штатно выполняет close_to_expanded и NORMAL_INTERRUPT_TO_EXPAND. Просто вызвать этот путь для компактной цели без замены всей согласованной последовательности нельзя считать реализацией желаемого перехода.

Rust не означает необходимость отдельного root-модуля: [Modern API 102](https://libxposed.github.io/api/io/github/libxposed/api/package-summary.html) предусматривает META-INF/xposed/native_init.list, а [Native Hook API](https://github.com/LSPosed/LSPosed/wiki/Native-Hook) предоставляет callback загрузки библиотек и hook/unhook. Возможность такой упаковки не доказывает подходящий ABI внутренних функций лаунчера. Ни нативный хук лаунчера, ни перехват управления appSc пока не добавлены. Исходный APK MiuiHome уже снят; повторно просить его у пользователя не требуется.

## Постоянное время и фактическая шейка 0.5.18

Пользователь отменил зависимость перемычки от обеих длительностей. В IslandBridgeHooks передаются константы LiquidPair.TRANSITION_RESPONSE=0,65 и NECK_RESPONSE=0,35; ожидание пары ограничено отдельными 2,6 с. Config больше не читает bridgeDuration, UI не показывает этот ползунок. Основной response остаётся у native геометрии, локальный duration — у radius-пружин.

Диагностика 0.5.10–0.5.14 показала, что скрытое давление/k и его ограничители могли оставлять широкую шейку. После формирования введён отдельный канал фактической толщины H: критическая пружина стартует с H0 и v0=−H0/τ, цель −H0·pinch·stretch, τ=D/1,14619322. Для pinch=stretch=1 решение H/H0=−1+(2+t/τ)exp(−t/τ) убывает и пересекает ноль с ненулевой скоростью. Нативная пружина и пружина давления не сбрасываются; их входящий импульс передаётся локальной деформации. При повторном begin сохраняется состояние активной шейки.

Обратный расчёт k ищет не середину зазора, а самое узкое SDF-сечение: одинаковая высота центров допускает аналитическое решение уровня вдоль X; при разных центрах применяется численный поиск. Фактическая толщина измеряется отдельно от целевого H. После принятого разрыва коэффициент ограничивается ниже saddle, а handoff возвращает нативную форму. Ограничение нормального окончания — остаток <0,03 px.

Запись 21-07-18-493: 576×1280, 238 исходных видеокадров, 4,042 с. В 0.5.15 фактическая чёрная шейка уменьшалась, но пользователь не принял вид/темп. Попытки нормализации градиента AGSL (0.5.16) и сужения оснований (0.5.17) не помогли и удалены. Новые runtime shader-поля не оставлены. Описание прямой k-пружины 0.5.4 и масштабирования времени 0.5.6 ниже — история, не текущий алгоритм.

## Перекрытие native response и синхронизация 0.5.6

В liquid-ветке NativeSpringHooks.decorate основное время заменялось settings.liquid.duration, а damping — 1−liquid.bounce. Это делало общий ползунок неэффективным для компактной смены. Теперь compactSpringFactors начинает с основной пружины и только уточняет коэффициенты clip axes/content inertia. Не меняются target geometry, listeners и velocity.

После исправления native response в 0.5.5 обнаружен связанный дефект: LiquidPair продолжала использовать неизменный bridgeDuration. Журнал PID12909 показал compactResponse=0,8013889 при прежнем темпе liquid-фазы; пользователь не видел соединения. Теперь liquidTransitionResponse масштабирует время сцены относительно базовой общей пружины 0,42 с. Он используется и в sample, и в ожидании native пары.

IslandSwipeAnimator.onSwipeBigToSmallAnimation берёт геометрию из отношения смещения пальца к половине экрана и вызывает собственный folme.to. Этот интерактивный путь не замедляется искусственно; настройка меняет физику принятого перехода после отпускания через executor.

## Базовая SDF-интеграция 0.5.4 — 11 декабря 2026

Настоящая заливка находится в DynamicIslandBaseContentView.getContainer().background. IslandPropertyUpdater.updateContainer назначает drawable/dynamic_island_background (`res/K4G.xml`, solid #ff000000). Отдельный DynamicIslandBackgroundView.getDrawable() рисует окантовку; исходная форма res/fLd.xml не имеет solid. Новый проход заменяет обе заливки одним силуэтом, не накладывает второй остров.

В DynamicIslandWindowView.dispatchDraw берутся actual bounds после BackgroundSync, рисуется единый SDF; на время исходного draw временно подавляются fill-alpha контейнеров и onDraw окантовок именно этой пары. В finally всё восстанавливается. Дочернее содержимое не подавляется. Новых окон/корней/Compose внутри SystemUI нет. На следующем кадре без активной сцены Xiaomi рисует фон самостоятельно.

setState фиксирует допустимую топологию; hook точного AnimState-overload IslandTransitionExecutor.execute запускает сцену ДО folme.to. Поля executor.delegate и delegate.view проверены по APK. UP завершает pending commit; DOWN/CANCEL отменяют сцену. Раскрытие блокирует весь цикл карточки. Известные вызывающие методы деоптимизированы; исходные callbacks выполняются.

Ширина, высота, положение и content areas получают отдельные штатные Folme-конфигурации. Kotlin Spring использует аналитические решения осциллятора, сохраняет положение/скорость при ретаргетинге и принимает импульс от фактического изменения зазора. Отдельно работают union, local tip, radius и завершающая пружина; squash ограничен и сохраняет площадь относительно текущих native размеров.

В 0.5.3 толщина асимптотически подходила к нулю, но перевод thickness→k имел около saddle почти нулевую производную: числовая толщина менялась, а кончики визуально стояли. В 0.5.4 целевая толщина сначала переводится в k решением уровня SDF, затем аналитическая пружина действует непосредственно на нормированный k. При завершении его цель — 0 (штатные раздельные силуэты), а не критический k касания. Поэтому скорость контура не теряется в точке разделения. Реальная толщина для диагностики измеряется по SDF-перечному сечению, не выдаётся из скрытого spring target. После принятого разрыва действует ограничение, препятствующее повторному соединению на native recoil.

Отдельная завершающая пружина возвращает размеры/радиусы/tip к native форме. Остаточная погрешность обоих тел вместе с k/4 должна стать <0,03 px, а скорость — затухнуть; только затем проход заканчивается. Нормальная сцена не обрезается по duration. Если native пара так и не появилась, ожидание ограничено; неподдержанные или исчезнувшие корни не дорисовываются как фиктивные активности.

DisplayCutout.boundingRects содержит поля защиты шире видимой камеры. Полная их отрисовка создавала выступ в 0.5.0. Защитная форма теперь пересекается со штатным native bounds и не образует новую каплю вокруг камеры.

AGSL и CPU используют одно поле деформированной капсулы. Fallback: marching squares на кэшированной сетке, связывание петель, кубические кривые контура. Это пространственные кривые, не временные Bézier-интерполяторы. Шейдер/Path/Paint/reflection кэшируются; постоянного idle-loop нет. Native outline color/width наблюдаются из updateDarkLightMode. Отдельный hardware-failure прогон fallback ещё не выполнен.

Видеомерки: REFERENCE_ANALYSIS.md. Модель не объявляется закрытым алгоритмом Apple. Rust/Flutter com.miui.home RELEASE-8.01.02.9258 не содержит DEX; известные host handoff-пути исследованы, но анимация полноэкранного launcher SurfaceControl не реализована.

## История исследования

## Зафиксированная ось и однократное пережатие 0.4.20

Запись 20-37-11-352: 299 кадров, 576×1280, средняя частота 54,79 кадра/с. Просмотрены 24 выборки. Небольшие движения чередуют отсутствие соединения и полную шейку (например 1,18–1,66 с). Лог PID 12106 содержит близкие к диагонали dx/dy, например 88,29/-76,58 и 73,56/-71,83. Пересечение границы abs(dx)>abs(dy) сбрасывало уже начатый жест. Также BridgePhase всё ещё считала движение stock spring причиной target=1 после отпускания.

В 0.4.20 axis latched: проверка slop/направления нужна лишь до принятия жеста. Источник должен оставаться компактным, Expanded отменяет его. BridgePhase упрощена: begin/release/value вместо определения активности по списку центров. Аналитическая пружина advance вызывается и из событий жеста, поэтому UP до первого draw сохраняет накопленное состояние. Параметры/retarget не обнуляют velocity. После release видимое cohesion монотонно ограничено предыдущим значением, response=0,10; нормированное opening геометрии также не возрастает. После разрыва в рамках завершения соединение не может возникнуть заново от колебания gap. Сами капсулы продолжают Xiaomi Folme без изменения их скорости этим ограничением.

## Удержание и скорость появления 0.4.19

Запись 20-30-41-974: 495 кадров, 1220×2712, средняя частота 53,26 кадра/с. Просмотрены 32 выборки всей ширины верхней области. Около 2,09 с соединение есть, около 2,39 с его нет при почти одинаковой геометрии; пользователь подтвердил остановку пальца. BridgePhase считала отсутствие движения концом активности — ошибочное условие.

В 0.4.19 Window.dispatchTouchEvent отслеживает контакт, а подтверждённый горизонтальный onSwipe фиксирует режим перетягивания. Он остаётся активным до UP/CANCEL/раскрытия/вертикального жеста, независимо от движения центров и прежнего armedUntil. Пружина шейки при активном drag стремится к 1 с response 0,06; после UP и короткой паузы — к 0 с response 0,18. configure сохраняет x/velocity; Bézier используется только для формы Path, не для времени. Если удерживаемая шейка установилась, собственные кадры invalidate прекращаются; новый native update или UP снова обновляет окно.

В native BackgroundView.onDraw drawable bounds увеличиваются на stokeWidth с каждой стороны. Для обводки соединения geometry учитывает это расширение за вычетом половины фактической толщины stroke; для material-shape без stroke остаются actual bounds.

## Ограничение запуска и обводка 0.4.18

0.4.16 подтвердил выполнение: PID 1667, frames=513; space original=12/extra=6/target=18 px на текущей плотности. Пользователь увидел соединение, но оно запускалось от press-движений. 0.4.17 добавила наблюдение setState, однако это тоже неверный триггер: при раскрытии native координатор временно переводит остальные капсулы в Hidden и меняет Big/Small. Пользователь отверг эту версию.

Запись 20-26-23-610: 283 кадра, 576×1280, средняя частота 53,69 кадра/с. Просмотрены 40 обзорных выборок: соединение видно перед музыкой около 1,35 с и после закрытия около 2,16 с; далее аналогичный цикл у таймера. Это дефект, не требуемое слияние.

Теперь setState служит только отмене при раскрытии; арming из него удалён. Разрешение приходит исключительно от горизонтального onSwipe компактного острова после touch slop, при отсутствии Expanded/AppExpanded/MiniWindowExpanded в окне. onPress снимает разрешение; исходный жест не потребляется. Время разрешения покрывает завершающую native пружину, но не запускает эффект само по себе: всё ещё нужны два близких compact bounds и движение/пережатие BridgePhase. Для непрерывных native updates родительское окно инвалидируется, чтобы hardware display lists не пропускали соединение.

updateDarkLightMode задаёт GradientDrawable.stroke: ширина island_stroke, стандартный цвет stroke_color либо keyline с alpha×0,2. Эти параметры наблюдаются после исходного вызова и используются для открытых верхней/нижней линий перемычки, без вертикальных торцов. Fill копирует цвета текущих native drawable, а null material-color использует чёрный. Внутренние дуги двух исходных outline исключаются только внутри Path соединения при исходном BackgroundView.onDraw; clip снимается до draw детей. Весь остров и фон заново не рисуются.

## Временная перемычка 0.4.16

Пользователь подтвердил: соединение только во время перехода; в покое нужен зазор. Затем отдельно разрешил рисовать только соединение внутри существующего SystemUI-окна, сохранив native капсулы/контент/жесты. Исключение записано в AGENTS.md.

Apple описывает объединение и разделение близких форм через GlassEffectContainer и glassEffectID в [Applying Liquid Glass to custom views](https://developer.apple.com/documentation/swiftui/applying-liquid-glass-to-custom-views). Это публичное описание SwiftUI-эффекта, не исходники и не формула системного Dynamic Island. Наша геометрия независимая: две кубические граничные кривые касаются обращённых округлых концов капсул по касательным. Кривые задают форму Path, а не Bézier-интерполятор времени. Расположение берётся из текущих native bounds; физическая критическая пружина управляет появлением и пережатием шейки. На изменение размеров при неподвижных центрах от press эффект не запускается.

DynamicIslandWindowView содержит BackgroundView каждого острова, а внутри BackgroundView находится ContentView. Отдельного native metaball/path-параметра в изученном коде не найдено. Hook dispatchDraw рисует только шейку до детей, затем вызывает исходный метод; ничего не добавляется в иерархию, Canvas save/restore сохраняет состояние. Обновление actual bounds также инвалидирует существующее родительское окно: child render-node update может иначе пропустить родительский dispatchDraw.

0.4.14–0.4.15: пользователь не увидел перемычку. В PID 31836 samples=1039/frames=0/candidates=0, хотя видимы два GradientDrawable. aapt2 показал drawable/dynamic_island_background_island=res/fLd.xml: shape содержит corners, без solid. Material задаёт заливку отдельно; native.color может быть null. В 0.4.16 null перестал быть причиной отбраковки, явно цветные неподходящие формы по-прежнему пропускаются.

Запись 20-08-56-571: 254 кадра, 576×1280, средняя частота 51,51 кадра/с. Просмотрены 32 обзорные выборки; факт новой перемычки по записи не подтверждён и не заявляется. Зазор: native getSpace возвращает одно поле space; оно же попадает в IslandContentViewCalculationParams, координаты SmallIsland, touch rect и служебные регионы. Изменяется это общее поле на original+round(2dp), не один getter и не отдельная translation.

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
