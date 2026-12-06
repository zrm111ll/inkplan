# INKPLAN · 手写日程

[中文](#中文说明) | [English](#english)

---

<a id="中文说明"></a>

## 中文说明

一款专注于 **「纸质手写每日计划拍照识别 → 智能分条 → 可打勾日程与待办」** 的原生 Android 应用（Kotlin + Jetpack Compose + Room）。

**100% 纯离线免费运行**：不申请网络权限、不接入任何付费大模型或云端 OCR API，所有图像处理、文字识别与 SQLite 数据存储全部在手机本地完成。

### 核心特性

1. **双引擎纯离线 OCR（免费、可切换）**
   - **主引擎：PP-OCR（v4 / v5）ONNX Runtime 端侧版**：开源免费（Apache-2.0），对中文手写、横线本与复杂纸面适应度更高。支持编译前打包进 APK，也支持在手机端 **「设置」** 中一键导入本地 `.onnx` 模型文件（随时升级 PP-OCRv5 或高精度 Server 模型）。
   - **零配置兜底引擎：Google ML Kit Text Recognition v2（中文内置版）**：已内置在安装包中，无需联网、不依赖 Google Play 服务，首次安装打开即可直接离线识别。
   - **自动路由**：默认 **「自动（优先 PP-OCR）」** 模式——若已安装 PP-OCR 模型则优先调用；未安装时自动无缝切换为内置 ML Kit 中文引擎。

2. **拍照预处理与智能分条**
   - **拍照 / 相册选图 / 示例测试**：自动读取 EXIF 方向，避免拍照横置；内置示例手写计划可一键体验完整流程。
   - **自由框选与旋转**：支持四角与框内拖拽框选所需区域、90° 旋转。
   - **纸面增强算法（纯本地像素处理）**：提供「原图」「纸面增强（去阴影/提对比度）」「高对比黑白（弱化横线与纸纹干扰）」三种模式。
   - **手写计划智能解析器**：自动识别 `09:00-10:30`、`下午2点半`、`晚上8点` 等中英文时间段，剥离 `1.` / `□` / `-` / `•` 等编号与勾选框，识别 `★` / `重要` 等高优标记并推断分类（工作 / 学习 / 健康 / 生活 / 日程），同时识别标题中的日期。
   - **原图对照校对**：识别后与裁剪原图上下对照，支持修改错字、勾选过滤、**合并到上一条**、**拆分成两条**、补加条目、按编辑后原文重新分条，确认后一键导入为可打勾日程。

3. **日常日程与待办管理**
   - **今日视图**：7 天周日期条（含完成度圆点）、完成进度条、**时间日程**与**待办清单**分区展示、搜索与分类筛选、隐藏已完成。
   - **未完成顺延**：支持单条顺延到明天，以及过期未完成待办一键顺延到今天。
   - **本地定时提醒**：通过 Android `AlarmManager` + 本地通知在到点时提醒（无后台推送依赖）。
   - **日历与扫描历史**：月历打卡点与月度统计、最近手写扫描批次与识别原文回溯。
   - **JSON 本地备份**：一键导出复制 / 粘贴导入全部待办数据。
   - **多语言界面与解析**：支持 **跟随系统 / 简体中文 / 繁體中文 / English / 日本語** 实时切换（含桌面应用名多语言适配），并同步支持对应语言的日期、AM/PM、`午前/午後/時/時半` 与分类解析。

### 下载安装包（预编译 APK）

前往 [GitHub Releases](https://github.com/zrm111ll/inkplan/releases/latest) 下载最新 `INKPLAN-handwriting-ocr-v1.1.0.apk`：
- 支持 **Android 8.0+（API 26+）**
- 预编译安装包已内置 **PP-OCRv4 ONNX 模型** 与 **Google ML Kit 中文离线引擎**，安装即可纯离线使用

### 目录结构

```text
.
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── scripts/
│   └── download_ppocr_models.sh         # 一键下载免费 PP-OCRv4 ONNX 模型脚本
└── app/
    ├── build.gradle.kts
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── assets/ocr/              # 放置 det.onnx / rec.onnx / keys.txt 即内置到 APK
        │   └── java/com/inkplan/handwriting/
        │       ├── MainActivity.kt
        │       ├── i18n/                # 多语言配置与界面文案（简中/繁中/EN/JA）
        │       ├── data/                # Room 数据库、偏好设置、JSON 备份编解码
        │       ├── reminder/            # 本地闹钟调度与通知接收器
        │       ├── ocr/                 # 图像增强、PP-OCR ONNX 引擎、ML Kit 引擎、智能分条解析器
        │       └── ui/                  # 极简暖白纸感/深色水墨主题、ViewModel、今日/扫描/日历/设置界面
        └── test/
            └── java/com/inkplan/handwriting/ocr/HandwrittenPlanParserTest.kt
```

### 从源码构建

#### 1. 基础构建（开箱即用，含 ML Kit 离线识别）
1. 使用 **Android Studio**（Ladybug / 2024.2+ 或更高版本，需 JDK 17+）打开本仓库根目录。
2. 等待 Gradle Sync 完成。
3. 连接安卓真机或启动模拟器，点击 **Run** 编译安装 APK（已自带 Google ML Kit 中文离线模型，断网即可识别），或执行：
   ```bash
   ./gradlew assembleRelease
   ```

#### 2. 启用 PP-OCRv4 / v5（强烈推荐，中文手写识别更准）
**方式 A：编译前打包进 APK（推荐）**
```bash
bash scripts/download_ppocr_models.sh
```
*(若访问 HuggingFace 较慢，可改用镜像：`HF_BASE=https://hf-mirror.com/SWHL/RapidOCR/resolve/main bash scripts/download_ppocr_models.sh`)*  
下载完成后重新编译 APK，`det.onnx`、`rec.onnx`、`keys.txt` 会自动随安装包内置。

**方式 B：安装 APK 后在手机端导入**  
将任意兼容 PaddleOCR / RapidOCR 的 `det.onnx`、`rec.onnx` 和 `keys.txt` 拷贝到手机，打开 App 的 **「设置」→「双引擎模型状态与本地导入」** 分别选择导入即可立即生效（支持后续直接替换为 PP-OCRv5 模型）。

### 隐私声明与开源协议

- **零网络权限**：应用不申请 `INTERNET` 权限，所有数据与 OCR 推理完全保存在本地设备中。
- 本项目基于 [MIT License](LICENSE) 开源；内置/脚本下载的 PP-OCR 模型遵循 Apache-2.0 协议。

---

<a id="english"></a>

## English

A native Android application (Kotlin + Jetpack Compose + Room) built around **photographing handwritten daily paper plans → offline OCR → smart schedule parsing → checkable schedules & to-dos**.

**100% Offline & Free**: Requests zero network permissions and uses no paid LLMs or cloud OCR APIs. All image preprocessing, OCR inference, and SQLite persistence run completely on-device.

### Key Features

1. **Dual Offline OCR Engines (Free & Switchable)**
   - **Primary Engine: PP-OCR (v4 / v5) via ONNX Runtime**: Open-source (Apache-2.0) and well-suited for Chinese handwriting, ruled notebooks, and complex paper textures. Can be bundled into the APK at build time or imported directly on-device via **Settings** (easily upgradable to PP-OCRv5 or server models).
   - **Zero-Setup Fallback: Google ML Kit Text Recognition v2 (Bundled Chinese)**: Built directly into the APK with no internet or Google Play Services required—works offline out of the box on first launch.
   - **Auto Routing**: Defaults to **Auto (Prefer PP-OCR)**—uses PP-OCR when models are installed and falls back seamlessly to the bundled ML Kit engine otherwise.

2. **Image Preprocessing & Smart Plan Parsing**
   - **Camera / Gallery / Built-in Sample**: Auto-handles EXIF orientation and includes a built-in handwritten sample plan to test the full flow immediately.
   - **Free Crop & 90° Rotation**: Drag corners or frame area freely and rotate in 90° steps.
   - **Local Paper Enhancement**: Switch between *Original*, *Paper Enhance* (shadow removal & contrast boost), and *High-Contrast B&W* (suppresses ruled lines and paper grain).
   - **Smart Handwriting Plan Parser**: Recognizes English & Chinese time ranges (`09:00-10:30`, `下午2点半`, `晚上8点`), strips bullet/checkbox prefixes (`1.`, `□`, `-`, `•`), detects priority markers (`★`, `重要`), infers categories (Work / Study / Health / Life / Schedule), and extracts header dates.
   - **Side-by-Side Proofreading**: Compare parsed items directly below the cropped photo, edit typos, toggle items, **merge with previous**, **split into two**, add missing entries, or re-parse from edited raw text before importing.

3. **Daily Schedule & Task Management**
   - **Today View**: 7-day week strip with completion dots, progress bar, separate **Timed Schedule** and **To-Do List** sections, search, category filter, and hide-completed toggle.
   - **Postpone Unfinished Tasks**: Postpone individual tasks to tomorrow or batch-reschedule overdue tasks to today.
   - **Local Reminders**: Scheduled via Android `AlarmManager` + local notifications (no push service required).
   - **Calendar & Scan History**: Monthly check-in calendar with stats and recent scan history trace-back.
   - **Local JSON Backup**: One-tap export/copy and paste/import for all task data.
   - **Multi-Language UI & Parser**: Live in-app switching across **Follow System / 简体中文 / 繁體中文 / English / 日本語** (including localized launcher names), plus localized date, AM/PM, Japanese (`午前/午後/時/時半`), and category parsing.

### Download Prebuilt APK

Download the latest `INKPLAN-handwriting-ocr-v1.1.0.apk` from [GitHub Releases](https://github.com/zrm111ll/inkplan/releases/latest):
- Requires **Android 8.0+ (API 26+)**
- Pre-bundled with both **PP-OCRv4 ONNX models** and the **Google ML Kit bundled Chinese engine** for instant offline use

### Project Structure

```text
.
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── scripts/
│   └── download_ppocr_models.sh         # Helper script to download Apache-2.0 PP-OCRv4 ONNX models
└── app/
    ├── build.gradle.kts
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── assets/ocr/              # Place det.onnx / rec.onnx / keys.txt here to bundle into APK
        │   └── java/com/inkplan/handwriting/
        │       ├── MainActivity.kt
        │       ├── i18n/                # Multi-language localization (ZH-CN/ZH-TW/EN/JA)
        │       ├── data/                # Room database, preferences, JSON backup codec
        │       ├── reminder/            # Local AlarmManager scheduler & notification receiver
        │       ├── ocr/                 # Image preprocessing, PP-OCR ONNX, ML Kit, plan parser
        │       └── ui/                  # Warm paper / dark ink theme, ViewModel, screens
        └── test/
            └── java/com/inkplan/handwriting/ocr/HandwrittenPlanParserTest.kt
```

### Build from Source

#### 1. Basic Build (Out-of-the-Box with Bundled ML Kit)
1. Open the repository root in **Android Studio** (Ladybug / 2024.2+ with JDK 17+).
2. Wait for Gradle Sync to finish.
3. Click **Run** on an Android device/emulator, or run:
   ```bash
   ./gradlew assembleRelease
   ```

#### 2. Bundle PP-OCRv4 / v5 Models (Recommended for Chinese Handwriting)
**Option A: Bundle at build time**
```bash
bash scripts/download_ppocr_models.sh
```
Then rebuild the APK; `det.onnx`, `rec.onnx`, and `keys.txt` will be packaged automatically.

**Option B: Import on-device after installation**  
Copy compatible PaddleOCR/RapidOCR `det.onnx`, `rec.onnx`, and `keys.txt` files to your phone and import them under **Settings → Dual-Engine Model Status & Local Import**.

### Privacy & License

- **No Internet Permission**: The app does not declare `android.permission.INTERNET`. Everything stays on your device.
- Released under the [MIT License](LICENSE). Bundled/downloaded PP-OCR models are licensed under Apache-2.0.
