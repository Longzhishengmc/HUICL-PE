# HUICL PE

HUICL 启动器的手机版小工具：**我的世界论坛快速访问、国际基岩版下载指引、在手机上玩 Java 版**。

界面与 HUICL 启动器保持同一套风格（侧边抽屉导航、随机欢迎语、6 个主题色、圆角胶囊按钮）。

## 功能

- **主页**：随机欢迎语、玩家名、Minecraft 官网 / 中文 Wiki / Modrinth 快捷入口
- **论坛**：苦力怕论坛、MCBBS、Minecraft Forum、Reddit、MC 百科、Wiki，支持 B 站 / Wiki 搜索
- **基岩版**：官方下载页、Google Play、Microsoft Store、MCPEDL
- **Java 版**：PojavLauncher / Fold Craft Launcher 下载链接，自动查询 GitHub 最新版本
- **留言**：GitHub Issues 留言 / 查看
- **更新**：GitHub Releases 渠道
- **设置**：玩家名、主题色

> 说明：HUICL PE 只是一个导航 / 下载入口工具，不包含游戏本体，也不提供任何绕过正版验证的途径。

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

## 项目结构

```
huicl_pe/
├─ build.ps1                         构建脚本（aapt2 → javac → d8 → zipalign → apksigner）
├─ src/main/AndroidManifest.xml
├─ src/main/java/com/huicl/pe/MainActivity.java    WebView 外壳 + JS 桥
├─ src/main/assets/index.html         整个界面（HTML/CSS/JS 单文件）
├─ src/main/res/mipmap/ic_launcher.png
├─ tools/IconGen.py                   图标生成
├─ tools/PackDex.py                   把 classes.dex 打进 apk
└─ keystore/huicl.jks                 自签名 key（仅供个人安装使用）
```

## 版本号规则

`主.次.修`：大更新加第一位（后几位归零）、新功能加第二位、bug 修复加第三位。

## 协议

[MIT](LICENSE)

作者：Longzhisheng
