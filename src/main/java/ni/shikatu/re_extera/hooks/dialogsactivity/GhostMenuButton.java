package ni.shikatu.re_extera.hooks.dialogsactivity;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import ni.shikatu.re_extera.Main;
import ni.shikatu.re_extera.localization.Localization;
import ni.shikatu.re_extera.settings.Settings;
import ni.shikatu.re_extera.utils.GhostMenuHelper;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.LaunchActivity;

/** Кнопка режима призрака в конце меню с тремя точками. */
public final class GhostMenuButton extends XC_MethodHook {
    private static final Set<Object> DONE = Collections.newSetFromMap(new WeakHashMap<Object, Boolean>());

    public static Set<XC_MethodHook.Unhook> install() {
        Set<XC_MethodHook.Unhook> unhooks = new java.util.HashSet<>();
        GhostMenuButton hook = new GhostMenuButton();
        try {
            unhooks.addAll(XposedBridge.hookAllMethods(DialogsActivity.class, "addMainMenuConfiguredItems", hook));
            unhooks.addAll(XposedBridge.hookAllMethods(Class.forName("com.exteragram.messenger.utils.chats.MainMenuHelper"), "addConfiguredItemOptions", hook));
        } catch (Throwable e) {
            Main.log("GhostMenuButton: %s", e.getMessage());
        }
        return unhooks;
    }

    @Override
    public void afterHookedMethod(MethodHookParam param) {
        if (param.args.length == 0 || !(param.args[0] instanceof ItemOptions)) {
            return;
        }
        final ItemOptions io = (ItemOptions) param.args[0];
        if (!DONE.add(io)) {
            return;
        }
        io.add(R.drawable.ghost, Settings.getGhostModeEnabledGlobal() ? Localization.GHOST_MODE_DISABLE : Localization.GHOST_MODE_ENABLE, new Runnable() {
            @Override
            public void run() {
                io.dismiss();
                BaseFragment fragment = LaunchActivity.getSafeLastFragment();
                GhostMenuHelper.toggleGhostMode(fragment);
            }
        });
    }
}
