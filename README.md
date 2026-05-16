# 比赛计时提醒 APK

这是一个 Kotlin + 原生 Android XML 的比赛现场计时提醒项目，不依赖后端，不使用语音提醒。

## 功能

- 总时长 15 分钟，正向秒表计时。
- 0:00 ~ 8:00：答辩阶段。
- 8:00 ~ 15:00：问答阶段。
- 6:00、8:00、13:00、15:00 自动弹出文字提醒并震动。
- 15:00 自动停止计时，阶段显示“比赛结束”。
- 支持开始/暂停、继续、重置、下一组选手。
- 重置/下一组选手会清空提醒状态。
- 竖屏显示，计时期间屏幕不自动息屏。

## 用 Android Studio 运行

1. 解压本项目。
2. Android Studio 选择 File > Open，打开 `CompetitionTimerApk` 文件夹。
3. 等待 Gradle Sync 完成。
4. 连接安卓手机或启动模拟器。
5. 点击 Run 按钮运行。

## 打包 debug APK

方式一：Android Studio 菜单：

Build > Build App Bundle(s) / APK(s) > Build APK(s)

方式二：如果你的电脑已经有 Gradle 或 Android Studio 自动配置好 Gradle，可在项目根目录执行：

```bash
gradle assembleDebug
```

生成路径一般是：

```text
app/build/outputs/apk/debug/app-debug.apk
```

注意：本压缩包未附带 Gradle Wrapper 的 jar 文件，所以命令行更推荐用 Android Studio 菜单打包，或者由 Android Studio 为项目配置 Gradle 后再执行命令。
