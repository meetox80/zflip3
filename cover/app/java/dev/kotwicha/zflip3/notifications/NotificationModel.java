package dev.kotwicha.zflip3.notifications;

import android.app.Notification;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.service.notification.StatusBarNotification;

import dev.kotwicha.zflip3.plugin.CoverNotification;
import dev.kotwicha.zflip3.ui.Profiles;

import java.util.List;

final class NotificationModel implements CoverNotification {
    private static final int BADGE_SIZE = 52;

    private final Context context;
    private final StatusBarNotification item;
    private final Notification notification;
    private final boolean hidden;
    private final Notification.Action replyAction;
    private final Runnable onClose;

    NotificationModel(Context context, StatusBarNotification item, Runnable onClose) {
        this.context = context;
        this.item = item;
        this.onClose = onClose;
        notification = item.getNotification();
        hidden = CoverNotificationListener.shouldHideContent(item);
        replyAction = hidden ? null : NotificationPage.replyAction(notification);
    }

    @Override
    public StatusBarNotification source() {
        return item;
    }

    @Override
    public CharSequence app() {
        return CoverNotificationListener.appLabel(context, item);
    }

    @Override
    public CharSequence title() {
        return NotificationPage.title(context, item, hidden);
    }

    @Override
    public CharSequence preview() {
        return NotificationPage.preview(item, hidden);
    }

    @Override
    public CharSequence text() {
        return NotificationPage.body(item, hidden);
    }

    @Override
    public Drawable icon() {
        Icon small = notification.getSmallIcon();
        return small == null ? null : Profiles.loadIcon(context, small, item.getPackageName(), item.getUser());
    }

    @Override
    public Drawable badge() {
        return Profiles.badge(context, item.getUser(), BADGE_SIZE);
    }

    @Override
    public Bitmap picture() {
        return NotificationPage.picture(item, hidden);
    }

    @Override
    public long time() {
        return NotificationPage.time(item);
    }

    @Override
    public boolean isSilent() {
        return CoverNotificationListener.isSilent(item);
    }

    @Override
    public boolean canOpen() {
        return notification.contentIntent != null;
    }

    @Override
    public boolean open() {
        return canOpen() && NotificationPage.openOnPhone(context, notification.contentIntent);
    }

    @Override
    public boolean canClear() {
        return item.isClearable();
    }

    @Override
    public void clear() {
        CoverNotificationListener.dismiss(item);
        close();
    }

    @Override
    public List<String> replies() {
        return replyAction == null ? List.of() : NotificationPage.QUICK_REPLIES;
    }

    @Override
    public boolean reply(CharSequence text) {
        if (replyAction == null || !NotificationPage.sendReply(context, replyAction, text)) {
            return false;
        }
        clear();
        return true;
    }

    @Override
    public void close() {
        onClose.run();
    }
}
