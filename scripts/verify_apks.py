"""Verify hook descriptors directly in DEX tables and module packaging (no decompiler)."""
import argparse
import hashlib
import struct
import zipfile


def dex_tables(data):
    def uint(offset):
        return struct.unpack_from('<I', data, offset)[0]

    string_count, string_offset = uint(56), uint(60)
    strings = []
    for i in range(string_count):
        offset = uint(string_offset + i * 4)
        while data[offset] & 128:
            offset += 1
        offset += 1
        strings.append(data[offset:data.index(b'\0', offset)].decode('utf-8', 'replace'))
    types = [strings[uint(uint(68) + i * 4)] for i in range(uint(64))]
    prototypes = []
    for i in range(uint(72)):
        _, result, offset = struct.unpack_from('<III', data, uint(76) + i * 12)
        args = [] if not offset else [types[struct.unpack_from('<H', data, offset + 4 + j * 2)[0]] for j in range(uint(offset))]
        prototypes.append('(' + ''.join(args) + ')' + types[result])
    methods = set()
    for i in range(uint(88)):
        cls, proto, name = struct.unpack_from('<HHI', data, uint(92) + i * 8)
        methods.add(types[cls] + '->' + strings[name] + prototypes[proto])
    definitions = {types[uint(uint(100) + i * 32)] for i in range(uint(96))}
    return methods, definitions


