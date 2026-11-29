package com.example.android.notepad;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.net.Uri;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * Instrumented tests for {@link NotePadProvider}.
 *
 * <p>These tests talk to the real provider registered in the application manifest through the
 * {@link ContentResolver} of the target application, so they verify the SQLite table layout,
 * the URI matcher, the default values applied on insert, the search {@code LIKE} clause used by
 * the notes list screen and the {@code text/plain} pipe stream used when a note is shared.</p>
 */
@RunWith(AndroidJUnit4.class)
public class NotePadProviderTest {

    private static final Uri INVALID_URI = Uri.withAppendedPath(NotePad.Notes.CONTENT_URI, "invalid");

    private ContentResolver mResolver;

    @Before
    public void setUp() {
        mResolver = InstrumentationRegistry.getInstrumentation()
                .getTargetContext()
                .getContentResolver();
        // Every test starts from an empty notes table.
        mResolver.delete(NotePad.Notes.CONTENT_URI, null, null);
    }

    @After
    public void tearDown() {
        mResolver.delete(NotePad.Notes.CONTENT_URI, null, null);
    }

    @Test
    public void getType_returnsDirectoryAndItemMimeTypes() {
        assertEquals(NotePad.Notes.CONTENT_TYPE, mResolver.getType(NotePad.Notes.CONTENT_URI));

        Uri noteUri = insertNote("标题", "内容", 0, NoteConstants.CATEGORY_DEFAULT, 0);
        assertEquals(NotePad.Notes.CONTENT_ITEM_TYPE, mResolver.getType(noteUri));
    }

    @Test
    public void getType_returnsNullForUnknownUri() {
        // The provider throws IllegalArgumentException for an unknown path, but ContentResolver
        // swallows it and hands the caller a null MIME type.
        assertNull(mResolver.getType(INVALID_URI));
    }

    @Test
    public void insert_appliesDefaultValues() {
        Uri uri = mResolver.insert(NotePad.Notes.CONTENT_URI, new ContentValues());
        assertNotNull(uri);

        try (Cursor c = mResolver.query(uri, null, null, null, null)) {
            assertNotNull(c);
            assertEquals(1, c.getCount());
            assertTrue(c.moveToFirst());

            // Defaults assigned by the provider.
            assertEquals("", c.getString(c.getColumnIndexOrThrow(NotePad.Notes.COLUMN_NAME_NOTE)));
            assertEquals(0, c.getInt(c.getColumnIndexOrThrow(NotePad.Notes.COLUMN_NAME_COLOR)));
            assertEquals(NoteConstants.CATEGORY_DEFAULT,
                    c.getString(c.getColumnIndexOrThrow(NotePad.Notes.COLUMN_NAME_CATEGORY)));
            assertEquals(0, c.getInt(c.getColumnIndexOrThrow(NotePad.Notes.COLUMN_NAME_PINNED)));
            assertTrue(c.getLong(c.getColumnIndexOrThrow(NotePad.Notes.COLUMN_NAME_CREATE_DATE)) > 0);
            assertTrue(c.getLong(c.getColumnIndexOrThrow(NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE)) > 0);
        }
    }

    @Test
    public void query_filtersByTitleOrContent() {
        insertNote("Android 实验", "ContentProvider 学习笔记", 0, "学习", 0);
        insertNote("购物清单", "牛奶、面包、鸡蛋", 1, "生活", 0);
        insertNote("会议记录", "讨论 Android 版本排期", 2, "工作", 0);

        // Matches one note through its title and one through its body.
        String selection = "(" + NotePad.Notes.COLUMN_NAME_TITLE + " LIKE ? OR "
                + NotePad.Notes.COLUMN_NAME_NOTE + " LIKE ?)";
        String[] args = new String[] {"%Android%", "%Android%"};
        try (Cursor c = mResolver.query(NotePad.Notes.CONTENT_URI,
                new String[] {NotePad.Notes.COLUMN_NAME_TITLE},
                selection, args, NotePad.Notes.DEFAULT_SORT_ORDER)) {
            assertNotNull(c);
            assertEquals("标题与正文都应参与模糊匹配", 2, c.getCount());
        }

        // Category filter combined with the keyword filter.
        String categorySelection = NotePad.Notes.COLUMN_NAME_CATEGORY + " = ? AND " + selection;
        String[] categoryArgs = new String[] {"工作", "%Android%", "%Android%"};
        try (Cursor c = mResolver.query(NotePad.Notes.CONTENT_URI,
                new String[] {NotePad.Notes.COLUMN_NAME_TITLE},
                categorySelection, categoryArgs, NotePad.Notes.DEFAULT_SORT_ORDER)) {
            assertNotNull(c);
            assertEquals(1, c.getCount());
            assertTrue(c.moveToFirst());
            assertEquals("会议记录", c.getString(0));
        }
    }

