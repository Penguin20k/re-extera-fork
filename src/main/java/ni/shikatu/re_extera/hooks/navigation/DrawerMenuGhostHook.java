package ni.shikatu.re_extera.hooks.navigation;

import com.exteragram.messenger.drawer.DrawerMenuView;
import de.robv.android.xposed.XC_MethodHook;
import ni.shikatu.re_extera.utils.GhostMenuHelper;
import org.telegram.ui.ActionBar.BaseFragment;

public class DrawerMenuGhostHook extends XC_MethodHook {
    @Override
    public void afterHookedMethod(MethodHookParam param) {
        GhostMenuHelper.injectIntoDrawer((DrawerMenuView) param.thisObject, (Integer) param.args[0], (BaseFragment) param.args[1]);
    }
}
