package ni.shikatu.re_extera.utils;

import android.view.ViewGroup;
import android.widget.LinearLayout;
import com.exteragram.messenger.drawer.DrawerMenuItemView;
import com.exteragram.messenger.drawer.DrawerMenuView;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;
import ni.shikatu.re_extera.Main;
import ni.shikatu.re_extera.localization.Localization;
import ni.shikatu.re_extera.settings.Settings;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;

/** Переключатель призрака и пункт настроек в боковой панели. */
public final class GhostMenuHelper {
    private static final int GHOST_ID = 910001;
    private static final int SETTINGS_ID = 910002;
    private static final String TAG = "re_extera_item";
    // пункт -> аккаунт
    private static final Map<DrawerMenuItemView, Integer> ITEMS = new WeakHashMap<>();

    private static final Map<DrawerMenuItemView, Boolean> ghostItemsMap = new WeakHashMap<>();
    private static final java.util.Set<DrawerMenuItemView> ghostItems = ghostItemsMap.keySet();

    private GhostMenuHelper() {
    }

    public static boolean isGhostMenuVisible() {
        return Settings.getAddGhostToDrawer();
    }

    public static void setGhostMenuVisible(boolean visible) {
        Settings.setAddGhostToDrawer(visible);
    }

    private static String title() {
        return Settings.getGhostModeEnabledGlobal() ? Localization.GHOST_MODE_DISABLE : Localization.GHOST_MODE_ENABLE;
    }

    public static void injectIntoDrawer(DrawerMenuView drawer, int account, BaseFragment fragment) {
        try {
            Field containerField = DrawerMenuView.class.getDeclaredField("container");
            containerField.setAccessible(true);
            LinearLayout container = (LinearLayout) containerField.get(drawer);
            Field clickField = DrawerMenuView.class.getDeclaredField("onItemClick");
            clickField.setAccessible(true);
            Runnable close = (Runnable) clickField.get(drawer);
            for (int i = container.getChildCount() - 1; i >= 0; i--) {
                if (TAG.equals(container.getChildAt(i).getTag())) {
                    container.removeViewAt(i);
                }
            }
            if (isGhostMenuVisible()) {
                DrawerMenuItemView ghost = add(drawer, container, account, GHOST_ID, R.drawable.ghost, title());
                ghost.setOnClickListener(v -> {
                    if (close != null) {
                        close.run();
                    }
                    toggleGhostMode(fragment);
                });
                ghostItemsMap.put(ghost, true);
            }
            add(drawer, container, account, SETTINGS_ID, R.drawable.msg_settings, "re:extera").setOnClickListener(v -> {
                if (close != null) {
                    close.run();
                }
                Main.showSettingsExternal();
            });
        } catch (Throwable e) {
            Main.log("Drawer inject failed: %s", e.toString());
        }
    }

    private static DrawerMenuItemView add(DrawerMenuView drawer, LinearLayout container, int account, int id, int icon, String text) {
        DrawerMenuItemView item = new DrawerMenuItemView(drawer.getContext());
        item.setMenuItem(id, account, icon, text);
        item.setTag(TAG);
        ITEMS.put(item, account);
        container.addView(item);
        return item;
    }

    public static void toggleGhostMode(BaseFragment fragment) {
        boolean enabled = !Settings.getGhostModeEnabledGlobal();
        Settings.setGhostModeEnabledGlobal(enabled);
        for (DrawerMenuItemView item : ghostItems) {
            item.setMenuItem(GHOST_ID, ITEMS.get(item), R.drawable.ghost, title());
        }
        if (fragment != null) {
            BulletinFactory.of(fragment).createSuccessBulletin(enabled ? Localization.GHOST_MODE_ENABLED : Localization.GHOST_MODE_DISABLED).show();
        }
    }

    /** Убирает пункты из уже построенного меню при выгрузке плагина. */
    public static void removeDrawerItems() {
        AndroidUtilities.runOnUIThread(() -> {
            for (DrawerMenuItemView item : new ArrayList<>(ITEMS.keySet())) {
                if (item.getParent() instanceof ViewGroup) {
                    ((ViewGroup) item.getParent()).removeView(item);
                }
            }
            ITEMS.clear();
            ghostItemsMap.clear();
        });
    }
}
