# 翻转计时器 (FlipTimer)

一款基于 Android 加速度传感器的翻转计时应用。将手机屏幕朝下开始计时，翻转为屏幕朝上停止计时，通过物理手势实现无干扰的专注计时体验。

## ✨ 功能

- **翻转计时**：屏幕朝下开始，朝上停止，无需点击屏幕
- **前台服务**：后台持续计时，锁屏、切换应用不影响计时
- **历史记录**：查看过往计时记录，按日期分组展示
- **热点图**：可视化每日计时分布，一目了然
- **触感反馈**：翻转启动/停止时振动提示
- **智能过滤**：计时不足 1 分钟不保存记录，避免误触干扰

## 📱 截图

| 主界面       | 历史记录             | 热点图             |
| ------------ | -------------------- | ------------------ |
| 极简计时界面 | 按日期分组的记录列表 | 每日计时时长热力图 |

## 🔧 技术栈

| 类别     | 技术                        |
| -------- | --------------------------- |
| 语言     | Kotlin 1.9.20               |
| UI       | Jetpack Compose + Material3 |
| 架构     | MVVM + Hilt 依赖注入        |
| 数据库   | Room                        |
| 异步     | Kotlin Coroutines + Flow    |
| 最低版本 | Android 8.0 (API 26)        |
| 目标版本 | Android 14 (API 34)         |

## 🏗 架构

```
ui/          → Compose UI + ViewModel（主界面、历史页）
service/     → 前台服务（核心计时运行时）
domain/      → 业务逻辑（计时管理、传感器检测）
data/        → Room 数据库 + Repository
di/          → Hilt 依赖注入模块
```

### 核心流程

1. **OrientationDetector** 以 5Hz 频率读取加速度计，通过低通滤波（α=0.2）处理 Z 轴数据，仅在方向稳定 500ms 后触发事件，翻转间隔至少 1.5 秒防抖
2. **TimerService** 前台服务接收方向事件：
   - `FACE_DOWN` → 插入 `pending` 记录，启动计时
   - `FACE_UP` → 停止计时，标记为 `completed`（不满 1 分钟则丢弃）
   - 服务销毁 → 标记 `pending` 为 `interrupted`
3. **TimerManager** 使用 `SystemClock.elapsedRealtime()` 计时，不受系统时间变化影响，每秒更新

## 🚀 构建

```bash
# Debug 构建
./gradlew assembleDebug

# Release 构建（需配置签名）
./gradlew assembleRelease

# 安装到设备
./gradlew installDebug
```

## 📋 权限

| 权限                 | 用途                 |
| -------------------- | -------------------- |
| `FOREGROUND_SERVICE` | 后台前台服务         |
| `WAKE_LOCK`          | 锁屏保持 CPU 运行    |
| `POST_NOTIFICATIONS` | Android 13+ 通知权限 |

## 📄 版本记录

| 版本 | 更新内容                                  |
| ---- | ----------------------------------------- |
| v2.1 | 计时不满 1 分钟不保存记录                 |
| v2.0 | 极简主界面 + 历史记录 + 热点图 + 触感反馈 |
| v1.0 | 初始版本：翻转计时核心功能                |

## 📝 许可证

MIT License


纯ai vibe coding项目
