# FlipTimer v2.0 需求文档

> 版本：v2.0 | 日期：2026-06-18 | 基于 v1.0 增量迭代

---

## 一、概述

在 v1.0 核心翻转计时能力的基础上，v2.0 聚焦三个方向：

1. **极简主界面** — 主屏只保留计时器，其余信息移走
2. **历史记录独立页** — 滑动进入，按日期归纳，热点图可视化
3. **触感反馈** — 翻转触发/结束时提示音 + 震动

---

## 二、主界面极简化

### 2.1 当前状态（v1.0）

主界面从上到下包含：
- TopAppBar（"翻转计时"）
- 计时器显示（图标 + HH:MM:SS + 状态文字）
- 操作说明卡片
- 统计概览（完成次数 + 累计时长）
- 最近 5 条记录
- Service 状态指示灯

### 2.2 目标状态（v2.0）

主界面仅保留两个元素：

| 保留 | 说明 |
|------|------|
| **计时器数字** | HH:MM:SS，大字号居中，等待态/计时态切换 |
| **翻转图标** | 朝下/朝上图标，替代文字直接传达状态 |

移除的内容：
- ~~TopAppBar 标题~~ → 整个 TopAppBar 去掉，给计时器腾出空间
- ~~操作说明卡片~~ → 去掉，翻转图标本身即传达操作意图
- ~~引导文字~~ → 去掉，图标 + 计时数字已足够表达状态
- ~~统计概览~~ → 移到历史页
- ~~最近记录列表~~ → 移到历史页
- ~~Service 状态指示灯~~ → 去掉（通知栏已有常驻通知）

滑动提示：仅保留底部一个简洁的箭头/圆点图案暗示可滑动，不配文字

### 2.3 布局草案

```
┌─────────────────────────────┐
│                             │
│         (空白留白)           │
│                             │
│         🔄 / 📱             │  ← 翻转图标 (56dp)，直接表达状态
│                             │
│       00:15:42              │  ← 计时数字 (64sp, 等宽)
│                             │
│         (空白留白)           │
│                             │
│           ▼                 │  ← 底部滑动提示图案（无文字）
│                             │
└─────────────────────────────┘
```

计时态与等待态的视觉差异：
- **等待态**：图标灰色半透明，数字灰色 48sp，背景安静
- **计时态**：图标蓝色主色，数字蓝色 64sp，可考虑加入微弱的呼吸动效（背景 pulse）

---

## 三、页面导航：滑动切换

### 3.1 方案

使用 **HorizontalPager**（Compose Foundation 的 `HorizontalPager`）实现左右滑动切换：

- **第 0 页**：计时器主界面（默认）
- **第 1 页**：历史记录页

滑动方向：左滑 → 进入历史；右滑 → 回到计时器。

### 3.2 交互细节

| 行为 | 说明 |
|------|------|
| **默认位置** | 打开 App 总是在计时器页（page 0） |
| **滑动过渡** | 页面跟随手指滑动，松手后 snap 到最近页 |
| **指示器** | 底部显示小圆点指示当前页（类似 ViewPager indicator） |
| **返回键** | 在历史页按返回 → 切回计时器页（而非退出 App） |
| **计时中滑动** | 计时过程中仍可滑动查看历史，后台计时不受影响 |

### 3.3 技术选型

```kotlin
// Compose Foundation
implementation("androidx.compose.foundation:foundation") // 已有

// HorizontalPager
@OptIn(ExperimentalFoundationApi::class)
HorizontalPager(pageCount = 2) { page ->
    when (page) {
        0 -> TimerPage()
        1 -> HistoryPage()
    }
}
```

---

## 四、历史记录页

### 4.1 页面结构

