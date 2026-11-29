package com.example.android.notepad;

import static org.junit.Assert.assertNotNull;

import android.content.Intent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Launch smoke tests for the two main screens of the NotePad application.
 */
@RunWith(AndroidJUnit4.class)
public class NotePadActivityTest {

    @Test
    public void notesList_launchesWithCoreViews() {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.setClass(InstrumentationRegistry.getInstrumentation().getTargetContext(),
                NotesList.class);
        // Force a brand new instance so the launch is not swallowed by an existing task.
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);

        try (ActivityScenario<NotesList> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                // 主界面必备控件：搜索框、分类筛选栏、笔记列表、新建按钮
                assertNotNull(activity.findViewById(R.id.et_search));
                assertNotNull(activity.findViewById(R.id.chip_group_categories));
                assertNotNull(activity.findViewById(R.id.recycler_notes));
                assertNotNull(activity.findViewById(R.id.fab_add_note));
            });
        }
    }

    @Test
    public void noteEditor_launchesForNewNote() {
        Intent intent = new Intent(Intent.ACTION_INSERT, NotePad.Notes.CONTENT_URI);
        intent.setClass(InstrumentationRegistry.getInstrumentation().getTargetContext(),
                NoteEditor.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);

        try (ActivityScenario<NoteEditor> scenario = ActivityScenario.launch(intent)) {
            scenario.onActivity(activity -> {
                // 编辑页必备控件：标题输入框、正文编辑器、字数统计与底部工具栏
                assertNotNull(activity.findViewById(R.id.et_note_title));
                assertNotNull(activity.findViewById(R.id.note));
                assertNotNull(activity.findViewById(R.id.tv_word_count));
                assertNotNull(activity.findViewById(R.id.btn_action_color));
            });
        }
    }
}
