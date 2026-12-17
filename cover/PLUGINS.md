# Cover plugins

A plugin is an APK, written in Java or Kotlin, that the cover loads into its own process. It can:

- add pages, clock faces and quick panel tiles
- draw behind or over everything, or replace the whole cover
- change colors, fonts and the page transition
- draw notifications, music, the quick panel and the other built-in screens its own way
- react to notifications, keys, touches, battery and lock state

[kwsh](plugins/kwsh) is a demo plugin with four Kasane Teto clock faces in pixel art and its own version of every built-in screen. Build it with `scripts/build-plugin.sh cover/plugins/kwsh`.

## Your first plugin

Make a folder with two files. This one counts the glasses of water you had today. Tap to add one.

`water/AndroidManifest.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.example.water" android:versionCode="1" android:versionName="1.0">
    <application android:label="Water">
        <meta-data android:name="dev.kotwicha.zflip3.plugin" android:value=".WaterPlugin" />
    </application>
</manifest>
```

`water/WaterPlugin.java`

```java
package com.example.water;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import dev.kotwicha.zflip3.plugin.Cover;
import dev.kotwicha.zflip3.plugin.CoverPage;
import dev.kotwicha.zflip3.plugin.CoverPlugin;

import java.time.LocalDate;

public final class WaterPlugin extends CoverPlugin {
    @Override
    public void onLoad(Cover cover) {
        cover.addPage(new CoverPage("water", "Water") {
            @Override
            public View onCreateView(Context context) {
                TextView view = new TextView(context);
                view.setGravity(Gravity.CENTER);
                view.setTextSize(44);
                view.setTextColor(Color.WHITE);
                view.setOnClickListener(tapped -> {
                    cover.settings().edit().putInt(today(), glasses() + 1).apply();
                    onShown(view);
                });
                onShown(view);
                return view;
            }

            @Override
            public void onShown(View view) {
                ((TextView) view).setText(glasses() == 1 ? "1 glass" : glasses() + " glasses");
            }

            private String today() {
                return LocalDate.now().toString();
            }

            private int glasses() {
                return cover.settings().getInt(today(), 0);
            }
        });
    }
}
```

Build and install it:

```sh
scripts/setup-toolchain.sh
scripts/build-plugin.sh path/to/water
adb install -r dist/plugins/water.apk
```

Open Flip3 Cover in the app drawer and turn the plugin on. Its page is added after your widgets.

After that, `adb install -r` is enough: the cover reloads the plugin right away. Messages from `cover.log()` and errors are in `adb logcat -s Flip3Cover`.

## Building

`build-plugin.sh` compiles every `.java` and `.kt` file in the folder. `res/`, `assets/` and jars in `libs/` are used if they're there. Kotlin needs `kotlinc` on your `PATH`.

With Gradle or Android Studio, add `dist/flip3-cover-plugin-api.jar` as `compileOnly`. `build-cover.sh` creates it.

## What you can add

Register these in `onLoad` or any time later. Passing `null` to a `set` method removes what you set.