```
┌─────────────────────────────┐
│  ← 返回   历史记录    ⋮ 菜单  │  ← TopAppBar
├─────────────────────────────┤
│  完成 128 次   累计 42h30m   │  ← 统计概览卡片
├─────────────────────────────┤
│        热点图               │  ← 日历热点图
│  一 二 三 四 五 六 日        │
│  ░ ░ ░ ░ ░ █ ░            │
│  ░ ░ █ ░ ░ ░ ░            │
│  ...                        │
├─────────────────────────────┤
│  📅 2026-06-18              │  ← 按日期分组的记录
│    🕐 09:15  ───  25m30s    │
│    🕐 14:30  ───  42m10s    │
│    🕐 16:20  ───  18m00s    │
│  📅 2026-06-17              │
│    🕐 10:00  ───  30m00s    │
│  ...                        │
└─────────────────────────────┘
```

### 4.2 统计数据卡片

#### 数据联动

统计卡片的数据与热点图选中日期联动：

| 状态 | 卡片显示 |
|------|---------|
| **默认（无选中）** | 显示**今日**的完成次数和累计时长 |
| **点击热点图某格** | 切换为**该日期**的完成次数和累计时长，同时下方列表滚动到该日期 |
| **再次点击已选中格** | 取消选中，恢复默认（今日） |

#### 卡片内容

- **完成次数**（仅 `completed` 状态）
- **累计时长**（中文格式，如"1小时25分钟"）
- 选中非今日日期时，卡片左上角显示日期标签（如"6月15日"），提示当前查看的是历史数据
- **中断次数**（当天 `interrupted` 记录数，仅在有中断时显示，无中断则隐藏）

#### 视图状态切换

```
默认态:  [ 今日 ]  完成 3 次  ·  累计 1h25m          ← 点击热力图后
                                                         ↓
选中态:  [ 6月15日 ]  完成 2 次  ·  累计 42m    ✕      ← 可点击 ✕ 回到默认态
```

数据来源：计算逻辑在 `DateAggregator` 中完成，基于 `TimerRepository` 拉取的全部已完成记录在 Kotlin 端按日期聚合。

### 4.3 日历热点图

#### 设计

类似 GitHub 贡献图，横向为星期（周一~周日），纵向为周次，每个格子代表一天。

```
      Mon Tue Wed Thu Fri Sat Sun
W1    ░░  ░░  ░░  ░░  ░░  ██  ░░   ← Jun 1-7
W2    ░░  ▓▓  ░░  ░░  ██  ░░  ░░   ← Jun 8-14
W3    ██  ▓▓  ░░  ██  ░░  ░░  ░░   ← Jun 15-21 (本周)
```

#### 颜色映射

按当日累计计时时长分 5 档：

| 级别 | 当日时长 | 颜色 |
|------|---------|------|
| 0 | 0（无记录） | `#F0F0F0`（浅灰） |
| 1 | 1~30 分钟 | `#C8E6C9`（浅绿） |
| 2 | 30~60 分钟 | `#66BB6A`（中绿） |
| 3 | 60~120 分钟 | `#2E7D32`（深绿） |
| 4 | > 120 分钟 | `#1B5E20`（墨绿） |

#### 数据查询

需要新增 DAO 查询：按日期聚合每日总时长。

```sql
-- 伪 SQL：按天聚合 completed 记录的 duration_ms
SELECT 
    DATE(start_time / 1000, 'unixepoch') as date,
    SUM(duration_ms) as total_ms
FROM time_record 
WHERE status = 'completed'
GROUP BY date
```

#### 交互

- 默认显示最近 12 周（约 3 个月）
- 点击某个格子 → 下方列表自动滚动到对应日期
- 长按格子 → 弹出 tooltip 显示 "6月18日 1h25m"

### 4.4 按日期分组的记录列表

#### 分组逻辑

- 以**自然日**为分组单位（00:00 ~ 23:59）
- 按日期倒序排列（最新在上面）
- 每个日期组显示：
  - 日期标签（如"2026-06-18 周三"，当日显示"今天"）
  - 该日所有记录条目
  - 该日合计时长

#### 每条记录显示

| 字段 | 格式 |
|------|------|
| 开始时间 | `HH:mm`（如 `09:15`） |
| 持续时长 | `HH:mm:ss`（如 `25:30`） |
| 状态 | 完成（无标记）/ 中断（红色标记 `⚠`） |

#### 实现要点

