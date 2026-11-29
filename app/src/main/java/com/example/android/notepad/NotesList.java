package com.example.android.notepad;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Main NotesList Activity displaying notes with timestamps, real-time title/content search,
 * category filter chips, sorting, grid/list layout toggle, theme settings, and JSON backup/restore.
 */
public class NotesList extends AppCompatActivity implements NoteAdapter.OnNoteInteractionListener {

    private static final String[] PROJECTION = new String[] {
            NotePad.Notes._ID,
            NotePad.Notes.COLUMN_NAME_TITLE,
            NotePad.Notes.COLUMN_NAME_NOTE,
            NotePad.Notes.COLUMN_NAME_CREATE_DATE,
            NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE,
            NotePad.Notes.COLUMN_NAME_COLOR,
            NotePad.Notes.COLUMN_NAME_CATEGORY,
            NotePad.Notes.COLUMN_NAME_PINNED
    };

    private RecyclerView mRecyclerView;
    private NoteAdapter mAdapter;
    private EditText mSearchEditText;
    private ImageView mClearSearchButton;
    private ChipGroup mCategoryChipGroup;
    private TextView mNoteCountView;
    private TextView mEmptyStateView;

    private String mCurrentQuery = "";
    private String mCurrentCategory = NoteConstants.CATEGORY_ALL;
    private String mCurrentSortOrder;
    private boolean mIsGridMode;

    /**
     * The notes directory URI this screen lists. It is resolved from the incoming intent but kept
     * in a field instead of being written back into {@link #getIntent()}: mutating the launch
     * intent would change the activity identity (and breaks ActivityScenario in tests).
     */
    private Uri mContentUri;