def apk_tables(path):
    methods, classes = set(), set()
    with zipfile.ZipFile(path) as archive:
        for name in archive.namelist():
            if name.startswith('classes') and name.endswith('.dex'):
                m, c = dex_tables(archive.read(name))
                methods.update(m)
                classes.update(c)
    return methods, classes


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('systemui')
    parser.add_argument('plugin')
    parser.add_argument('module')
    parser.add_argument('--framework', help='Optional framework.jar pulled from the test device')
    args = parser.parse_args()
    from pathlib import Path
    if args.framework:
        framework, _ = apk_tables(args.framework)
        assert 'Landroid/view/SurfaceControl$Builder;->setEffectLayer()Landroid/view/SurfaceControl$Builder;' in framework
        assert 'Landroid/view/SurfaceControl$Transaction;->setShadowSettings(Landroid/view/SurfaceControl;F[FFFFI)Landroid/view/SurfaceControl$Transaction;' in framework
        for name, signature in (
            ('setBackgroundBlurRadius', 'I'), ('setCornerRadius', 'FF')):
            assert 'Landroid/view/SurfaceControl$Transaction;->' + name + '(Landroid/view/SurfaceControl;' + signature + ')Landroid/view/SurfaceControl$Transaction;' in framework
    system, _ = apk_tables(args.systemui)
    plugin, _ = apk_tables(args.plugin)
    assert 'Lcom/android/systemui/statusbar/notification/DynamicIslandPluginController;->onPluginLoaded(Lcom/android/systemui/plugins/Plugin;Landroid/content/Context;Lcom/android/systemui/plugins/PluginLifecycleManager;)V' in system
    state = 'Lmiui/systemui/dynamicisland/event/DynamicIslandState;'
    content = 'Lmiui/systemui/dynamicisland/window/content/DynamicIslandContentView;'
    assert state + '->changeToState(' + state + ')' + state in plugin
    delegate = 'Lmiui/systemui/dynamicisland/anim/DynamicIslandAnimationDelegate;'
    assert delegate + '->getHiddenAnimState()Lmiuix/animation/controller/AnimState;' in plugin
    assert delegate + '->getSmallIslandAnimState()Lmiuix/animation/controller/AnimState;' in plugin
    assert delegate + '->smallIslandToHiddenAnimation(' + content + 'ZZ)V' in plugin
    handler_base = 'Lmiui/systemui/dynamicisland/event/handler/StateHandler;'
    assert handler_base + '->getCurrent()' + content in plugin
    assert handler_base + '->setCurrent(' + content + ')V' in plugin
    assert handler_base + '->stop()V' in plugin
    assert handler_base + '->handleFillInState(Ljava/util/ArrayList;)' + content in plugin
    assert handler_base + '->handleReplacedState(' + content + 'Ljava/util/ArrayList;Ljava/lang/Boolean;)V' in plugin
    event_base = 'Lmiui/systemui/dynamicisland/event/EventCoordinator;'
    for kind in ('BigIsland', 'SmallIsland', 'Hidden', 'Expanded', ''):
        assert event_base + '->get' + kind + 'StateHandler()' + handler_base in plugin
    swipe = 'Lmiui/systemui/dynamicisland/event/SwipeEventCoordinator;'
    assert swipe + '->handleSwipe(FFZLjava/util/ArrayList;)V' in plugin
    assert swipe + '->handleAppEvent(Lmiui/systemui/dynamicisland/event/DynamicIslandEvent;' + content + 'Ljava/util/ArrayList;)V' in plugin
    assert 'Lmiui/systemui/dynamicisland/touch/domain/interactor/DynamicIslandTouchInteractor;->onTouchEvent(Landroid/view/MotionEvent;Ljava/lang/String;)Ljava/lang/Boolean;' in plugin
    for handler in ('BigIslandStateHandler', 'SmallIslandStateHandler'):
        prefix = 'Lmiui/systemui/dynamicisland/event/handler/' + handler + ';'
        assert prefix + '->getCurrent()' + content in plugin
        assert prefix + '->setCurrent(' + content + ')V' in plugin
    assert 'Lmiui/systemui/dynamicisland/window/DynamicIslandWindowViewController;->resolveCollapseState(' + content + 'Z)' + state in plugin
    window = 'Lcom/android/systemui/statusbar/notification/DynamicIslandWindowAnimController;'
    assert 'Lcom/android/systemui/statusbar/notification/DynamicIslandController$onAppToRecent$2;->run()V' in system
    assert window + '->sendWindowAnimStatusToPlugin$default(' + window + 'Ljava/lang/String;ZZLjava/lang/String;Ljava/lang/String;Ljava/lang/Boolean;I)Landroid/os/Bundle;' in system
    assert window + '->onAnimComplete()V' in system
    assert window + '->updateElementSurface(IZ)V' in system
    assert window + '->executeHomeInterruptToExpandAnim(Landroid/graphics/Rect;)V' in system
    for name in ('onDynamicAnimInterruptBySystemUI', 'finishDynamicIslandInterruptAnim'):
        assert 'Lcom/miui/systemui/recents/LauncherProxyServiceDelegate;->' + name + '()V' in system
    assert 'Lmiui/systemui/dynamicisland/window/DynamicIslandWindowView;->dispatchTouchEvent(Landroid/view/MotionEvent;)Z' in plugin
    assert 'Lmiui/systemui/dynamicisland/window/DynamicIslandWindowView;->dispatchDraw(Landroid/graphics/Canvas;)V' in plugin
    assert 'Lmiui/systemui/dynamicisland/window/content/DynamicIslandBaseContentView;-><init>(Landroid/content/Context;Landroid/util/AttributeSet;)V' in plugin
    assert 'Lmiui/systemui/dynamicisland/window/content/DynamicIslandContentView;->calculateBigIslandWidth()V' in plugin
    assert 'Lmiui/systemui/dynamicisland/window/content/DynamicIslandBaseContentView;->setState(Lmiui/systemui/dynamicisland/event/DynamicIslandState;)V' in plugin
    assert 'Lmiui/systemui/dynamicisland/DynamicIslandBackgroundView;->onDraw(Landroid/graphics/Canvas;)V' in plugin
    assert 'Lmiui/systemui/dynamicisland/DynamicIslandBackgroundView;->getStokeWidth()I' in plugin
    assert 'Lmiui/systemui/dynamicisland/window/content/DynamicIslandBaseContentView;->updateDarkLightMode(Lmiui/systemui/dynamicisland/event/DynamicIslandState;Ljava/lang/String;ZZ)V' in plugin
    assert 'Lmiui/systemui/dynamicisland/anim/ui/animator/IslandSwipeAnimator;->swipeUpExpandedAnimation(F)V' in plugin
    assert 'Lmiuix/animation/controller/AnimState;->add(Lmiuix/animation/property/FloatProperty;F[J)Lmiuix/animation/controller/AnimState;' in plugin
    assert 'Lmiuix/animation/FolmeStyle;->to(Ljava/lang/Object;[Lmiuix/animation/base/AnimConfig;)Lmiuix/animation/IStateStyle;' in plugin
    assert 'Lmiui/systemui/dynamicisland/anim/DynamicIslandAnimListener;-><init>(Lmiui/systemui/dynamicisland/anim/DynamicIslandAnimationDelegate;)V' in plugin
    assert 'Lmiuix/animation/base/AnimConfig;->setEase(I[F)Lmiuix/animation/base/AnimConfig;' in plugin
    assert 'Lmiui/systemui/dynamicisland/anim/model/IslandAnimProperties;->toAnimState(Z)Lmiuix/animation/controller/AnimState;' in plugin
    assert 'Lmiui/systemui/dynamicisland/anim/ui/animator/IslandTransitionExecutor;->execute(Lmiuix/animation/controller/AnimState;Lmiuix/animation/base/AnimConfig;Lmiuix/animation/controller/AnimState;ZLkotlin/jvm/functions/Function0;Lkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function2;Z)V' in plugin
    assert 'Lmiuix/animation/base/AnimConfig;->copy(Lmiuix/animation/base/AnimConfig;)V' in plugin
    assert 'Lmiuix/animation/base/AnimConfig;->setSpecial(Lmiuix/animation/property/FloatProperty;Lmiuix/animation/base/AnimSpecialConfig;)Lmiuix/animation/base/AnimConfig;' in plugin
    assert 'Lmiuix/animation/controller/AnimState;->getFloat(Lmiuix/animation/property/FloatProperty;)F' in plugin
    for method in ('updateBigIsland', 'updateSmallIsland', 'updateExpanded'):
        assert 'Lmiui/systemui/dynamicisland/anim/ui/animator/IslandPropertyUpdater;->' + method + '(Lmiui/systemui/dynamicisland/anim/model/IslandAnimProperties;)V' in plugin
    assert 'Lmiui/systemui/dynamicisland/anim/ui/animator/IslandPropertyUpdater;->updateContainer(Lmiui/systemui/dynamicisland/anim/model/IslandAnimProperties;)V' in plugin
    for edge in ('Left', 'Top', 'Width', 'Height'):
        assert 'Lmiui/systemui/dynamicisland/DynamicIslandBackgroundView;->setActual' + edge + '(I)V' in plugin
        assert 'Lmiui/systemui/dynamicisland/DynamicIslandBackgroundView;->getActual' + edge + '()I' in plugin
    assert 'Lmiui/systemui/dynamicisland/window/content/DynamicIslandBaseContentView;->getExpandedView()Lmiui/systemui/dynamicisland/view/DynamicIslandExpandedView;' in plugin
    assert 'Lmiui/systemui/dynamicisland/anim/DynamicIslandAnimationDelegate;->isAnimating()Z' in plugin
    gesture = 'Lmiui/systemui/dynamicisland/anim/ui/animator/IslandGestureAnimator;->'
    assert any(method.startswith(gesture + 'emptyAnimListener()') for method in plugin)
    content = 'Lmiui/systemui/dynamicisland/window/content/DynamicIslandContentView;'
    for name in ('onPress', 'resetPress', 'onPressBigIsland', 'onPressSmallIsland', 'onPressExpanded', 'resetPressBigIsland'):
        assert gesture + name + '(' + content + ')V' in plugin
    for name in ('resetPressExpanded', 'resetPressSmallIsland'):
        assert gesture + name + '()V' in plugin
    for name in ('scaleEaseClipConfig', 'showEaseClipConfig'):
        assert gesture + name + '()Lmiuix/animation/base/AnimConfig;' in plugin
    for name in ('getSCALE_EASE', 'getSHOW_EASE'):
        assert 'Lmiui/systemui/dynamicisland/anim/DynamicIslandAnimationDelegate;->' + name + '()Lmiuix/animation/utils/EaseManager$EaseStyle;' in plugin
    assert 'Lmiui/systemui/dynamicisland/window/content/DynamicIslandBaseContentView;->getContainer()Landroid/widget/FrameLayout;' in plugin
    _, classes = apk_tables(args.module)
    assert 'Lcom/hyperliquid/module/LiquidPair;' in classes
    assert 'Lcom/hyperliquid/module/LiquidSurface;' in classes
    assert 'Lcom/hyperliquid/module/LiquidPreviewView;' not in classes
    assert not any(c.startswith('Lio/github/libxposed/api/') or c.startswith('Lde/robv/android/xposed/') for c in classes)
    assert 'Lcom/hyperliquid/module/HyperLiquidModule;' in classes
    assert 'Lcom/hyperliquid/module/LiquidRenderer;' not in classes
    assert 'Lcom/hyperliquid/module/IslandMotion;' not in classes
    assert 'Lcom/hyperliquid/module/ForegroundHooks;' not in classes
    assert 'Lcom/hyperliquid/module/ContentTransform;' not in classes
    with zipfile.ZipFile(args.module) as apk:
        assert apk.read('META-INF/xposed/java_init.list').strip() == b'com.hyperliquid.module.HyperLiquidModule'
        assert apk.read('META-INF/xposed/scope.list').strip() == b'com.android.systemui'
        assert b'minApiVersion=102' in apk.read('META-INF/xposed/module.prop')
    for path in (args.systemui, args.plugin, args.module):
        print(Path(path).name, hashlib.sha256(Path(path).read_bytes()).hexdigest())
    print('PASS: native hook/configuration descriptors, scoped liquid background without overlay, entry class, metadata, scope, compileOnly API')


if __name__ == '__main__':
    main()
