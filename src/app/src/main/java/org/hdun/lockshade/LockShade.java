package org.hdun.lockshade;

import android.app.Application;
import android.app.KeyguardManager;
import android.content.Context;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Experimental SystemUI hooks. No shell commands or global status-bar flags. */
public final class LockShade implements IXposedHookLoadPackage {
    private static final String TAG = "LockShade: ";
    private static final String SYSTEM_UI = "com.android.systemui";

    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p) {
        if (!SYSTEM_UI.equals(p.packageName) || !SYSTEM_UI.equals(p.processName)) return;
        installPanelGate(p.classLoader);
        installTransitionGates(p.classLoader);
        installSamsungShadeGates(p.classLoader);
    }

    private static volatile boolean warnedState = false;
    private static void stateUnavailable(String why) {
        if (!warnedState) { warnedState = true; XposedBridge.log(TAG + "keyguard state unavailable: " + why); }
    }

    // True while keyguard is showing, including swipe-to-unlock and occluded keyguard.
    // If Android cannot provide a trustworthy state, leave SystemUI unchanged.
    private static boolean isKeyguardShowing() {
        try {
            Class<?> at = XposedHelpers.findClass("android.app.ActivityThread", null);
            Application app = (Application) XposedHelpers.callStaticMethod(at, "currentApplication");
            if (app == null) { stateUnavailable("currentApplication is null"); return false; }
            KeyguardManager km = (KeyguardManager) app.getSystemService(Context.KEYGUARD_SERVICE);
            if (km == null) { stateUnavailable("KeyguardManager is null"); return false; }
            return km.isKeyguardLocked();
        } catch (Throwable error) {
            stateUnavailable(error.toString());
            return false;
        }
    }

    private static void installPanelGate(ClassLoader loader) {
        try {
            Class<?> clazz = XposedHelpers.findClass("com.android.systemui.statusbar.CommandQueue", loader);
            XposedHelpers.findAndHookMethod(clazz, "panelsEnabled", new XC_MethodHook() {
                private boolean loggedLocked, loggedUnlocked;
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    boolean locked = isKeyguardShowing();
                    if (locked && !loggedLocked) { loggedLocked = true; XposedBridge.log(TAG + "panelsEnabled called while locked; blocking"); }
                    if (!locked && !loggedUnlocked) { loggedUnlocked = true; XposedBridge.log(TAG + "panelsEnabled called while unlocked; allowing"); }
                    if (locked) p.setResult(false);
                }
            });
            XposedBridge.log(TAG + "installed CommandQueue.panelsEnabled gate");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "MISSING CommandQueue.panelsEnabled: " + t);
        }
    }

    // Samsung's locked-shade transition is a separate entry path from the top bar.
    // Hook only known boolean eligibility methods and the public void transition.
    private static void installTransitionGates(ClassLoader loader) {
        try {
            Class<?> clazz = XposedHelpers.findClass(
                "com.android.systemui.statusbar.LockscreenShadeTransitionController", loader);
            int count = 0;
            for (Method m : clazz.getDeclaredMethods()) {
                if (Modifier.isAbstract(m.getModifiers()) || Modifier.isNative(m.getModifiers())) continue;
                String name = m.getName();
                int dollar = name.indexOf('$');
                String base = dollar >= 0 ? name.substring(0, dollar) : name;
                boolean boolGate = m.getReturnType() == boolean.class &&
                    (base.equals("canDragDown") || base.equals("isDragDownAnywhereEnabled") ||
                     base.equals("isDragDownEnabledForView"));
                boolean voidGate = m.getReturnType() == void.class && name.equals("goToLockedShade");
                if (!boolGate && !voidGate) continue;
                try {
                    m.setAccessible(true);
                    final boolean returnsBoolean = boolGate;
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override protected void beforeHookedMethod(MethodHookParam p) {
                            if (isKeyguardShowing()) p.setResult(returnsBoolean ? Boolean.FALSE : null);
                        }
                    });
                    count++;
                    XposedBridge.log(TAG + "installed " + name);
                } catch (Throwable t) {
                    XposedBridge.log(TAG + "cannot hook " + name + ": " + t);
                }
            }
            XposedBridge.log(TAG + "transition hooks installed: " + count);
        } catch (Throwable t) {
            XposedBridge.log(TAG + "MISSING LockscreenShadeTransitionController: " + t);
        }
    }
    // One UI routes some quick-panel gestures directly through this controller,
    // bypassing CommandQueue.panelsEnabled(). Block those eligibility checks as
    // well as the two programmatic expansion entry points while keyguard shows.
    private static void installSamsungShadeGates(ClassLoader loader) {
        installNamedGates(loader, "com.android.systemui.shade.QuickSettingsController",
            new String[]{"isExpansionEnabled", "isOpenQsEvent", "shouldQuickSettingsIntercept"},
            new String[]{});
        installNamedGates(loader, "com.android.systemui.shade.NotificationPanelViewController",
            new String[]{}, new String[]{"expandToQs", "expandToNotifications"});
    }

    private static boolean contains(String[] xs, String x) {
        for (String s : xs) if (s.equals(x)) return true;
        return false;
    }

    private static void installNamedGates(ClassLoader loader, String className,
            String[] booleanNames, String[] voidNames) {
        try {
            Class<?> clazz = XposedHelpers.findClass(className, loader);
            int count = 0;
            for (Method m : clazz.getDeclaredMethods()) {
                if (Modifier.isAbstract(m.getModifiers()) || Modifier.isNative(m.getModifiers())) continue;
                boolean b = m.getReturnType() == boolean.class && contains(booleanNames, m.getName());
                boolean v = m.getReturnType() == void.class && contains(voidNames, m.getName());
                if (!b && !v) continue;
                try {
                    m.setAccessible(true);
                    final boolean isBoolean = b;
                    final String methodName = clazz.getSimpleName() + "." + m.getName();
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        private boolean loggedLocked;
                        @Override protected void beforeHookedMethod(MethodHookParam p) {
                            if (isKeyguardShowing()) {
                                if (!loggedLocked) { loggedLocked = true; XposedBridge.log(TAG + methodName + " called while locked; blocking"); }
                                p.setResult(isBoolean ? Boolean.FALSE : null);
                            }
                        }
                    });
                    count++;
                    XposedBridge.log(TAG + "installed " + methodName);
                } catch (Throwable t) { XposedBridge.log(TAG + "cannot hook " + m.getName() + ": " + t); }
            }
            XposedBridge.log(TAG + clazz.getSimpleName() + " hooks installed: " + count);
        } catch (Throwable t) { XposedBridge.log(TAG + "MISSING " + className + ": " + t); }
    }

}