    private final ActivityResultLauncher<String> mBackupLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (uri != null) {
                    int count = NoteBackupHelper.exportAllNotesToJsonUri(this, uri);
                    if (count >= 0) {
                        Toast.makeText(this, "已成功备份 " + count + " 条笔记", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "备份失败，请重试", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    private final ActivityResultLauncher<String[]> mRestoreLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    int count = NoteBackupHelper.restoreNotesFromJsonUri(this, uri);
                    if (count >= 0) {
                        Toast.makeText(this, "已成功恢复 " + count + " 条笔记", Toast.LENGTH_SHORT).show();
                        loadNotes();
                    } else {
                        Toast.makeText(this, "恢复失败：无效的备份文件", Toast.LENGTH_SHORT).show();
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(NoteConstants.getThemeMode(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notes_list);

        Uri data = getIntent().getData();
        mContentUri = data != null ? data : NotePad.Notes.CONTENT_URI;

        mCurrentSortOrder = NoteConstants.getSortOrder(this);
        mIsGridMode = NoteConstants.isGridMode(this);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        View appBarLayout = findViewById(R.id.app_bar_layout);
        mRecyclerView = findViewById(R.id.recycler_notes);
        mSearchEditText = findViewById(R.id.et_search);
        mClearSearchButton = findViewById(R.id.iv_clear_search);
        mCategoryChipGroup = findViewById(R.id.chip_group_categories);
        mNoteCountView = findViewById(R.id.tv_note_count);
        mEmptyStateView = findViewById(R.id.tv_empty_state);
        FloatingActionButton fabAdd = findViewById(R.id.fab_add_note);

        // Handle Android 15+ edge-to-edge status bar & navigation bar insets
        final int fabBaseMargin = (int) (20 * getResources().getDisplayMetrics().density);
        final int recyclerBaseBottom = mRecyclerView.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            appBarLayout.setPadding(bars.left, bars.top, bars.right, 0);
            mRecyclerView.setPadding(
                    mRecyclerView.getPaddingLeft(),
                    mRecyclerView.getPaddingTop(),
                    mRecyclerView.getPaddingRight(),
                    recyclerBaseBottom + bars.bottom);
            android.view.ViewGroup.MarginLayoutParams lp =
                    (android.view.ViewGroup.MarginLayoutParams) fabAdd.getLayoutParams();
            lp.bottomMargin = fabBaseMargin + bars.bottom;
            lp.rightMargin = fabBaseMargin + bars.right;
            fabAdd.setLayoutParams(lp);
            return windowInsets;
        });

        mAdapter = new NoteAdapter(this, this);
        applyLayoutManager();
        mRecyclerView.setAdapter(mAdapter);

        setupSearchBar();
        setupCategoryChips();

        fabAdd.setOnClickListener(v ->
                startActivity(new Intent(Intent.ACTION_INSERT, mContentUri)));

        seedSampleNotesIfFirstLaunch();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadNotes();
    }

    private void applyLayoutManager() {
        if (mIsGridMode) {
            mRecyclerView.setLayoutManager(
                    new StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL));
        } else {
            mRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        }
        mAdapter.setGridMode(mIsGridMode);
    }

    private void setupSearchBar() {
        mSearchEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                mCurrentQuery = s != null ? s.toString().trim() : "";
                mClearSearchButton.setVisibility(
                        TextUtils.isEmpty(mCurrentQuery) ? View.GONE : View.VISIBLE);
                loadNotes();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        mClearSearchButton.setOnClickListener(v -> mSearchEditText.setText(""));
    }

    private void setupCategoryChips() {
        mCategoryChipGroup.removeAllViews();
        for (int i = 0; i < NoteConstants.FILTER_CATEGORIES.length; i++) {
            final String category = NoteConstants.FILTER_CATEGORIES[i];
            Chip chip = new Chip(this);
            chip.setText(category);
            chip.setCheckable(true);
            chip.setClickable(true);
            chip.setCheckedIconVisible(false);
            if (i == 0) {
                chip.setChecked(true);
            }
            chip.setOnClickListener(v -> {
                mCurrentCategory = category;
                loadNotes();
            });
            mCategoryChipGroup.addView(chip);
        }
    }

    /**
     * Queries the NotePadProvider with the active search keyword (matching title or content),
     * active category filter, and selected sort order.
     */
    private void loadNotes() {
        StringBuilder selection = new StringBuilder();
        List<String> args = new ArrayList<>();

        if (!NoteConstants.CATEGORY_ALL.equals(mCurrentCategory)) {
            selection.append(NotePad.Notes.COLUMN_NAME_CATEGORY).append(" = ?");
            args.add(mCurrentCategory);
        }

        if (!TextUtils.isEmpty(mCurrentQuery)) {
            if (selection.length() > 0) {
                selection.append(" AND ");
            }
            selection.append("(")
                    .append(NotePad.Notes.COLUMN_NAME_TITLE).append(" LIKE ? OR ")
                    .append(NotePad.Notes.COLUMN_NAME_NOTE).append(" LIKE ?)");
            String likeArg = "%" + mCurrentQuery + "%";
            args.add(likeArg);
            args.add(likeArg);
        }

        String where = selection.length() > 0 ? selection.toString() : null;
        String[] whereArgs = args.isEmpty() ? null : args.toArray(new String[0]);

        List<NoteItem> items = new ArrayList<>();
        try (Cursor cursor = getContentResolver().query(
                mContentUri,
                PROJECTION,
                where,
                whereArgs,
                mCurrentSortOrder
        )) {
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    long id = cursor.getLong(0);
                    String title = cursor.getString(1);
                    String content = cursor.getString(2);
                    long created = cursor.getLong(3);
                    long modified = cursor.getLong(4);
                    int color = cursor.getInt(5);
                    String category = cursor.getString(6);
                    boolean pinned = cursor.getInt(7) == 1;
                    items.add(new NoteItem(id, title, content, created, modified, color, category, pinned));
                }
            }
        }

        mAdapter.setNotes(items, mCurrentQuery);

        String countText = NoteConstants.CATEGORY_ALL.equals(mCurrentCategory)
                ? "共 " + items.size() + " 条笔记"
                : mCurrentCategory + " · 共 " + items.size() + " 条笔记";
        mNoteCountView.setText(countText);

