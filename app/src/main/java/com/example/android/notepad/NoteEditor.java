package com.example.android.notepad;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.AppCompatEditText;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Enhanced NoteEditor Activity supporting inline title editing, pastel background colors,
 * category tagging, pinning, live character count, to-do checklist items, and TXT export/share.
 */
public class NoteEditor extends AppCompatActivity {

    private static final String TAG = "NoteEditor";

    private static final String[] PROJECTION = new String[] {
            NotePad.Notes._ID,
            NotePad.Notes.COLUMN_NAME_TITLE,
            NotePad.Notes.COLUMN_NAME_NOTE,
            NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE,
            NotePad.Notes.COLUMN_NAME_COLOR,
            NotePad.Notes.COLUMN_NAME_CATEGORY,
            NotePad.Notes.COLUMN_NAME_PINNED
    };

    private static final String ORIGINAL_CONTENT = "origContent";
    private static final String ORIGINAL_TITLE = "origTitle";

    private static final int STATE_EDIT = 0;
    private static final int STATE_INSERT = 1;

    private int mState;
    private Uri mUri;
    private View mRootView;
    private EditText mTitleEdit;
    private EditText mText;
    private TextView mCategoryView;
    private TextView mTimeView;
    private TextView mWordCountView;

    private String mOriginalContent;
    private String mOriginalTitle;
    private int mCurrentColor = 0;
    private String mCurrentCategory = NoteConstants.CATEGORY_DEFAULT;
    private boolean mIsPinned = false;
    private long mLastModified = System.currentTimeMillis();
    private boolean mDeleted = false;

