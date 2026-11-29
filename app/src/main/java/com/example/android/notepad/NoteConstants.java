package com.example.android.notepad;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Shared constants, preferences, color palette, categories, and formatting utilities.
 */
public final class NoteConstants {

    private static final String PREFS_NAME = "notepad_prefs";
    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_SORT_ORDER = "sort_order";
    private static final String KEY_GRID_MODE = "grid_mode";
    private static final String KEY_FONT_SIZE = "font_size";
    private static final String KEY_SEEDED = "sample_notes_seeded";

    public static final String CATEGORY_ALL = "全部";
    public static final String CATEGORY_DEFAULT = "默认";

    public static final String[] FILTER_CATEGORIES = new String[] {
            CATEGORY_ALL, "默认", "学习", "工作", "生活", "灵感", "待办"
    };

    public static final String[] NOTE_CATEGORIES = new String[] {
            "默认", "学习", "工作", "生活", "灵感", "待办"
    };

    public static final int[] NOTE_COLOR_RES_IDS = new int[] {
            R.color.note_color_default,
            R.color.note_color_yellow,
            R.color.note_color_peach,
            R.color.note_color_pink,
            R.color.note_color_lavender,
            R.color.note_color_blue,
            R.color.note_color_mint,
            R.color.note_color_teal
    };

    public static final String[] NOTE_COLOR_NAMES = new String[] {
            "默认白", "暖鹅黄", "浅蜜桃", "樱花粉", "薰衣草", "晴空蓝", "薄荷绿", "青瓷色"
    };

    public static final String SORT_MODIFIED_DESC = "pinned DESC, modified DESC";
    public static final String SORT_MODIFIED_ASC = "pinned DESC, modified ASC";
    public static final String SORT_CREATED_DESC = "pinned DESC, created DESC";
    public static final String SORT_TITLE_ASC = "pinned DESC, title COLLATE LOCALIZED ASC";
    public static final String SORT_COLOR_ASC = "pinned DESC, color ASC, modified DESC";

    public static final String[] SORT_LABELS = new String[] {
            "按修改时间（最新优先）",
            "按修改时间（最早优先）",
            "按创建时间（最新优先）",
            "按笔记标题（A - Z）",
            "按背景颜色分类"
    };

    public static final String[] SORT_VALUES = new String[] {
            SORT_MODIFIED_DESC,
            SORT_MODIFIED_ASC,
            SORT_CREATED_DESC,
            SORT_TITLE_ASC,
            SORT_COLOR_ASC
    };

    public static final int FONT_SMALL = 16;
    public static final int FONT_MEDIUM = 18;
    public static final int FONT_LARGE = 22;

    private NoteConstants() {}

    public static int getNoteColor(Context context, int colorIndex) {
        if (colorIndex < 0 || colorIndex >= NOTE_COLOR_RES_IDS.length) {
            colorIndex = 0;
        }
        return ContextCompat.getColor(context, NOTE_COLOR_RES_IDS[colorIndex]);
    }

    public static String formatTimestamp(long millis) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
        return sdf.format(new Date(millis));
    }

    private static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static int getThemeMode(Context context) {
        return getPrefs(context).getInt(KEY_THEME_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    public static void setThemeMode(Context context, int mode) {
        getPrefs(context).edit().putInt(KEY_THEME_MODE, mode).apply();
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    public static String getSortOrder(Context context) {
        return getPrefs(context).getString(KEY_SORT_ORDER, SORT_MODIFIED_DESC);
    }

    public static void setSortOrder(Context context, String sortOrder) {
        getPrefs(context).edit().putString(KEY_SORT_ORDER, sortOrder).apply();
    }

    public static boolean isGridMode(Context context) {
        return getPrefs(context).getBoolean(KEY_GRID_MODE, false);
    }

    public static void setGridMode(Context context, boolean gridMode) {
        getPrefs(context).edit().putBoolean(KEY_GRID_MODE, gridMode).apply();
    }

    public static int getEditorFontSize(Context context) {
        return getPrefs(context).getInt(KEY_FONT_SIZE, FONT_MEDIUM);
    }

    public static void setEditorFontSize(Context context, int sp) {
        getPrefs(context).edit().putInt(KEY_FONT_SIZE, sp).apply();
    }

    public static boolean isSampleSeeded(Context context) {
        return getPrefs(context).getBoolean(KEY_SEEDED, false);
    }

    public static void setSampleSeeded(Context context, boolean seeded) {
        getPrefs(context).edit().putBoolean(KEY_SEEDED, seeded).apply();
    }
}