- 复用现有 `TimeRecordEntity`，新增 DAO 查询获取所有记录（或分页）
- 在 ViewModel 层用 `groupBy` 按日期分组
- 使用 `LazyColumn` + `stickyHeader` 实现日期标题吸顶

### 4.5 数据导出与分享

#### 导出入口

历史页 TopAppBar 右侧 `⋮` 菜单中放置"导出"按钮，点击后弹出导出内容选择对话框。

#### 导出内容选项

| 选项 | 内容 | 格式 | 说明 |
|------|------|------|------|
| **热点图卡片** | 12 周热点图 + 统计摘要 | SVG | 适合分享到社交平台，视觉效果好 |
| **全部记录表格** | 所有历史记录（时间 + 时长 + 状态） | CSV | 适合进一步分析处理 |
| **当前日期记录** | 选中日期的记录明细 | SVG | 单日总结卡片 |

默认选项为**热点图卡片 (SVG)**，另两个选项为备选。

#### SVG 热点图卡片设计

```
┌────────────────────────────────────┐
│         📱 FlipTimer 计时报告       │
│                                     │
│    (12周日历热点图，绿色方块矩阵)      │
│                                     │
│    📊 统计                           │
│    累计完成  128 次                  │
│    累计时长  42 小时 30 分钟          │
│    日均时长  25 分钟                  │
│                                     │
│    数据范围  2026-03-24 ~ 2026-06-18 │
│    导出时间  2026-06-18 15:30        │
└────────────────────────────────────┘
```

#### SVG 生成方案

在 Kotlin 端直接拼接 SVG 字符串（不依赖第三方库），利用 Android 的 `FileProvider` 写入缓存目录，再通过 `ShareCompat` 或 `Intent.ACTION_SEND` 调起系统分享。

#### 分享流程

```
⋮ → 导出 → 选择格式(SVG热点图/CSV/单日SVG) → 写入缓存 → 调起系统分享Sheet
```

- 文件写入 `context.cacheDir/export/` 目录
- 使用 `FileProvider` 生成 content URI（需在 Manifest 中注册）
- 分享 Intent：`Intent.ACTION_SEND` + `type = "image/svg+xml"` 或 `"text/csv"`
- SVG 文件同时附带 `text/plain` 文本摘要作为备选分享方式

#### 新增工具类

| 文件 | 说明 |
|------|------|
| `util/SvgExporter.kt` | SVG 字符串生成（热点图卡片 + 单日摘要卡片） |
| `util/CsvExporter.kt` | CSV 数据导出 |

#### AndroidManifest 新增

```xml
<provider
    android:name="androidx.core.content.FileProvider"
    android:authorities="${applicationId}.fileprovider"
    android:exported="false"
    android:grantUriPermissions="true">
    <meta-data
        android:name="android.support.FILE_PROVIDER_PATHS"
        android:resource="@xml/file_paths" />
</provider>
```

新增 `res/xml/file_paths.xml` 配置缓存目录路径。

### 4.6 数据查询扩展

需要在 `TimeRecordDao` 中新增：

```kotlin
// 获取所有已完成/中断记录（用于历史列表）
@Query("SELECT * FROM time_record WHERE status != 'pending' ORDER BY start_time DESC")
fun getAllRecords(): Flow<List<TimeRecordEntity>>

// 按日期聚合每日总时长
@Query("""
    SELECT DATE(start_time / 1000, 'unixepoch') as date,
           SUM(duration_ms) as total_ms
    FROM time_record 
    WHERE status = 'completed'
    GROUP BY date
    ORDER BY date DESC
""")
fun getDailyAggregation(): Flow<List<DailySummary>>
```

> 注：Room 不支持直接返回非 Entity 的 data class，需要用 `@RawQuery` 或返回 `List<Pair<...>>` 包装。考虑到复杂度，可以在 Repository 层拉取全部 completed 记录后在 Kotlin 端做 `groupBy` + `sumOf`。

---

## 五、提示音与震动反馈

### 5.1 触发时机

