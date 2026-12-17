package dev.kotwicha.kwsh;

import dev.kotwicha.zflip3.plugin.CoverIcon;

final class Icons {
    private Icons() {
    }

    static Sprite of(CoverIcon icon) {
        return switch (icon) {
            case BACK -> Sprite.BACK;
            case REMOVE -> Sprite.MINUS;
            case WIFI -> Sprite.WIFI;
            case SOUND -> Sprite.SOUND;
            case MUTE -> Sprite.SOUND.slashed();
            case VIBRATE, RINGER_VIBRATE -> Sprite.VIBRATE;
            case BLUETOOTH -> Sprite.BLUETOOTH;
            case AIRPLANE -> Sprite.AIRPLANE;
            case FLASHLIGHT -> Sprite.TORCH;
            case BRIGHTNESS -> Sprite.SUN;
            case MEDIA -> Sprite.SONG;
            case MEDIA_MUTE -> Sprite.SONG.slashed();
            case RINGER -> Sprite.BELL;
            case RINGER_MUTE -> Sprite.BELL.slashed();
            case CALL -> Sprite.CALL;
        };
    }
}
