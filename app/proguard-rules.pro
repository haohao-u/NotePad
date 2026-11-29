# NotePad 混淆规则
# 目前 release 构建未开启代码压缩（minifyEnabled false），此文件用于声明保留规则，
# 若后续开启混淆，可在此补充需要保留的类。

# 保留 ContentProvider（需由系统按类名反射实例化）
-keep class com.example.android.notepad.NotePadProvider { *; }

# 保留 Activity 及自定义 View（布局中以自定义类名引用）
-keep class com.example.android.notepad.NotesList { *; }
-keep class com.example.android.notepad.NoteEditor { *; }
-keep class com.example.android.notepad.NoteEditor$LinedEditText { *; }
-keep class com.example.android.notepad.TitleEditor { *; }
-keep class com.example.android.notepad.NotesLiveFolder { *; }

# 保留数据契约与模型
-keep class com.example.android.notepad.NotePad$* { *; }
-keep class com.example.android.notepad.NoteItem { *; }
