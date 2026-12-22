package ni.shikatu.re_extera.hooks.messagescontroller;

import de.robv.android.xposed.XC_MethodHook;
import java.util.ArrayList;
import ni.shikatu.re_extera.Main;
import ni.shikatu.re_extera.db.ReExteraDb;
import ni.shikatu.re_extera.settings.Settings;
import ni.shikatu.re_extera.utils.AccountUtils;
import ni.shikatu.re_extera.utils.MessageUtils;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_update;

/**
 * MessagesController.processUpdateArray: сюда приходят и живые апдейты, и getDifference.
 * Старую версию читаем синхронно, пока Telegram не успел перезаписать её в базе.
 */
public class SaveEdits extends XC_MethodHook {
    @Override
    public void beforeHookedMethod(MethodHookParam param) {
        if (!Settings.getSaveEditedMessages() || !(param.args[0] instanceof ArrayList)) {
            return;
        }
        int account = AccountUtils.getCurrentAccount(param.thisObject);
        for (Object update : (ArrayList<?>) param.args[0]) {
            try {
                if (update instanceof TL_update.TL_updateEditMessage) {
                    save(account, ((TL_update.TL_updateEditMessage) update).message);
                } else if (update instanceof TL_update.TL_updateEditChannelMessage) {
                    save(account, ((TL_update.TL_updateEditChannelMessage) update).message);
                }
            } catch (Throwable e) {
                Main.log("SaveEdits: %s", e.getMessage());
            }
        }
    }

    private void save(int account, final TLRPC.Message message) {
        final long did = MessageUtils.getDialogIdFromMessage(message);
        if (!Settings.getSaveBotChats()) {
            TLRPC.User user = MessagesController.getInstance(account).getUser(did);
            if (user != null && user.bot) {
                return;
            }
        }
        final TLRPC.Message old = MessagesStorage.getInstance(account).getMessage(did, message.id);
        // Реакции и счётчики тоже приходят как "edit", их пропускаем.
        if (old == null || same(old, message) || (old.out && !Settings.getSaveSelfEdits())) {
            return;
        }
        final ReExteraDb db = ReExteraDb.get();
        db.postToDbThread(() -> {
            ArrayList<TLRPC.Message> versions = db.listVersionsOfEditedMessage(did, message.id);
            if (versions.isEmpty()) {
                db.lambda$saveOriginalMessageAsync$2(did, message.id, old);
            } else if (same(versions.get(versions.size() - 1), message)) {
                return;
            }
            db.lambda$saveNewVersionMessageAsync$3(did, message.id, message);
        });
    }

    private static boolean same(TLRPC.Message a, TLRPC.Message b) {
        return String.valueOf(a.message).equals(String.valueOf(b.message)) && mediaId(a) == mediaId(b);
    }

    private static long mediaId(TLRPC.Message m) {
        if (m.media == null) {
            return 0;
        }
        if (m.media.photo != null) {
            return m.media.photo.id;
        }
        return m.media.document != null ? m.media.document.id : 0;
    }
}
