package com.onyx.darie.calin.gentleglowonyxboox.shortcut;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;

import com.onyx.darie.calin.gentleglowonyxboox.light.LightConfiguration;

import java.util.ArrayList;
import java.util.List;

/** Home screen shortcuts that apply one preset each. */
public class PresetShortcuts {
    private PresetShortcuts() {}

    /** Asks the launcher to pin a shortcut. Returns false if the launcher cannot. */
    public static boolean pin(Context context, int index, String name) {
        ShortcutManager manager = context.getSystemService(ShortcutManager.class);
        if (manager == null || !manager.isRequestPinShortcutSupported()) return false;
        return manager.requestPinShortcut(build(context, index, name), null);
    }

    /** Asks the launcher to pin the shortcut that follows the time of day and location. */
    public static boolean pinDefault(Context context) {
        ShortcutManager manager = context.getSystemService(ShortcutManager.class);
        if (manager == null || !manager.isRequestPinShortcutSupported()) return false;
        Intent intent = new Intent(context, ApplyPresetActivity.class)
                .setAction(Intent.ACTION_VIEW)
                .putExtra(ApplyPresetActivity.EXTRA_PRESET_INDEX, ApplyPresetActivity.DEFAULT_PRESET);
        return manager.requestPinShortcut(new ShortcutInfo.Builder(context, "default")
                .setShortLabel("Default")
                .setIcon(icon("\u2605"))
                .setIntent(intent)
                .build(), null);
    }

    /** Keeps the labels and icons of already pinned shortcuts in step with renamed presets. */
    public static void refresh(Context context, LightConfiguration[] presets) {
        ShortcutManager manager = context.getSystemService(ShortcutManager.class);
        if (manager == null) return;
        List<ShortcutInfo> shortcuts = new ArrayList<>();
        for (ShortcutInfo pinned : manager.getPinnedShortcuts()) {
            for (int index = 0; index < presets.length; index++) {
                if (pinned.getId().equals(id(index))) {
                    shortcuts.add(build(context, index, presets[index].name));
                }
            }
        }
        if (!shortcuts.isEmpty()) manager.updateShortcuts(shortcuts);
    }

    private static String id(int index) {
        return "preset_" + index;
    }

    private static ShortcutInfo build(Context context, int index, String name) {
        String label = name.trim().isEmpty() ? "Preset " + (index + 1) : name.trim();
        Intent intent = new Intent(context, ApplyPresetActivity.class)
                .setAction(Intent.ACTION_VIEW)
                .putExtra(ApplyPresetActivity.EXTRA_PRESET_INDEX, index);
        return new ShortcutInfo.Builder(context, id(index))
                .setShortLabel(label)
                .setIcon(icon(label))
                .setIntent(intent)
                .build();
    }

    /** A black disc with the preset's initial: readable on e-ink and distinct per preset. */
    private static Icon icon(String label) {
        final int size = 192;
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.BLACK);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(size * 0.55f);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        String initial = label.substring(0, label.offsetByCodePoints(0, 1)).toUpperCase();
        canvas.drawText(initial, size / 2f, size / 2f - (paint.ascent() + paint.descent()) / 2f, paint);
        return Icon.createWithBitmap(bitmap);
    }
}
