package ni.shikatu.re_extera.hooks.ghoststatus;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import com.exteragram.messenger.ExteraConfig;
import com.exteragram.messenger.drawer.DrawerHeaderView;
import de.robv.android.xposed.XC_MethodHook;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.WeakHashMap;
import ni.shikatu.re_extera.Main;
import ni.shikatu.re_extera.settings.Settings;
import ni.shikatu.re_extera.utils.DrawableUtils;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.SimpleTextView;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedEmojiDrawable;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.ProfileActivity;
import org.telegram.ui.Stories.DialogStoriesCell;

/**
 * Значок призрака вместо статуса/звезды Premium рядом со своим именем, пока
 * включён режим призрака и локальный премиум. Только визуально: на сервер
 * ничего не отправляется, user.emoji_status не меняется - поэтому после
 * выключения режима оригинальные хуки Telegram сами возвращают прежний статус.
 */
public final class GhostStatusIcon {
    private static final int SIZE_DP = 20;

    // Один Drawable на каждое место отрисовки: у Drawable один callback, и при
    // повторных обновлениях тот же экземпляр не перезапускает анимацию.
    private static final Map<Object, Drawable> ICONS = new WeakHashMap<>();

    private GhostStatusIcon() {
    }

    private static boolean isEnabled() {
        return ni.shikatu.re_extera.hooks.HookInit.isActive && Settings.getLocalPremium() && Settings.getGhostModeEnabledGlobal();
    }

    private static Drawable icon(Object owner, Context context) {
        Drawable icon = ICONS.get(owner);
        if (icon == null) {
            int size = AndroidUtilities.dp(SIZE_DP);
            icon = DrawableUtils.resize(context.getResources(), context.getResources().getDrawable(R.drawable.ghost).mutate(), size, size);
            ICONS.put(owner, icon);
        }
        icon.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_profile_verifiedBackground), PorterDuff.Mode.SRC_IN));
        return icon;
    }

    private static Object getField(Class<?> clazz, Object obj, String name) throws ReflectiveOperationException {
        Field field = clazz.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(obj);
    }

    private static void apply(AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable target, Context context, boolean animated) {
        if (target == null || context == null) {
            return;
        }
        target.set(icon(target, context), animated);
        target.setParticles(false, animated);
    }

    /** Заставляет уже открытые экраны перерисовать статус после переключения режима призрака. */
    public static void refresh() {
        if (!Settings.getLocalPremium()) {
            return;
        }
        AndroidUtilities.runOnUIThread(new Runnable() {
            @Override
            public void run() {
                for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                    UserConfig config = UserConfig.getInstance(account);
                    if (!config.isClientActivated()) {
                        continue;
                    }
                    TLRPC.User user = config.getCurrentUser();
                    if (user != null) {
                        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.userEmojiStatusUpdated, user);
                    }
                }
            }
        });
    }

    /** DialogsActivity.updateStatus(User, boolean) - заголовок списка чатов. */
    public static class DialogsHook extends XC_MethodHook {
        @Override
        public void afterHookedMethod(MethodHookParam param) {
            if (!isEnabled() || ExteraConfig.getHideActionBarStatus()) {
                return;
            }
            try {
                DialogsActivity activity = (DialogsActivity) param.thisObject;
                apply((AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable) getField(DialogsActivity.class, activity, "statusDrawable"),
                        activity.getContext(), (Boolean) param.args[1]);
            } catch (Throwable e) {
                Main.log("GhostStatusIcon.DialogsHook: %s", e.getMessage());
            }
        }
    }

    /** DialogStoriesCell.updateStatus(User, boolean) - тот же заголовок, когда он нарисован поверх историй. */
    public static class StoriesHook extends XC_MethodHook {
        @Override
        public void afterHookedMethod(MethodHookParam param) {
            if (!isEnabled() || ExteraConfig.getHideActionBarStatus()) {
                return;
            }
            try {
                DialogStoriesCell cell = (DialogStoriesCell) param.thisObject;
                apply((AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable) getField(DialogStoriesCell.class, cell, "statusDrawable"),
                        cell.getContext(), (Boolean) param.args[1]);
            } catch (Throwable e) {
                Main.log("GhostStatusIcon.StoriesHook: %s", e.getMessage());
            }
        }
    }

    /** DrawerHeaderView.updateUserInfo(BadgeDTO) - шапка бокового меню. */
    public static class DrawerHook extends XC_MethodHook {
        @Override
        public void afterHookedMethod(MethodHookParam param) {
            if (!isEnabled()) {
                return;
            }
            try {
                DrawerHeaderView header = (DrawerHeaderView) param.thisObject;
                apply((AnimatedEmojiDrawable.SwapAnimatedEmojiDrawable) getField(DrawerHeaderView.class, header, "premiumStatusDrawable"),
                        header.getContext(), false);
            } catch (Throwable e) {
                Main.log("GhostStatusIcon.DrawerHook: %s", e.getMessage());
            }
        }
    }

    /** ProfileActivity.updateProfileData(boolean) - имя в своём профиле. */
    public static class ProfileHook extends XC_MethodHook {
        @Override
        public void afterHookedMethod(MethodHookParam param) {
            if (!isEnabled()) {
                return;
            }
            try {
                ProfileActivity activity = (ProfileActivity) param.thisObject;
                if (activity.getDialogId() != UserConfig.getInstance(activity.getCurrentAccount()).getClientUserId()) {
                    return;
                }
                SimpleTextView[] names = (SimpleTextView[]) getField(ProfileActivity.class, activity, "nameTextView");
                for (SimpleTextView name : names) {
                    if (name != null) {
                        name.setRightDrawable(icon(name, name.getContext()));
                    }
                }
            } catch (Throwable e) {
                Main.log("GhostStatusIcon.ProfileHook: %s", e.getMessage());
            }
        }
    }
}
