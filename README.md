# NotePad 记事本应用（移动软件开发期中实验）

> 基于福建师范大学移动软件开发课程提供的开源项目 [fjnu-cse/NotePad](https://github.com/fjnu-cse/NotePad) 完成的期中实验。
> 在完整保留原生 `ContentProvider` + `SQLite` 数据共享架构的前提下，完成了**全部基本要求**（列表时间戳显示、标题与内容搜索），
> 并在 UI 美化、主题切换、笔记分类、多维度排序与置顶、待办清单、导出分享与 JSON 备份恢复等方面做了 **5 项扩展功能**。

---

## 一、实验要求与完成情况对照

| 评分项 | 实验要求 | 完成情况 | 实现位置 |
| :--- | :--- | :--- | :--- |
| **基本功能 1**（5 分） | NoteList 界面中笔记条目增加时间戳显示 | 已完成：每条笔记卡片右下角以 `yyyy-MM-dd HH:mm` 显示最近修改时间；编辑页元数据栏同时显示修改时间与实时字数 | `NoteAdapter#onBindViewHolder`、`NoteConstants#formatTimestamp` |
| **基本功能 2**（5 分） | 添加笔记查询功能（根据标题或内容查询） | 已完成：顶部搜索栏输入即查，SQL 使用 `title LIKE ? OR note LIKE ?`，命中关键词**黄色高亮**，可与分类筛选叠加，支持一键清空与空状态提示 | `NotesList#loadNotes`、`NoteAdapter#highlightText` |
| **扩展功能**（每项 4 分，≥2 项，最高 8 分） | 根据自身情况扩充功能 | 已完成 **5 项**：① UI 美化与主题/背景色/视图切换 ② 笔记分类管理 ③ 多维度排序与置顶 ④ 待办清单 ⑤ 导出 TXT / 分享 / JSON 全量备份与恢复 | 见"四、功能清单" |
| **README 文档**（2 分） | 图文并茂，基本与扩展功能描述清晰，技术实现与页面截图充分反映项目 | 即本文档：包含要求对照表、运行截图、数据库设计、逐项技术实现、项目结构、编译测试说明与改动说明 | `README.md` |

---

## 二、开发环境与技术栈

| 项目 | 配置 / 版本 |
| :--- | :--- |
| **开发语言** | Java 11（源码兼容级别） |
| **构建工具** | Gradle 8.13 / Android Gradle Plugin 8.12.2 |
| **JDK** | JDK 17 及以上（本机使用 JDK 21 验证） |
| **SDK 版本** | `compileSdk 35` / `buildTools 35.0.1` / `targetSdk 35` / `minSdk 21` |
| **UI 框架** | AndroidX AppCompat 1.7.0、Material Components 1.12.0、RecyclerView、CardView、CoordinatorLayout |
| **数据存储** | SQLite（`NotePadProvider` ContentProvider）+ `SharedPreferences` |
| **文件导出/恢复** | Android Storage Access Framework（`CreateDocument` / `OpenDocument`），无需存储权限 |
| **测试** | JUnit 4（单元测试）+ AndroidX Test（`ActivityScenario`、`AndroidJUnit4` 仪器测试） |

---

## 三、运行效果截图

以下截图均为本项目在 Android 15（API 35）模拟器 / 真机上实际运行的界面。

| 主界面：卡片列表 + 时间戳 + 分类徽章 + 置顶图钉 | 实时搜索：标题与内容命中黄色高亮 |
| :---: | :---: |
| <img src="screenshots/01_notes_list.jpg" width="280" alt="主界面列表" /> | <img src="screenshots/02_search_highlight.jpg" width="280" alt="搜索高亮" /> |

| 双列瀑布流网格 + 深色模式 | 笔记编辑器：信纸横线 + 待办项 + 字数统计 + 底部工具栏 |
| :---: | :---: |
| <img src="screenshots/03_grid_dark_mode.jpg" width="280" alt="网格与深色模式" /> | <img src="screenshots/04_note_editor.jpg" width="280" alt="笔记编辑器" /> |

| 8 色背景调色盘 | 5 种排序方式 |
| :---: | :---: |
| <img src="screenshots/05_color_picker.jpg" width="280" alt="背景色选择" /> | <img src="screenshots/06_sort_and_menu.jpg" width="280" alt="排序方式" /> |

| 长按快捷菜单：置顶 / 换色 / 改分类 / 分享 / 复制 / 删除 |
| :---: |
| <img src="screenshots/07_long_press_menu.jpg" width="280" alt="长按菜单" /> |

---

## 四、功能清单

### 1. 基本功能（必做）

**（1）笔记列表显示时间戳**

- 数据库 `notes` 表已有 `created`（创建时间）与 `modified`（修改时间）两个毫秒级时间戳字段。
- 列表卡片在 `NoteAdapter` 中调用统一格式化方法渲染到右下角：

```java
public static String formatTimestamp(long millis) {
    SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
    return sdf.format(new Date(millis));
}
```

- 编辑页元数据栏同步显示"分类徽章 + 修改时间 + 实时字数"，保存时自动刷新 `modified`。
- 时间戳会随排序方式实时生效，并支持"按修改时间（最新/最早优先）"排序，直观体现时间字段的作用。

**（2）笔记标题 / 内容搜索**

- 列表页顶部内置搜索栏（`et_search`），通过 `TextWatcher` 监听输入变化，输入即触发查询，无需点击按钮。
- 查询条件由"分类条件 + 关键词条件"动态拼接，关键词同时匹配标题与正文：

```java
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
```

- 匹配到的关键词通过 `SpannableString` + `BackgroundColorSpan` 做黄色高亮，标题和正文预览都会高亮；
- 搜索无结果时显示"未找到匹配的笔记"空状态，右上角提供一键清空按钮，并且可以与分类筛选、排序叠加使用。

### 2. 扩展功能（共 5 项）

**（1）UI 美化与个性化（主题 / 背景色 / 视图 / 字体）**

- Material Design 卡片式布局，顶部 `Toolbar` + 搜索栏 + 横向 `ChipGroup` 分类栏 + 悬浮按钮（FAB）。
- 支持**单列列表视图 / 双列瀑布流网格视图**一键切换（`LinearLayoutManager` ↔ `StaggeredGridLayoutManager(2, VERTICAL)`），偏好持久化。
- 提供 **8 种护眼卡片背景色**（默认白、暖鹅黄、浅蜜桃、樱花粉、薰衣草、晴空蓝、薄荷绿、青瓷色），在调色盘弹窗中圆形色块选择，列表卡片与编辑页背景实时同步。
- 支持**跟随系统 / 浅色 / 深色**三档主题（`AppCompatDelegate.setDefaultNightMode`），`values-night` 提供深色配色，编辑器的信纸横线也会跟随深浅色变化。
- 编辑器支持三档字体大小（16sp / 18sp / 22sp），并在编辑页实时预览。

**（2）笔记分类管理**

- 内置 6 种分类：`默认`、`学习`、`工作`、`生活`、`灵感`、`待办`。
- 主界面顶部 `ChipGroup` 单选筛选（含"全部"），点击即可按分类过滤；卡片上显示分类徽章。
- 编辑页点击分类徽章或底部"分类"按钮可修改分类；列表长按菜单同样支持"修改分类"。

**（3）多维度排序与笔记置顶**

- 5 种排序方式：按修改时间（最新优先 / 最早优先）、按创建时间（最新优先）、按标题（A-Z）、按背景颜色分类。
- 所有排序都以 `pinned DESC` 打头，**置顶笔记始终排在最前**；置顶笔记在卡片右上角显示金色图钉图标。
- 置顶状态可在编辑页工具栏的图钉按钮或列表长按菜单中切换。

**（4）待办清单**

- 编辑页底部"待办项"按钮：光标所在行没有待办标记时插入 `☐ `，已有标记时在 `☐ `（未完成）与 `☑ `（已完成）之间切换。
- 待办符号以 Unicode 字符形式保存在正文中，因此待办笔记天然支持搜索、导出、分享与备份恢复，无需额外表结构。

**（5）导出 / 分享 / 备份恢复**

- **单条 TXT 导出**：通过 SAF 的 `CreateDocument("text/plain")` 将当前笔记导出为 `.txt`（含标题、分类、修改时间与正文）。
- **系统分享**：调用 `ACTION_SEND` 分享笔记文本，可发送到微信、邮件等任意应用。
- **全量 JSON 备份**：`NoteBackupHelper` 使用 `org.json` 将全部笔记（标题、正文、创建/修改时间、背景色、分类、置顶状态）序列化为 `.json`。
- **备份恢复**：`OpenDocument` 选择备份文件后反序列化并逐条插入，恢复完成即时刷新列表。

---

## 五、数据库设计

在原始 `notes` 表基础上，把 `DATABASE_VERSION` 从 `2` 升到 `3`，通过 `ALTER TABLE` 完成旧数据无损迁移：

| 字段名 | 类型 | 默认值 | 说明 |
| :--- | :--- | :--- | :--- |
| `_id` | `INTEGER PRIMARY KEY` | 自增 | 笔记唯一标识 |
| `title` | `TEXT` | - | 笔记标题 |
| `note` | `TEXT` | `""` | 笔记正文 |
| `created` | `INTEGER` | 当前时间戳 | 创建时间（毫秒） |
| `modified` | `INTEGER` | 当前时间戳 | 最近修改时间（毫秒） |
| `color` | `INTEGER` | `0` | 卡片背景色索引（0~7） |
| `category` | `TEXT` | `'默认'` | 笔记分类标签 |
| `pinned` | `INTEGER` | `0` | 是否置顶（0 否 / 1 是） |

升级代码（`NotePadProvider.DatabaseHelper#onUpgrade`）：

```java
@Override
public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
    if (oldVersion < 3) {
        db.execSQL("ALTER TABLE " + NotePad.Notes.TABLE_NAME
                + " ADD COLUMN " + NotePad.Notes.COLUMN_NAME_COLOR + " INTEGER DEFAULT 0;");
        db.execSQL("ALTER TABLE " + NotePad.Notes.TABLE_NAME
                + " ADD COLUMN " + NotePad.Notes.COLUMN_NAME_CATEGORY + " TEXT DEFAULT '默认';");
        db.execSQL("ALTER TABLE " + NotePad.Notes.TABLE_NAME
                + " ADD COLUMN " + NotePad.Notes.COLUMN_NAME_PINNED + " INTEGER DEFAULT 0;");
    }
}
```

`NotePadProvider` 仍保持 ContentProvider 的完整契约：`query / insert / update / delete / getType / openTypedAssetFile`，
并在 `sNotesProjectionMap` 中登记新增列，保证 `content://com.google.provider.NotePad/notes` 与 `.../notes/#` 均可正常访问。

---

## 六、关键技术实现

### 1. 时间戳显示与刷新

- 保存笔记时统一写入 `COLUMN_NAME_MODIFICATION_DATE = System.currentTimeMillis()`；
- 列表查询投影包含 `created / modified`，`NoteAdapter` 绑定到 `tv_note_timestamp`；
- 编辑页退出时只在**内容真正发生变化**时才写库（`hasContentChanged()`），避免"仅打开看一下"就刷新时间戳。

```java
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
```

### 2. 搜索关键词高亮

```java
private CharSequence highlightText(String text, String query) {
    if (TextUtils.isEmpty(query) || TextUtils.isEmpty(text)) {
        return text;
    }
    String lowerText = text.toLowerCase(Locale.getDefault());
    String lowerQuery = query.toLowerCase(Locale.getDefault());
    SpannableString spannable = new SpannableString(text);
    int index = lowerText.indexOf(lowerQuery);
    int highlightColor = Color.argb(120, 255, 213, 79);   // 半透明黄色
    while (index >= 0) {
        spannable.setSpan(new BackgroundColorSpan(highlightColor),
                index, index + query.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        index = lowerText.indexOf(lowerQuery, index + query.length());
    }
    return spannable;
}
```

### 3. 偏好设置持久化

主题模式、排序方式、视图模式、编辑器字号、演示数据是否已生成，统一由 `NoteConstants` 封装在
`SharedPreferences("notepad_prefs")` 中，读写集中管理，避免各 Activity 重复代码。

```java
public static String getSortOrder(Context context) {
    return getPrefs(context).getString(KEY_SORT_ORDER, SORT_MODIFIED_DESC);
}
```

### 4. 双视图切换

```java
private void applyLayoutManager() {
    if (mIsGridMode) {
        mRecyclerView.setLayoutManager(
                new StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL));
    } else {
        mRecyclerView.setLayoutManager(new LinearLayoutManager(this));
    }
    mAdapter.setGridMode(mIsGridMode);
}
```

### 5. 待办项插入与勾选切换

```java
private void toggleOrInsertTodoItem() {
    Editable editable = mText.getText();
    if (editable == null) return;

    int cursorPos = Math.max(0, mText.getSelectionStart());
    String fullText = editable.toString();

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
```

### 6. 自定义信纸编辑器

`NoteEditor.LinedEditText` 继承 `AppCompatEditText`，在 `onDraw()` 中按行高绘制横线，
横线使用当前主题的 `colorNoteLine` 颜色（浅色为半透明黑、深色为半透明白），
并对超出文字范围的下方空白行同样绘制，形成完整的信纸效果：

```java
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
```

### 7. JSON 备份与恢复

```java
JSONArray array = new JSONArray();
try (Cursor c = context.getContentResolver().query(
        NotePad.Notes.CONTENT_URI, projection, null, null, NotePad.Notes.DEFAULT_SORT_ORDER)) {
    while (c != null && c.moveToNext()) {
        JSONObject obj = new JSONObject();
        obj.put("title", c.getString(0));
        obj.put("note", c.getString(1));
        obj.put("created", c.getLong(2));
        obj.put("modified", c.getLong(3));
        obj.put("color", c.getInt(4));
        obj.put("category", c.getString(5));
        obj.put("pinned", c.getInt(6));
        array.put(obj);
    }
}
```

### 8. Android 15 边到边与深色模式适配

`targetSdk 35` 会默认开启 edge-to-edge，因此两个页面都通过 `ViewCompat.setOnApplyWindowInsetsListener`
处理状态栏、导航栏与输入法（`Type.systemBars() | Type.ime()`）内边距，避免内容被系统栏遮挡。
深色模式下所有颜色均取自 `values-night/colors.xml`，包括卡片背景、文字、分割线与信纸横线。

---

## 七、项目结构

```text
NotePad/
├── build.gradle                     # 根构建脚本（AGP 8.12.2）
├── settings.gradle
├── gradle.properties
├── gradle/wrapper/                  # Gradle 8.13 Wrapper
├── screenshots/                     # 运行截图（README 引用）
└── app/
    ├── build.gradle                 # compileSdk 35 / minSdk 21 / 依赖配置
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── java/com/example/android/notepad/
        │   │   ├── NotePad.java              # 数据契约（URI、列名、默认排序）
        │   │   ├── NotePadProvider.java      # ContentProvider + SQLite 建表/升级
        │   │   ├── NotesList.java            # 主界面（搜索/分类/排序/视图/备份恢复）
        │   │   ├── NoteEditor.java           # 编辑页（标题/正文/颜色/分类/置顶/待办/导出）
        │   │   ├── NoteAdapter.java          # RecyclerView 适配器 + 关键词高亮
        │   │   ├── NoteItem.java             # 笔记数据模型
        │   │   ├── NoteConstants.java        # 颜色、分类、排序常量、时间格式化、偏好设置
        │   │   ├── NoteBackupHelper.java     # 分享、TXT 导出、JSON 备份恢复
        │   │   ├── ColorPickerDialog.java    # 8 色圆形调色盘弹窗
        │   │   ├── TitleEditor.java          # 独立标题编辑弹窗（保留原协议兼容）
        │   │   └── NotesLiveFolder.java      # LiveFolder 兼容入口
        │   └── res/
        │       ├── drawable/                 # Material 矢量图标与圆角背景
        │       ├── layout/                   # activity_notes_list / noteslist_item / note_editor
        │       ├── menu/                     # list_options_menu / editor_options_menu
        │       ├── values/                   # 浅色配色、样式、中文文案
        │       └── values-night/             # 深色模式配色
        ├── test/java/.../NoteConstantsTest.java          # 单元测试
        └── androidTest/java/.../NotePadProviderTest.java # ContentProvider 仪器测试
                              .../NotePadActivityTest.java # 界面启动仪器测试
```

---

## 八、编译、测试与运行

**环境要求**：JDK 17+（推荐 21）、Android SDK Platform 35 与 Build-Tools 35.0.1。
在项目根目录新建 `local.properties` 指向本机 SDK：

```properties
sdk.dir=C\:\\Users\\<用户名>\\AppData\\Local\\Android\\Sdk
```

**常用命令**：

```bash
# 1. 编译 Debug APK
./gradlew assembleDebug

# 2. 运行单元测试（JVM，无需设备）
./gradlew testDebugUnitTest

# 3. 运行仪器测试（需连接真机或已启动模拟器）
./gradlew connectedDebugAndroidTest
```

产物位于 `app/build/outputs/apk/debug/app-debug.apk`，也可以直接用 Android Studio 打开工程运行。
安装到设备：`adb install -r app/build/outputs/apk/debug/app-debug.apk`。
**首次启动会自动生成 4 条演示笔记**，便于快速体验搜索、分类、排序、待办与备份等全部功能。

### 自动化测试说明

| 测试类 | 类型 | 覆盖内容 |
| :--- | :--- | :--- |
| `NoteConstantsTest` | 单元测试 | 时间戳格式化结果、颜色表/分类表/排序表长度一致性 |
| `NotePadProviderTest` | 仪器测试（8 项） | URI 与 MIME 类型、默认值填充、标题+正文模糊搜索、分类叠加筛选、默认排序、更新、删除、`text/plain` 流式读取 |
| `NotePadActivityTest` | 仪器测试（2 项） | `NotesList` 与 `NoteEditor` 能正常启动且核心控件存在 |

以上 12 项测试全部通过：单元测试在本机 JVM 上执行，仪器测试在 Android 15（API 35）模拟器上执行。

---

## 九、相对原始 NotePad 的改动说明

原始 `fjnu-cse/NotePad` 只有"新建 / 编辑 / 删除 / 标题编辑"等基础能力，本项目在此基础上完成了以下工作：

**1. 数据库与数据模型**
- `notes` 表新增 `color`、`category`、`pinned` 三个字段，数据库版本 2 → 3，并实现 `ALTER TABLE` 无损升级；
- 新增 `NoteItem` 数据模型，将 `Cursor` 行转换为对象，供 RecyclerView 使用。

**2. 界面与交互重构**
- 列表由 `ListView` + `SimpleCursorAdapter` 改为 `RecyclerView` + 自定义 `NoteAdapter`（卡片、徽章、图钉、时间戳）；
- 新增搜索栏、分类 `ChipGroup`、FAB、Material `Toolbar`、排序/主题/字号弹窗、长按快捷菜单、8 色调色盘。

**3. 新增功能**
- 实时搜索（标题 + 内容）与关键词高亮；
- 笔记分类、5 种排序、置顶；
- 待办清单插入与勾选；
- TXT 导出、系统分享、JSON 全量备份与恢复；
- 主题（跟随系统/浅色/深色）、8 色背景、列表/网格视图、编辑器字号偏好。

**4. 修复的缺陷**
| 问题 | 原因 | 修复方式 |
| :--- | :--- | :--- |
| 只是打开笔记返回后，修改时间也会被刷新 | `onPause()` 无条件写库 | 增加 `hasContentChanged()` 脏检查，只有标题或正文变化才更新 |
| 为空笔记时信纸横线只画了很短一段 | `getLineBounds()` 只覆盖文字范围 | 横线改为按 `getPaddingLeft() / getWidth() - getPaddingRight()` 全宽绘制 |
| 深色模式下信纸横线几乎不可见 | 横线颜色被硬编码为 `0x22000000` | 新增 `colorNoteLine`（`values` / `values-night` 两套），随主题变化 |
| `NotesList` 启动后自身的 `Intent` 被改写 | `onCreate()` 里对 `getIntent().setData()` 赋值 | 改为保存到成员变量 `mContentUri`，不再修改启动 Intent |
| `assembleRelease` 因缺少混淆文件失败 | 引用了不存在的 `proguard-rules.txt` | 新增 `app/proguard-rules.pro` 并更新构建脚本 |
| 仪器测试无法编译（`android.test.*` 已被移除） | 旧测试基于 `ProviderTestCase2` / `ActivityInstrumentationTestCase2` | 迁移到 AndroidX Test（`AndroidJUnit4` + `ActivityScenario`），并补齐 `androidTestImplementation` 依赖 |
| `compileSdk 36` / `buildTools 36.0.0` 与本机 SDK 不匹配 | 版本超前于已安装 SDK | 统一为 `compileSdk 35` / `buildTools 35.0.1`，与 `targetSdk 35` 对齐 |

**5. 工程化**
- 补充 `lint` 与 `testOptions` 配置；
- 新增单元测试与仪器测试共 12 项，`./gradlew connectedDebugAndroidTest` 全部通过；
- 完善本 README（要求对照、截图、数据库设计、技术实现、编译测试说明）。

---

## 十、说明

- 演示数据中的 4 条笔记仅用于首次启动展示，可在应用内长按删除。
- 本项目仅用于课程实验学习交流，原始 NotePad 代码版权归 Android Open Source Project 所有。