    @Test
    public void query_honoursDefaultSortOrder() {
        insertNote("较早", "", 0, NoteConstants.CATEGORY_DEFAULT, 0);
        insertNote("较晚", "", 0, NoteConstants.CATEGORY_DEFAULT, 0);

        // The second row was inserted later, so it owns a greater "modified" timestamp.
        try (Cursor c = mResolver.query(NotePad.Notes.CONTENT_URI,
                new String[] {NotePad.Notes.COLUMN_NAME_TITLE},
                null, null, NotePad.Notes.DEFAULT_SORT_ORDER)) {
            assertNotNull(c);
            assertEquals(2, c.getCount());
            assertTrue(c.moveToFirst());
            assertEquals("较晚", c.getString(0));
        }
    }

    @Test
    public void update_changesValuesAndReturnsAffectedCount() {
        Uri uri = insertNote("旧标题", "旧内容", 0, NoteConstants.CATEGORY_DEFAULT, 0);

        ContentValues values = new ContentValues();
        values.put(NotePad.Notes.COLUMN_NAME_TITLE, "新标题");
        values.put(NotePad.Notes.COLUMN_NAME_COLOR, 3);
        values.put(NotePad.Notes.COLUMN_NAME_PINNED, 1);
        values.put(NotePad.Notes.COLUMN_NAME_MODIFICATION_DATE, System.currentTimeMillis() + 1000L);
        assertEquals(1, mResolver.update(uri, values, null, null));

        try (Cursor c = mResolver.query(uri,
                new String[] {NotePad.Notes.COLUMN_NAME_TITLE,
                        NotePad.Notes.COLUMN_NAME_COLOR,
                        NotePad.Notes.COLUMN_NAME_PINNED},
                null, null, null)) {
            assertNotNull(c);
            assertTrue(c.moveToFirst());
            assertEquals("新标题", c.getString(0));
            assertEquals(3, c.getInt(1));
            assertEquals(1, c.getInt(2));
        }
    }

    @Test
    public void delete_removesOnlyTheRequestedNote() {
        Uri first = insertNote("笔记一", "", 0, NoteConstants.CATEGORY_DEFAULT, 0);
        insertNote("笔记二", "", 0, NoteConstants.CATEGORY_DEFAULT, 0);

        assertEquals(1, mResolver.delete(first, null, null));

        try (Cursor c = mResolver.query(NotePad.Notes.CONTENT_URI,
                new String[] {NotePad.Notes.COLUMN_NAME_TITLE}, null, null, null)) {
            assertNotNull(c);
            assertEquals(1, c.getCount());
            assertTrue(c.moveToFirst());
            assertEquals("笔记二", c.getString(0));
        }
    }

    @Test
    public void openTypedAssetFile_streamsNoteAsPlainText() throws Exception {
        Uri uri = insertNote("可导出的标题", "可导出的正文", 0, NoteConstants.CATEGORY_DEFAULT, 0);

        String[] streamTypes = mResolver.getStreamTypes(uri, "text/plain");
        assertNotNull(streamTypes);
        assertEquals(1, streamTypes.length);
        assertEquals("text/plain", streamTypes[0]);

        try (AssetFileDescriptor afd = mResolver.openTypedAssetFileDescriptor(uri, "text/plain", null)) {
            assertNotNull(afd);
            try (InputStream is = afd.createInputStream()) {
                String text = new Scanner(is, StandardCharsets.UTF_8.name()).useDelimiter("\\A").next();
                assertTrue(text.contains("可导出的标题"));
                assertTrue(text.contains("可导出的正文"));
            }
        }
    }

    private Uri insertNote(String title, String note, int color, String category, int pinned) {
        ContentValues values = new ContentValues();
        values.put(NotePad.Notes.COLUMN_NAME_TITLE, title);
        values.put(NotePad.Notes.COLUMN_NAME_NOTE, note);
        values.put(NotePad.Notes.COLUMN_NAME_COLOR, color);
        values.put(NotePad.Notes.COLUMN_NAME_CATEGORY, category);
        values.put(NotePad.Notes.COLUMN_NAME_PINNED, pinned);
        Uri uri = mResolver.insert(NotePad.Notes.CONTENT_URI, values);
        assertNotNull("插入笔记失败", uri);
        return ContentUris.withAppendedId(NotePad.Notes.CONTENT_ID_URI_BASE,
                Long.parseLong(uri.getLastPathSegment()));
    }
}