        if (items.isEmpty()) {
            mEmptyStateView.setVisibility(View.VISIBLE);
            mEmptyStateView.setText(
                    TextUtils.isEmpty(mCurrentQuery) && NoteConstants.CATEGORY_ALL.equals(mCurrentCategory)
                            ? R.string.empty_notes
                            : R.string.empty_search);
        } else {
            mEmptyStateView.setVisibility(View.GONE);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.list_options_menu, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem toggleItem = menu.findItem(R.id.menu_view_toggle);
        if (toggleItem != null) {
            toggleItem.setIcon(mIsGridMode ? R.drawable.ic_view_list : R.drawable.ic_view_grid);
            toggleItem.setTitle(mIsGridMode ? "列表视图" : "网格视图");
        }

        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        MenuItem pasteItem = menu.findItem(R.id.menu_paste);
        if (pasteItem != null) {
            pasteItem.setEnabled(clipboard != null && clipboard.hasPrimaryClip());
        }
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.menu_view_toggle) {
            mIsGridMode = !mIsGridMode;
            NoteConstants.setGridMode(this, mIsGridMode);
            applyLayoutManager();
            invalidateOptionsMenu();
            return true;
        } else if (id == R.id.menu_sort) {
            showSortDialog();
            return true;
        } else if (id == R.id.menu_theme) {
            showThemeDialog();
            return true;
        } else if (id == R.id.menu_font_size) {
            showFontSizeDialog();
            return true;
        } else if (id == R.id.menu_backup) {
            String timestamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(new Date());
            mBackupLauncher.launch("NotePad_Backup_" + timestamp + ".json");
            return true;
        } else if (id == R.id.menu_restore) {
            mRestoreLauncher.launch(new String[] {"application/json", "text/plain", "*/*"});
            return true;
        } else if (id == R.id.menu_paste) {
            startActivity(new Intent(Intent.ACTION_PASTE, mContentUri));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showSortDialog() {
        int checkedIndex = 0;
        for (int i = 0; i < NoteConstants.SORT_VALUES.length; i++) {
            if (NoteConstants.SORT_VALUES[i].equals(mCurrentSortOrder)) {
                checkedIndex = i;
                break;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("选择排序方式")
                .setSingleChoiceItems(NoteConstants.SORT_LABELS, checkedIndex, (dialog, which) -> {
                    mCurrentSortOrder = NoteConstants.SORT_VALUES[which];
                    NoteConstants.setSortOrder(this, mCurrentSortOrder);
                    loadNotes();
                    dialog.dismiss();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showThemeDialog() {
        final String[] labels = new String[] {"跟随系统", "浅色模式", "深色模式"};
        final int[] modes = new int[] {
                AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
                AppCompatDelegate.MODE_NIGHT_NO,
                AppCompatDelegate.MODE_NIGHT_YES
        };
        int currentMode = NoteConstants.getThemeMode(this);
        int checkedIndex = 0;
        for (int i = 0; i < modes.length; i++) {
            if (modes[i] == currentMode) {
                checkedIndex = i;
                break;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("主题设置")
                .setSingleChoiceItems(labels, checkedIndex, (dialog, which) -> {
                    NoteConstants.setThemeMode(this, modes[which]);
                    dialog.dismiss();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showFontSizeDialog() {
        final String[] labels = new String[] {"小号 (16sp)", "标准 (18sp)", "大号 (22sp)"};
        final int[] sizes = new int[] {
                NoteConstants.FONT_SMALL,
                NoteConstants.FONT_MEDIUM,
                NoteConstants.FONT_LARGE
        };
        int currentSize = NoteConstants.getEditorFontSize(this);
        int checkedIndex = 1;
        for (int i = 0; i < sizes.length; i++) {
            if (sizes[i] == currentSize) {
                checkedIndex = i;
                break;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("编辑器字体大小")
                .setSingleChoiceItems(labels, checkedIndex, (dialog, which) -> {
                    NoteConstants.setEditorFontSize(this, sizes[which]);
                    Toast.makeText(this, "已设置为 " + labels[which], Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    @Override
    public void onNoteClick(NoteItem item) {
        Uri uri = ContentUris.withAppendedId(mContentUri, item.id);
        String action = getIntent().getAction();
        if (Intent.ACTION_PICK.equals(action) || Intent.ACTION_GET_CONTENT.equals(action)) {
            setResult(RESULT_OK, new Intent().setData(uri));
            finish();
        } else {
            startActivity(new Intent(Intent.ACTION_EDIT, uri));
        }
    }

    @Override
    public void onNoteLongClick(NoteItem item) {
        Uri noteUri = ContentUris.withAppendedId(mContentUri, item.id);
        String pinLabel = item.pinned ? "取消置顶" : "置顶笔记";
        String[] actions = new String[] {
                pinLabel,
                "更换背景色",
                "修改分类",
                "分享笔记",
                "复制到剪贴板",
                "删除笔记"
        };

        new AlertDialog.Builder(this)
                .setTitle(TextUtils.isEmpty(item.title) ? "笔记操作" : item.title)
                .setItems(actions, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            ContentValues pinValues = new ContentValues();
                            pinValues.put(NotePad.Notes.COLUMN_NAME_PINNED, item.pinned ? 0 : 1);
                            getContentResolver().update(noteUri, pinValues, null, null);
                            loadNotes();
                            break;
                        case 1:
                            ColorPickerDialog.show(this, item.color, colorIndex -> {
                                ContentValues colorValues = new ContentValues();
                                colorValues.put(NotePad.Notes.COLUMN_NAME_COLOR, colorIndex);
                                getContentResolver().update(noteUri, colorValues, null, null);
                                loadNotes();
                            });
                            break;
                        case 2:
                            showCategoryPickerForNote(noteUri, item.category);
                            break;
                        case 3:
                            NoteBackupHelper.shareNoteAsText(
                                    this, item.title, item.content, item.category, item.modified);
                            break;
                        case 4:
                            ClipboardManager clipboard =
                                    (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                            if (clipboard != null) {
                                clipboard.setPrimaryClip(ClipData.newUri(getContentResolver(), "Note", noteUri));
                                Toast.makeText(this, "已复制到剪贴板", Toast.LENGTH_SHORT).show();
                            }
                            break;
                        case 5:
                            new AlertDialog.Builder(this)
                                    .setTitle("确认删除")
                                    .setMessage("确定要删除这条笔记吗？此操作无法撤销。")
                                    .setPositiveButton("删除", (d, w) -> {
                                        getContentResolver().delete(noteUri, null, null);
                                        loadNotes();
                                    })
                                    .setNegativeButton("取消", null)
                                    .show();
                            break;
                    }
                })
                .show();
    }

    private void showCategoryPickerForNote(Uri noteUri, String currentCategory) {
        int checked = 0;
        for (int i = 0; i < NoteConstants.NOTE_CATEGORIES.length; i++) {
            if (NoteConstants.NOTE_CATEGORIES[i].equals(currentCategory)) {
                checked = i;
                break;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("选择笔记分类")
                .setSingleChoiceItems(NoteConstants.NOTE_CATEGORIES, checked, (dialog, which) -> {
                    ContentValues values = new ContentValues();
                    values.put(NotePad.Notes.COLUMN_NAME_CATEGORY, NoteConstants.NOTE_CATEGORIES[which]);
                    getContentResolver().update(noteUri, values, null, null);
                    loadNotes();
                    dialog.dismiss();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void seedSampleNotesIfFirstLaunch() {
        if (NoteConstants.isSampleSeeded(this)) {
            return;
        }
        try (Cursor c = getContentResolver().query(
                NotePad.Notes.CONTENT_URI, new String[] { NotePad.Notes._ID }, null, null, null)) {
            if (c != null && c.getCount() > 0) {
                NoteConstants.setSampleSeeded(this, true);
                return;
            }
        }

        long now = System.currentTimeMillis();
        insertSampleNote(
                "移动软件开发期中实验清单",
                "☑ 1. 笔记列表显示格式化时间戳\n☑ 2. 实现按标题和内容实时搜索\n☑ 3. UI美化（卡片视图、深色模式、8种背景色）\n☑ 4. 笔记分类标签与排序置顶\n☑ 5. 笔记导出TXT与JSON备份恢复",
                now - 1000L * 60 * 10, 1, "学习", 1);
        insertSampleNote(
                "Android ContentProvider 学习笔记",
                "ContentProvider 是 Android 四大组件之一，用于在不同应用间共享结构化数据。本应用通过 NotePadProvider 封装 SQLite 数据库，支持增删改查及 URI 通知刷新机制。",
                now - 1000L * 60 * 65, 5, "学习", 0);
        insertSampleNote(
                "本周待办事项",
                "☐ 整理实验报告与运行截图\n☐ 提交 GitHub 仓库并完善 README.md\n☑ 配置 Gradle 编译环境\n☐ 复习 Android Activity 生命周期",
                now - 1000L * 60 * 180, 6, "待办", 0);
        insertSampleNote(
                "读书摘录与灵感",
                "好的软件设计应当兼顾实用性与简洁美感。卡片式布局配合柔和的色彩区分，可以让信息层次一目了然。",
                now - 1000L * 60 * 60 * 24, 3, "灵感", 0);

        NoteConstants.setSampleSeeded(this, true);
    }

    private void insertSampleNote(String title, String content, long time, int color, String category, int pinned) {
        ContentValues values = new ContentValues();
        values.put(NotePad.Notes.COLUMN_NAME_TITLE, title);
        values.put(NotePad.Notes.COLUMN_NAME_NOTE, content);
        values.put(NotePad.Notes.COLUMN_NAME_CREATE_DATE, time);
        values.put(NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE, time);
        values.put(NotePad.Notes.COLUMN_NAME_COLOR, color);
        values.put(NotePad.Notes.COLUMN_NAME_CATEGORY, category);
        values.put(NotePad.Notes.COLUMN_NAME_PINNED, pinned);
        getContentResolver().insert(NotePad.Notes.CONTENT_URI, values);
    }
}