| Call | What it does |
|---|---|
| `addPage(CoverPage)` | A page you swipe to. The user can move or remove it like a widget |
| `addClock(CoverClock)` | A clock face. The first one is shown when the plugin is turned on, and the user picks the others by holding the clock. `onColorChanged` gives you the chosen color. Return a drawable from `notificationIndicator` or `musicIndicator` to replace the dot on the left or the music icon on the right |
| `addTile(CoverTile)` | A quick panel button. Call `refreshTiles()` when its state changes |
| `setBackground(CoverView)` | Drawn behind the pages |
| `setForeground(CoverView)` | Drawn over everything |
| `setContent(CoverView)` | Replaces the whole cover |
| `setStyle(CoverStyle)` | Colors, fonts and outlines. Fields you leave `null` keep their normal value. See [Style](#style) |
| `setSkin(CoverSkin)` | Your own version of the built-in screens. See [Skin](#skin) |
| `setTransition(CoverTransition)` | Moves, scales or fades pages while swiping. `offset` is 0 in the middle, -1 and 1 at the sides |

Create views with the `Context` you get in `onCreateView`. The cover is 512x260 and one dp is one pixel. `onShown` and `onHidden` tell you when to start and stop timers and animations.

Swiping changes the page and holding opens the widget editor. If a view needs those gestures itself, call `getParent().requestDisallowInterceptTouchEvent(true)` when it's touched.

Return `true` from `hideWhenLocked()` to hide a page while the phone is locked.

## Style

Set these fields on a `CoverStyle` and pass it to `setStyle`:

| Field | What it changes |
|---|---|
| `background`, `panel`, `editor` | Backgrounds of the pages, the quick panel and the widget editor |
| `text`, `dimText` | Main text and icons, and secondary ones like times and the previous and next buttons |
| `card`, `button`, `accent` | Notification cards, buttons, and highlights such as the notification dot |
| `tileOn`, `tileOff` | Quick panel buttons |
| `iconCircle` | The circle behind notification icons. Normally it has the app's color |
| `barFill`, `barTrack` | Brightness and volume bars |
| `dotOff` | Page dots that aren't selected |
| `outline`, `lineWidth` | A border around cards, buttons and bars, and how thick it and other lines are |
| `ripple` | The color that shows while something is pressed |
| `clockColors` | The colors you can pick for a clock |
| `clockFont`, `textFont` | Fonts |

## Skin

With `setSkin` you draw the built-in screens yourself. The cover still handles swiping, scrolling, replies, media and toggles. Extend `CoverSkin` and override the parts you want. A method that returns `null` or crashes leaves the normal one.

| Method | What you draw |
|---|---|
| `pageBackground` | Background of the notification page and the quick panel |
| `notificationCard`, `noNotifications` | The notification list |
| `notificationDetails` | An open notification, with its buttons and replies |
| `notificationPopup`, `notificationAlert` | A new notification at the top of the screen, and the full screen one that wakes the cover |
| `music` | The music page. `CoverMusic` has the song and the controls, and `onChange` tells you when to redraw |
| `alarm`, `schedule` | The alarm page (`alarm` is `null` when none is set for the next 24 hours) and today's events |
| `addWidget`, `locked` | The "Add widget" page, and what covers a widget while the phone is locked |
| `tile`, `brightness` | Quick panel buttons (118x118) and the brightness screen |
| `volume`, `onVolumeChanged` | The volume bar and its updates |
| `pageDot`, `pageDotsOnTop` | Page dots, and whether they show at the top of the screen instead of the bottom |
| `widgetCard`, `previewFrame`, `previewScale`, `colorDot` | Cards, clock and widget previews, and colors in the editors |
| `icon`, `button`, `label` | Icons, buttons and text in the editors, and "Clear all" |

If two plugins have a skin, the one turned on last is used.

## What you can react to

Override these in your `CoverPlugin`:

- `onCoverShown`, `onCoverHidden`, `onPageChanged`, `onLockChanged`, `onBatteryChanged`
- `onNotificationPosted`, `onNotificationRemoved`
- `onNotificationAlert`: return `true` to show the notification your own way instead of the normal popup
- `onKey`: volume keys while the cover is on. Return `true` to keep the key
- `onTouch`: every touch. Return `true` to take over the gesture
- `onUnload`: undo what you registered outside of `Cover`, such as receivers and listeners

## What you can control

`Cover` also has `showPage`, `openPanel`, `closePanel`, `wake`, `sleep`, `keepAwake`, `setBrightness`, `setWifi`, `setBluetooth`, `setAirplaneMode`, `openOnMainScreen`, `notifications`, `dismiss` and `mediaSessions`.

Check `isContentHidden(notification)` before showing a notification's text on a locked phone.

`context()` has your resources and your own storage, `settings()` is a ready `SharedPreferences`. `hostContext()` is the cover app itself.

## Settings screen

Add an activity for `android.intent.action.APPLICATION_PREFERENCES` and the Flip3 Cover app links to it. That activity runs in your app's own process and can't see `settings()`. Send the values in a broadcast to a receiver you register in `onLoad`.

## Rules

- A plugin has the cover's permissions, not its own: notifications, calendar, media and internet. Permissions in your manifest don't add any.
- Everything runs on the main thread. Do slow work on your own thread.
- A crash restarts the cover. A plugin that fails twice within five minutes is turned off, and the error is shown in the Flip3 Cover app.
- Plugins are turned on for each Android user separately.
- Uninstalling a plugin turns it off and deletes its data.
