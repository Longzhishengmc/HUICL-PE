# HUICL PE

HUICL 启动器的手机版：**我的世界论坛快速访问、国际基岩版下载、在手机上直接玩 Java 版**。

界面与 HUICL 启动器保持同一套风格（侧边抽屉导航、随机欢迎语、6 个主题色、圆角胶囊按钮）。

## 功能

- **主页**：随机欢迎语、玩家名、Minecraft 官网 / 中文 Wiki / Modrinth 快捷入口
- **论坛**：苦力怕论坛、MCBBS、Minecraft Forum、Reddit、MC 百科、Wiki，支持 B 站 / Wiki 搜索
- **基岩版**：官方下载页、Google Play、Microsoft Store、MCPEDL，以及 **苦力怕论坛 · 国际版下载帖**
- **Java 版**：**自带 Java 21 运行时**，列出正式版、一键下载（客户端 / 库 / 资源文件）并启动，离线登录
- **留言**：GitHub Issues 留言 / 查看
- **更新**：GitHub Releases 渠道
- **设置**：玩家名、主题色

> 说明：游戏文件从 Mojang 官方源下载。Java 版启动核心集成自 PojavLauncher（LGPL-3.0），
> 运行在 Android 8.0（API 26）及以上、x86_64 / arm64 设备上；在 QQ 模拟器（Android 13 x86_64）里实测
> Minecraft 1.20.4 可以进入主菜单。

## 截图

![主页](docs/screenshot-home.png)
![Java 版](docs/screenshot-java.png)

## 安装

下载 [Releases](../../releases) 里的 `HUICL-PE.apk` 安装即可，要求 **Android 8.0（API 26）及以上**。

## 构建

不用 Gradle，直接调用 Android SDK 命令行工具（Windows PowerShell）：

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\openjdk\jdk-21.0.8'
powershell -ExecutionPolicy Bypass -File build.ps1
```

需要：

- Android SDK（build-tools 36.0.0、platforms android-35）
- JDK 21
- Python + Pillow（生成图标）

产物：根目录下的 `HUICL-PE.apk`。

### 运行库（不进 git，需自己准备）

Java 版要带上 PojavLauncher 的运行时，这几项体积太大，仓库里不放：

- `src/main/jniLibs/x86_64`、`src/main/jniLibs/arm64-v8a`：从 PojavLauncher gladiolus 的 APK 里的 `lib/<abi>/` 拷出来
- `src/main/assets/components/`：APK 里 `assets/components/`（lwjgl3、caciocavallo17 等）
- `src/main/assets/runtime/jre21`、`jre21_arm64`：APK 里 `assets/components/jre-21/` 的 `universal.tar.xz` + `bin-x86_64` / `bin-arm64` 分别解到这两个目录

下载地址：<https://github.com/PojavLauncherTeam/PojavLauncher/releases/tag/gladiolus>（`PojavLauncher.apk`）。

## 项目结构

```
huicl_pe/
├─ build.ps1                         构建脚本（aapt2 → javac → d8 → PackDex → zipalign → apksigner）
├─ src/main/AndroidManifest.xml
├─ src/main/java/com/huicl/pe/
│    MainActivity.java               WebView 外壳 + JS 桥 + 游戏 SurfaceView
│    Mc.java                         Minecraft 版本清单 / 下载 / 参数拼装
│    JavaBoot.java                   内嵌 JRE 与 JNI 库加载、启动 JVM
│    Instance…（略）
├─ src/main/java/com/oracle/dalvik/VMLauncher.java      PojavLauncher 的 VMLauncher
├─ src/main/java/net/kdt/pojavlaunch/…                 JREUtils / Logger / MainActivity / ExitActivity
├─ src/main/java/org/lwjgl/glfw/…                      CallbackBridge / GrabListener / keycode
├─ src/main/assets/index.html         整个界面（HTML/CSS/JS 单文件）
├─ src/main/assets/runtime/           内嵌 JRE 21（jre21 / jre21_arm64）
├─ src/main/assets/components/        lwjgl3、caciocavallo17
├─ src/main/jniLibs/                  PojavLauncher 的 native 库（gl4es / ltw / OSMesa / lwjgl …）
├─ src/main/res/mipmap/ic_launcher.png
├─ tools/IconGen.py                   图标生成
├─ tools/PackDex.py                   把 classes.dex + jniLibs 打进 apk
└─ keystore/huicl.jks                 自签名 key（仅供个人安装使用）
```

## 第三方组件

- [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher)（LGPL-3.0）——Java 运行时启动核心（JREUtils、VMLauncher、CallbackBridge 等）
- PojavLauncher 的 OpenJDK 21 运行时、LWJGL 3、GL4ES / LTW / OSMesa、Caciocavallo
- 详细许可证见各项目仓库

## 版本号规则

`主.次.修`：大更新加第一位（后几位归零）、新功能加第二位、bug 修复加第三位。

## 协议

[GNU General Public License v3.0](LICENSE)

作者：Longzhisheng