    private final ActivityResultLauncher<String> mExportTxtLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("text/plain"), uri -> {
                if (uri != null) {
                    boolean ok = NoteBackupHelper.exportNoteToTxtUri(
                            this,
                            uri,
                            mTitleEdit.getText().toString().trim(),
                            mText.getText().toString(),
                            mCurrentCategory,
                            mLastModified);
                    Toast.makeText(this, ok ? "笔记已成功导出为 TXT" : "导出失败", Toast.LENGTH_SHORT).show();
                }
            });

    /**
     * Custom EditText drawing subtle notebook ruled lines beneath each line of text.
     */
    public static class LinedEditText extends AppCompatEditText {
        private final Rect mRect;
        private final Paint mPaint;

        public LinedEditText(Context context, AttributeSet attrs) {
            super(context, attrs);
            mRect = new Rect();
            mPaint = new Paint();
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(1.5f);
            updateLineColor();
        }

        /**
         * Keeps the ruled lines readable in both light and dark themes.
         */
        private void updateLineColor() {
            mPaint.setColor(ContextCompat.getColor(getContext(), R.color.colorNoteLine));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            // The line color follows the current theme (light/dark).
            updateLineColor();

            int count = getLineCount();
            int lineHeight = getLineHeight();
            int pageLines = lineHeight > 0 ? getHeight() / lineHeight : 0;
            int totalLines = Math.max(count, pageLines);

            // Ruled lines always span the full content width, so blank lines below the
            // text still render as notebook paper (getLineBounds() only covers glyphs).
            int left = getPaddingLeft();
            int right = getWidth() - getPaddingRight();

            int baseline = 0;
            for (int i = 0; i < totalLines; i++) {
                if (i < count) {
                    baseline = getLineBounds(i, mRect);
                } else {
                    baseline += lineHeight;
                }
                canvas.drawLine(left, baseline + 6, right, baseline + 6, mPaint);
            }
            super.onDraw(canvas);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(NoteConstants.getThemeMode(this));
        super.onCreate(savedInstanceState);

        final Intent intent = getIntent();
        final String action = intent.getAction();

        if (Intent.ACTION_EDIT.equals(action) || Intent.ACTION_VIEW.equals(action)) {
            mState = STATE_EDIT;
            mUri = intent.getData();
        } else if (Intent.ACTION_INSERT.equals(action) || Intent.ACTION_PASTE.equals(action)) {
            mState = STATE_INSERT;
            Uri targetUri = intent.getData() != null ? intent.getData() : NotePad.Notes.CONTENT_URI;
            mUri = getContentResolver().insert(targetUri, null);
            if (mUri == null) {
                Log.e(TAG, "Failed to insert new note into " + targetUri);
                finish();
                return;
            }
            setResult(RESULT_OK, (new Intent()).setAction(mUri.toString()));
        } else {
            Log.e(TAG, "Unknown action, exiting");
            finish();
            return;
        }

        setContentView(R.layout.note_editor);

        mRootView = findViewById(R.id.editor_root);
        Toolbar toolbar = findViewById(R.id.editor_toolbar);
        View bottomBar = findViewById(R.id.editor_bottom_bar);
        setSupportActionBar(toolbar);

        // Handle Android 15+ edge-to-edge status bar, navigation bar, and keyboard insets
        ViewCompat.setOnApplyWindowInsetsListener(mRootView, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            mRootView.setPadding(bars.left, bars.top, bars.right, 0);
            bottomBar.setPadding(
                    bottomBar.getPaddingLeft(),
                    0,
                    bottomBar.getPaddingRight(),
                    bars.bottom);
            return windowInsets;
        });
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(mState == STATE_INSERT ? R.string.title_create : R.string.title_edit);
        }
        if (toolbar.getNavigationIcon() != null) {
            DrawableCompat.setTint(
                    DrawableCompat.wrap(toolbar.getNavigationIcon()),
                    ContextCompat.getColor(this, R.color.colorTextPrimary));
        }

        mTitleEdit = findViewById(R.id.et_note_title);
        mText = findViewById(R.id.note);
        mCategoryView = findViewById(R.id.tv_editor_category);
        mTimeView = findViewById(R.id.tv_editor_time);
        mWordCountView = findViewById(R.id.tv_word_count);

        mText.setTextSize(NoteConstants.getEditorFontSize(this));

        if (Intent.ACTION_PASTE.equals(action)) {
            performPaste();
            mState = STATE_EDIT;
        }

        if (savedInstanceState != null) {
            mOriginalContent = savedInstanceState.getString(ORIGINAL_CONTENT);
            mOriginalTitle = savedInstanceState.getString(ORIGINAL_TITLE);
        }

        mText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateWordCount();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        setupBottomActions();
        loadNoteFromProvider();
    }

    private void setupBottomActions() {
        findViewById(R.id.btn_action_color).setOnClickListener(v ->
                ColorPickerDialog.show(this, mCurrentColor, colorIndex -> {
                    mCurrentColor = colorIndex;
                    applyNoteColor();
                    saveNoteMetaOnly();
                }));

        View.OnClickListener categoryClick = v -> showCategoryPicker();
        findViewById(R.id.btn_action_category).setOnClickListener(categoryClick);
        mCategoryView.setOnClickListener(categoryClick);

        findViewById(R.id.btn_action_todo).setOnClickListener(v -> toggleOrInsertTodoItem());

        findViewById(R.id.btn_action_share).setOnClickListener(v -> {
            String title = mTitleEdit.getText().toString().trim();
            String body = mText.getText().toString();
            NoteBackupHelper.shareNoteAsText(this, title, body, mCurrentCategory, mLastModified);
        });
    }

    private void loadNoteFromProvider() {
        try (Cursor cursor = getContentResolver().query(mUri, PROJECTION, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                String title = cursor.getString(1);
                String note = cursor.getString(2);
                mLastModified = cursor.getLong(3);
                mCurrentColor = cursor.getInt(4);
                String cat = cursor.getString(5);
                mCurrentCategory = !TextUtils.isEmpty(cat) ? cat : NoteConstants.CATEGORY_DEFAULT;
                mIsPinned = cursor.getInt(6) == 1;

                if (mState == STATE_INSERT && TextUtils.isEmpty(note)) {
                    mTitleEdit.setText("");
                } else {
                    mTitleEdit.setText(title);
                }
                mText.setText(note);

                if (mOriginalContent == null) {
                    mOriginalContent = note != null ? note : "";
                }
                if (mOriginalTitle == null) {
                    mOriginalTitle = title != null ? title : "";
                }

                applyNoteColor();
                mCategoryView.setText(mCurrentCategory);
                mTimeView.setText(NoteConstants.formatTimestamp(mLastModified));
                updateWordCount();
                invalidateOptionsMenu();
            } else {
                Toast.makeText(this, R.string.error_message, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void applyNoteColor() {
        mRootView.setBackgroundColor(NoteConstants.getNoteColor(this, mCurrentColor));
    }

    private void updateWordCount() {
        int count = mText.getText() != null ? mText.getText().length() : 0;
        mWordCountView.setText("字数: " + count);
    }

    private void toggleOrInsertTodoItem() {
        Editable editable = mText.getText();
        if (editable == null) return;

        int cursorPos = Math.max(0, mText.getSelectionStart());
        String fullText = editable.toString();

        // Find start of current line
        int lineStart = fullText.lastIndexOf('\n', Math.max(0, cursorPos - 1));
        lineStart = (lineStart == -1) ? 0 : lineStart + 1;

        if (fullText.startsWith("☐ ", lineStart)) {
            editable.replace(lineStart, lineStart + 2, "☑ ");
        } else if (fullText.startsWith("☑ ", lineStart)) {
            editable.replace(lineStart, lineStart + 2, "☐ ");
        } else {
            String prefix = (cursorPos > 0 && fullText.charAt(cursorPos - 1) != '\n') ? "\n☐ " : "☐ ";
            editable.insert(cursorPos, prefix);
        }
    }

    private void showCategoryPicker() {
        int checked = 0;
        for (int i = 0; i < NoteConstants.NOTE_CATEGORIES.length; i++) {
            if (NoteConstants.NOTE_CATEGORIES[i].equals(mCurrentCategory)) {
                checked = i;
                break;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("选择笔记分类")
                .setSingleChoiceItems(NoteConstants.NOTE_CATEGORIES, checked, (dialog, which) -> {
                    mCurrentCategory = NoteConstants.NOTE_CATEGORIES[which];
                    mCategoryView.setText(mCurrentCategory);
                    saveNoteMetaOnly();
                    dialog.dismiss();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(ORIGINAL_CONTENT, mOriginalContent);
        outState.putString(ORIGINAL_TITLE, mOriginalTitle);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mDeleted || mUri == null) {
            return;
        }
        String title = mTitleEdit.getText().toString().trim();
        String text = mText.getText().toString();

        if (isFinishing() && TextUtils.isEmpty(title) && TextUtils.isEmpty(text)) {
            setResult(RESULT_CANCELED);
            deleteNote();
        } else if (hasContentChanged(title, text)) {
            updateNote(text, title);
            mState = STATE_EDIT;
        }
    }

    /**
     * Returns true only when the title or the body really differ from the loaded baseline.
     * This prevents merely opening a note from refreshing its modification timestamp.
     */
    private boolean hasContentChanged(String title, String text) {
        return !TextUtils.equals(mOriginalContent, text)
                || !TextUtils.equals(mOriginalTitle, title);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.editor_options_menu, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem pinItem = menu.findItem(R.id.menu_pin);
        if (pinItem != null && pinItem.getIcon() != null) {
            int tintColor = mIsPinned
                    ? ContextCompat.getColor(this, R.color.colorPinBadge)
                    : ContextCompat.getColor(this, R.color.colorTextSecondary);
            DrawableCompat.setTint(DrawableCompat.wrap(pinItem.getIcon()), tintColor);
        }
        MenuItem saveItem = menu.findItem(R.id.menu_save);
        if (saveItem != null && saveItem.getIcon() != null) {
            DrawableCompat.setTint(
                    DrawableCompat.wrap(saveItem.getIcon()),
                    ContextCompat.getColor(this, R.color.colorTextPrimary));
        }
        MenuItem revertItem = menu.findItem(R.id.menu_revert);
        if (revertItem != null) {
            boolean changed = !TextUtils.equals(mOriginalContent, mText.getText().toString())
                    || !TextUtils.equals(mOriginalTitle, mTitleEdit.getText().toString());
            revertItem.setVisible(changed);
        }
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) {
            finish();
            return true;
        } else if (id == R.id.menu_pin) {
            mIsPinned = !mIsPinned;
            saveNoteMetaOnly();
            invalidateOptionsMenu();
            Toast.makeText(this, mIsPinned ? "已置顶该笔记" : "已取消置顶", Toast.LENGTH_SHORT).show();
            return true;
        } else if (id == R.id.menu_save) {
            String title = mTitleEdit.getText().toString().trim();
            String text = mText.getText().toString();
            if (TextUtils.isEmpty(title) && TextUtils.isEmpty(text)) {
                Toast.makeText(this, R.string.nothing_to_save, Toast.LENGTH_SHORT).show();
                return true;
            }
            updateNote(text, title);
            Toast.makeText(this, "笔记已保存", Toast.LENGTH_SHORT).show();
            finish();
            return true;
        } else if (id == R.id.menu_export_txt) {
            String fileName = mTitleEdit.getText().toString().trim();
            if (TextUtils.isEmpty(fileName)) {
                fileName = "Note_" + System.currentTimeMillis();
            }
            mExportTxtLauncher.launch(fileName + ".txt");
            return true;
        } else if (id == R.id.menu_revert) {
            cancelNote();
            return true;
        } else if (id == R.id.menu_delete) {
            new AlertDialog.Builder(this)
                    .setTitle("确认删除")
                    .setMessage("确定要删除这条笔记吗？")
                    .setPositiveButton("删除", (d, w) -> {
                        deleteNote();
                        finish();
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void performPaste() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) return;
        ContentResolver cr = getContentResolver();
        ClipData clip = clipboard.getPrimaryClip();
        if (clip != null && clip.getItemCount() > 0) {
            String text = null;
            String title = null;
            ClipData.Item item = clip.getItemAt(0);
            Uri uri = item.getUri();

            if (uri != null && NotePad.Notes.CONTENT_ITEM_TYPE.equals(cr.getType(uri))) {
                try (Cursor orig = cr.query(uri, PROJECTION, null, null, null)) {
                    if (orig != null && orig.moveToFirst()) {
                        title = orig.getString(1);
                        text = orig.getString(2);
                    }
                }
            }
            if (text == null) {
                CharSequence coerced = item.coerceToText(this);
                text = coerced != null ? coerced.toString() : "";
            }
            updateNote(text, title);
        }
    }

    private void saveNoteMetaOnly() {
        if (mUri == null || mDeleted) return;
        ContentValues values = new ContentValues();
        values.put(NotePad.Notes.COLUMN_NAME_COLOR, mCurrentColor);
        values.put(NotePad.Notes.COLUMN_NAME_CATEGORY, mCurrentCategory);
        values.put(NotePad.Notes.COLUMN_NAME_PINNED, mIsPinned ? 1 : 0);
        getContentResolver().update(mUri, values, null, null);
    }

    private void updateNote(String text, String title) {
        if (mUri == null || mDeleted) return;

        ContentValues values = new ContentValues();
        mLastModified = System.currentTimeMillis();
        values.put(NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE, mLastModified);

        String resolvedTitle = title;
        if (TextUtils.isEmpty(resolvedTitle)) {
            if (!TextUtils.isEmpty(text)) {
                String firstLine = text.split("\\r?\\n")[0].trim();
                resolvedTitle = firstLine.substring(0, Math.min(30, firstLine.length()));
            } else {
                resolvedTitle = "无标题笔记";
            }
        }

        values.put(NotePad.Notes.COLUMN_NAME_TITLE, resolvedTitle);
        values.put(NotePad.Notes.COLUMN_NAME_NOTE, text);
        values.put(NotePad.Notes.COLUMN_NAME_COLOR, mCurrentColor);
        values.put(NotePad.Notes.COLUMN_NAME_CATEGORY, mCurrentCategory);
        values.put(NotePad.Notes.COLUMN_NAME_PINNED, mIsPinned ? 1 : 0);

        getContentResolver().update(mUri, values, null, null);

        // Keep the baseline in sync so the next dirty check compares against what is stored.
        mOriginalContent = text;
        mOriginalTitle = resolvedTitle;
        mTimeView.setText(NoteConstants.formatTimestamp(mLastModified));
    }

    private void cancelNote() {
        if (mState == STATE_EDIT) {
            ContentValues values = new ContentValues();
            values.put(NotePad.Notes.COLUMN_NAME_TITLE, mOriginalTitle);
            values.put(NotePad.Notes.COLUMN_NAME_NOTE, mOriginalContent);
            getContentResolver().update(mUri, values, null, null);
            mDeleted = true; // Prevent onPause from overwriting reverted content
        } else if (mState == STATE_INSERT) {
            deleteNote();
        }
        setResult(RESULT_CANCELED);
        finish();
    }

    private void deleteNote() {
        if (mUri != null && !mDeleted) {
            mDeleted = true;
            getContentResolver().delete(mUri, null, null);
        }
    }
}
