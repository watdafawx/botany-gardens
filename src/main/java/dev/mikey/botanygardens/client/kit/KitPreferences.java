package dev.mikey.botanygardens.client.kit;

import io.github.watdafawx.foxui.GuiKitTheme;

/** Keep theme and scale choices local to this mod. */
public final class KitPreferences {
    private KitPreferences() {}

    public static ThemeMode savedMode() {
        try {
            return ThemeMode.valueOf(KitScalePrefs.getString("theme", "AUTO"));
        } catch (IllegalArgumentException e) {
            return ThemeMode.AUTO;
        }
    }

    public static void saveMode(ThemeMode mode) {
        KitScalePrefs.setString("theme", mode.name());
    }

    public static GuiKitTheme load() {
        return load(savedMode());
    }

    public static GuiKitTheme load(ThemeMode mode) {
        return GuiKitTheme.load(GuiKitTheme.Mode.valueOf(mode.name()));
    }
}