| 事件 | 反馈 |
|------|------|
| **计时开始**（检测到 FACE_DOWN 并确认） | 短提示音 + 短震动 |
| **计时结束**（检测到 FACE_UP 并确认） | 提示音（区分于开始）+ 短震动 |
| **异常中断** | 仅通知栏提示，不发声/震动 |

### 5.2 提示音设计

#### 方案选择

| 方案 | 优点 | 缺点 |
|------|------|------|
| A. 系统通知音效 | 简单，无需资源文件 | 无法自定义，可能太响 |
| B. 自定义音频资源 | 可定制，体验好 | 需要 .ogg/.mp3 资源文件 |
| **C. ToneGenerator（推荐）** | 系统级音频生成，无需资源文件，可控 | 音色有限 |

建议使用 **ToneGenerator** + **AudioManager**：纯代码生成提示音，无需额外音频文件。

#### 具体音效

| 事件 | 音调 | 时长 | 效果 |
|------|------|------|------|
| 计时开始 | `ToneGenerator.TONE_PROP_ACK` (低音确认) | 80ms | "嘀" |
| 计时结束 | `ToneGenerator.TONE_PROP_NACK` (高音) 连续 2 声 | 80ms × 2 | "嘀嘀" |

```kotlin
val toneGenerator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
toneGenerator.startTone(ToneGenerator.TONE_PROP_ACK, 80)  // 开始
toneGenerator.startTone(ToneGenerator.TONE_PROP_NACK, 80)  // 结束
```

### 5.3 震动反馈

使用 `Vibrator` + `VibrationEffect`：

```kotlin
val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
// 短震 50ms
vibrator.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
```

| 事件 | 震动时长 |
|------|---------|
| 计时开始 | 50ms 单次 |
| 计时结束 | 50ms × 2（间隔 100ms） |

### 5.4 静音模式适配

- 检测系统静音/DND 模式：`AudioManager.ringerMode`
- 静音模式下跳过提示音，仅保留震动（或按系统设置）
- 未来可在设置页中提供开关（v2 暂不做设置页，功能默认开启）

### 5.5 实现位置

逻辑放在 `TimerService` 中，在 `onFlipFaceDown()` 和 `onFlipFaceUp()` 的确认触发点调用。

需要新增：
- `domain/FeedbackManager.kt` — 封装音效 + 震动逻辑
- Hilt 注入到 `TimerService`

---

## 六、UI 细节

### 6.1 主题与颜色

沿用 v1.0 的浅色主题，不做变更。v2 不引入暗色模式。

### 6.2 字体与排版

| 元素 | 字号 | 字重 | 字体 |
|------|------|------|------|
| 计时数字（等待态） | 48sp | Bold | Monospace |
| 计时数字（计时态） | 64sp | Bold | Monospace |
| 日期标题 | 14sp | Medium | Default |
| 记录条目时间 | 14sp | Normal | Monospace (时长) / Default |
| 统计数字 | 24sp | Bold | Default |

### 6.3 动画

| 场景 | 动画 |
|------|------|
| 翻页切换 | HorizontalPager 自带滑动 |
| 计时态 ↔ 等待态 | AnimatedContent + fadeIn/fadeOut（v1 已有，保留） |
| 计时态背景 | 可选的呼吸灯效果 — 主色 alpha 在 0.05~0.10 间 2s 周期循环 |
| 热点图格子 | 首次显示时从左到右逐个淡入 |

---

## 七、数据层变更

### 7.1 数据库

无需新增表或字段。v1 的 `time_record` 表结构已足够。

### 7.2 新增 DAO 查询

```kotlin
// 按日期聚合（在 Kotlin 端完成 groupBy，Room 只返回原始数据）
@Query("SELECT * FROM time_record WHERE status = 'completed' ORDER BY start_time DESC")
fun getAllCompletedRecords(): Flow<List<TimeRecordEntity>>
```

### 7.3 ViewModel 变更

| ViewModel | 变更 |
|------|------|
| `MainViewModel` | 大幅简化，只保留计时状态轮询 + 格式化工具 |
| `HistoryViewModel`（新增） | 加载统计数据、热点图数据、分组记录列表 |

### 7.4 Repository 扩展

