# 息屏管家 (Screen Keeper)

远程控制安卓手机的**亮度**、**立即息屏**与**定时息屏**。

典型场景：家人睡着后手机还亮着、视频一直放，走近就会吵醒他。用它可以从自己的手机/电脑上，**安静地远程把对方屏幕关掉或调暗**，不必走过去碰他的手机。

系统由两部分组成（**monorepo**）：

- **控制服务端 + 网页控制台**（`web/`，Next.js）：你打开网页发指令、看设备状态。
- **安卓 App**（`android/`，Kotlin）：装在目标手机上，后台轮询服务端并执行息屏 / 调亮度 / 定时息屏。

手机与控制台通过一个**共享访问口令**（`CONTROL_TOKEN`）互相认证。

---

## 工作原理

```
网页控制台 ──下发指令──▶ 服务端(指令队列/定时配置) ◀──轮询&执行── 安卓App(目标手机)
```

- 立即息屏 / 调亮度：进入服务端队列，手机下次轮询（默认 5 秒）时取走并执行。
- 定时息屏（一次性、每日重复）：作为“计划”下发给手机，手机用系统闹钟（AlarmManager）在本地精确触发，**即使临时断网也能按时息屏**，重启后自动恢复。
- 息屏 = 通过“设备管理员”权限调用 `lockNow()` 锁屏关屏；调亮度 = 通过“修改系统设置”权限写入系统亮度。

---

## 一、运行控制服务端

需要 Node.js 18+。

```bash
cd web
npm install
CONTROL_TOKEN=你的口令 npm run dev
```

默认监听 `http://0.0.0.0:43127`。在浏览器打开后输入上面的口令即可进入控制台。

> 手机需要能访问到这台服务器。局域网内可直接用本机内网 IP（如 `http://192.168.1.10:43127`）。若要在外网控制，请把该服务部署到一台有公网地址的机器，并强烈建议放在 HTTPS 反向代理之后。

生产模式：

```bash
cd web
npm run build
CONTROL_TOKEN=你的口令 npm start
```

可配置的环境变量：

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `CONTROL_TOKEN` | `changeme` | 手机与控制台共享的访问口令，**务必修改** |
| `POLL_INTERVAL_SEC` | `5` | 下发给手机的轮询间隔（秒） |
| `ONLINE_WINDOW_MS` | `20000` | 多久没轮询判定为离线（毫秒） |

设备数据保存在本地文件 `.data/devices.json`（已被 gitignore）。

---

## 二、构建并安装安卓 App

仓库已包含 Gradle Wrapper，两种方式都可以：

**A. 命令行构建（推荐，Mac / Linux 通用）**

前置：安装 JDK 17（Mac 可 `brew install --cask temurin@17`）和 Android SDK。
最省事的方式是装 Android Studio，SDK 会自动就绪；或用命令行工具（见下）。

```bash
cd android
# 告诉 Gradle 你的 Android SDK 位置（Mac 上 Android Studio 默认装在这里）
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties
./gradlew assembleDebug
```

产物在 `android/app/build/outputs/apk/debug/app-debug.apk`，用数据线或 `adb install` 装到目标手机（需允许“安装未知来源应用”）。

> 若没有 Android Studio，可只装命令行 SDK：下载 [commandline-tools](https://developer.android.com/studio#command-line-tools-only)，解压到 `~/Library/Android/sdk/cmdline-tools/latest`，然后
> `yes | sdkmanager --licenses && sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"`，
> 并把 `sdk.dir` 指向 `~/Library/Android/sdk`。

**B. Android Studio**

用 Android Studio（Giraffe 或更新版本）打开 `android/` 目录，等待 Gradle 同步完成，然后
`Build > Build Bundle(s) / APK(s) > Build APK(s)`。

### 在目标手机上配置

打开 App「息屏管家」，支持两种用法：

**方式 A：只用微信触发（无需搭建服务器）**

1. 授权两项权限：
   - **① 设备管理员**：用于息屏（关屏锁屏）。
   - **④ 微信通知触发**：在系统“通知使用权”中开启「息屏管家微信触发」。
2. （可选）在「微信触发」里填写你在对方微信中的备注名并点击**保存微信设置**，即可只响应指定联系人的指令（留空表示任何人）。
3. 在「息屏行为」中按需开关**息屏时暂停正在播放的视频/音乐**和**息屏时静音（媒体音量）**。
4. 用微信给目标手机发送 `SCREEN_OFF` 或 `息屏管家:息屏`（全角冒号 `息屏管家：息屏` 也可）即可远程息屏。

> **微信与 vivo 手机注意事项**：
> - 微信内保持**通知显示消息详情**开启，否则通知栏看不到指令正文。
> - 若不想消息响铃吵醒家人，请把该联系人的通知设为**静音/关闭震动**，不要开**消息免打扰**（免打扰不会推送系统通知）。
> - vivo 等机型建议在系统设置中允许本 App **自启动**、**后台高耗电**，并在最近任务中将其**加锁**。

**方式 B：连接控制服务端（网页控制台）**

1. 授权所需权限：
   - **① 设备管理员**：用于息屏（关屏锁屏）。
   - **② 修改系统设置**：用于调节亮度。
   - **③ 关闭电池优化**：让后台服务不被系统杀掉，保持常驻。
   - **④ 微信通知触发**（可选）：同时保留微信指令息屏。
2. 填写**服务器地址**（如 `http://192.168.1.10:43127`）、**访问口令**（与服务端 `CONTROL_TOKEN` 一致）、**设备名称**（如“爸爸的手机”）。
3. 点击**保存并启动后台服务**。

之后设备会自动出现在网页控制台里，即可远程操作（连接服务器后，暂停媒体与静音设置以网页控制台为准）。手机重启后服务会自动恢复。

---

## 三、使用网页控制台

每台设备一张卡片，可以：

- **立即息屏**：马上关屏。
- **屏幕亮度**：拖动滑块或用快捷档位（最暗 / 30% / 70% / 100%）。
- **定时息屏（一次性）**：5 / 15 / 30 / 60 分钟后自动息屏。
- **每天定时息屏**：设置每天固定时间（如 23:30）自动息屏。
- **息屏时同时**：可勾选「暂停正在播放的媒体」（发送媒体暂停键，视频/音乐会停）和「静音（媒体音量）」；对立即息屏和定时息屏都生效。
- 重命名 / 删除设备。

---

## 权限与合规说明

本工具为**家庭内帮助家人**设计。请仅在征得对方同意、或对你有监护权的设备上使用；未经同意控制他人手机可能违法。息屏依赖安卓“设备管理员”能力，卸载前需先在系统设置中停用设备管理员。

## 目录结构（monorepo）

```
.
├── web/                     # Next.js 控制服务端 + 网页控制台
│   ├── src/app/api/         # 轮询 / 指令 / 定时 / 设置 / 设备列表 接口
│   ├── src/app/page.tsx     # 控制台页面
│   ├── src/components/      # 设备卡片
│   └── src/lib/             # 存储、鉴权、客户端请求
└── android/                 # 安卓 App (Kotlin)
    └── app/src/main/java/com/familycare/screenkeeper/
```

## 技术栈

- 服务端：Next.js 16、TypeScript、Tailwind CSS 4（文件存储，无需数据库）。
- 安卓：Kotlin、DevicePolicyManager（息屏）、Settings.System（亮度）、AudioManager（暂停媒体/静音）、AlarmManager（定时）、前台服务（轮询）。