```kotlin
fun getAllCompletedRecords(): Flow<List<TimeRecordEntity>>
```

---

## 八、文件变更清单

### 新增文件

| 文件 | 说明 |
|------|------|
| `ui/HistoryScreen.kt` | 历史记录页 Composable（含热点图、统计卡片、分组列表） |
| `ui/HistoryViewModel.kt` | 历史页 ViewModel（数据聚合、日期选中状态管理） |
| `domain/FeedbackManager.kt` | 提示音 + 震动管理器 |
| `util/DateAggregator.kt` | 日期分组 + 热点图数据聚合工具 |
| `util/SvgExporter.kt` | SVG 字符串生成（热点图卡片 + 单日摘要卡片） |
| `util/CsvExporter.kt` | CSV 数据导出 |
| `res/xml/file_paths.xml` | FileProvider 路径配置（分享功能） |
| `docs/v2-requirements.md` | 本文档 |

### 修改文件

| 文件 | 变更内容 |
|------|------|
| `ui/MainScreen.kt` | 极简化：去掉 TopAppBar/卡片/统计/记录/指示灯/引导文字，仅保留计时器 + 图标；外层包裹 HorizontalPager |
| `ui/MainViewModel.kt` | 移除统计数据收集逻辑，精简为仅计时状态轮询 |
| `service/TimerService.kt` | 注入 FeedbackManager，在翻转触发点调用反馈 |
| `data/db/TimeRecordDao.kt` | 新增 `getAllCompletedRecords()` 查询 |
| `data/repository/TimerRepository.kt` | 新增对应方法 |
| `di/AppModule.kt` | 可能无需变更（FeedbackManager 用 `@Inject constructor`） |
| `app/src/main/AndroidManifest.xml` | 新增 FileProvider 声明（分享功能） |

### 不改动的文件

| 文件 | 原因 |
|------|------|
| `domain/OrientationDetector.kt` | 翻转检测逻辑不变 |
| `domain/TimerManager.kt` | 计时逻辑不变 |
| `data/db/TimeRecordEntity.kt` | 表结构不变 |
| `data/db/AppDatabase.kt` | 无 schema 变更 |
| `util/TimeFormatter.kt` | 现有格式化方法够用，DateAggregator 独立新增 |
| `ui/theme/Theme.kt` | 主题不变 |

---

## 九、待定 / 未来考虑

以下功能不在 v2.0 范围内，可留到 v3+：

- 设置页面（灵敏度调节、音效开关、主题切换）
- 桌面 Widget
- 标签/分类系统
- 暗色主题
- 自动化测试
- 更多统计维度（周报/月报/平均时长趋势图）
- JSON 格式导出

---

## 十、验收标准

1. [ ] 主界面只显示计时器数字 + 翻转图标，无文字、无 TopAppBar、无卡片
2. [ ] 左右滑动可在计时器与历史页之间切换，底部有页面指示器圆点
3. [ ] 计时过程中可滑动查看历史，计时不中断
4. [ ] 统计卡片默认显示**今日**完成次数和累计时长
5. [ ] 点击热点图格子，统计卡片切换为该日期数据，列表滚动到对应日期
6. [ ] 再次点击已选中格子或点 ✕，恢复默认（今日）
7. [ ] 热点图显示最近 12 周，5 档颜色映射（0 / 1~30min / 30~60min / 60~120min / >120min）
8. [ ] 记录按日期分组、日期倒序排列，日期标题吸顶（stickyHeader）
9. [ ] 中断记录在列表中带红色 ⚠ 标记
10. [ ] 翻转朝下（开始计时）有提示音 + 50ms 震动
11. [ ] 翻转朝上（结束计时）有双声提示音 + 双次震动（间隔 100ms）
12. [ ] 静音模式下跳过提示音，保留震动
13. [ ] 在历史页按系统返回键回到计时器页
14. [ ] 导出菜单提供三种选项：热点图卡片 SVG / 全部记录 CSV / 当前日期 SVG
15. [ ] 导出后调起系统分享 Sheet，可分享到其他应用
16. [ ] 长按热点图格子弹出 tooltip 显示日期和时长
