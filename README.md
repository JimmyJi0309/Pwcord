# Pwcord

一个单功能的 Android 小工具：预存若干条 SSH 命令片段，**点一下就在指定服务器上执行，并显示输出**。

- 应用名：Pwcord
- 包名 / applicationId：`com.jimmyji.pwcord`
- 许可证：GPL-3.0（见仓库根目录 `LICENSE`）
- 作者：JimmyJi
- 源码：<https://github.com/JimmyJi0309/Pwcord>
- minSdk 26 / targetSdk 36 / compileSdk 36

## 不做什么

不是终端模拟器，不做 SFTP、服务器监控、端口转发、密钥管理、账号体系、云同步；
没有设置页、主题切换、语言切换、引导页、执行历史、批量执行、定时任务或命令参数占位符。
连接信息与凭据直接内联在每条片段里，不建「服务器」概念。

## 环境要求

| 组件 | 版本 |
| --- | --- |
| JDK | 17（`JAVA_HOME` 指向 JDK 17） |
| Android SDK | `platforms;android-36`、`build-tools;35.0.0`、`platform-tools` |
| Gradle | 由仓库自带 Wrapper 提供（8.13），无需本机安装 |
| Kotlin / AGP | Kotlin 2.3.21 / AGP 8.13.2（见 `gradle/libs.versions.toml`） |

首次构建前在仓库根目录创建 `local.properties`，指向你的 Android SDK：

```properties
sdk.dir=/path/to/Android/sdk
```

## 构建、测试与检查

Linux / macOS：

```bash
./gradlew assembleDebug          # 构建 debug APK
./gradlew testDebugUnitTest      # JVM 单元测试
./gradlew lint                   # Lint（要求 0 error）
./gradlew connectedDebugAndroidTest  # 真机/模拟器上的 AndroidKeyStore 测试
```

Windows：

```bat
gradlew.bat assembleDebug
gradlew.bat testDebugUnitTest
gradlew.bat lint
gradlew.bat connectedDebugAndroidTest
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。

安装到已连接设备：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## 签名发布 APK

仓库不包含签名配置。发布时自行生成密钥并签名：

```bash
keytool -genkeypair -v -keystore pwcord-release.jks -alias pwcord \
  -keyalg RSA -keysize 4096 -validity 10000

./gradlew assembleRelease

"$ANDROID_HOME/build-tools/35.0.0/apksigner" sign \
  --ks pwcord-release.jks \
  --out Pwcord-1.0.0-release.apk \
  app/build/outputs/apk/release/app-release-unsigned.apk

"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --print-certs Pwcord-1.0.0-release.apk
```

## 目录结构

```
app/src/main/java/com/jimmyji/pwcord/
├─ PwcordApp.kt / AppContainer.kt / MainActivity.kt
├─ data/            Room 实体、DAO、Repository、CryptoBox、运行状态
│  ├─ crypto/       SecretKeyProvider / AesGcmCipher / KeystoreKeyProvider / CryptoBox
│  └─ ssh/          SshRunner、JSchSshRunner、known_hosts 校验、shell 引用、Ed25519 实现
├─ service/         前台服务与通知
└─ ui/              list / editor / about / theme / nav / common
```

## 设计说明

### 为什么单表内联凭据

应用是单功能工具，片段 = 连接信息 + 凭据 + 命令。拆出 `servers` 表会引入引用完整性、
「改一条服务器影响多条片段」和额外的 CRUD 界面，都不属于需求。内联后删除片段即删除凭据；
`known_hosts` 独立保留，避免删除片段后下次连接又要重新确认指纹。

### 为什么用 mwiede/JSch 而不是原版 jsch

`com.github.mwiede:jsch:2.28.9` 支持 OpenSSH 新私钥格式、Ed25519、rsa-sha2 和现代 KEX；
原版 `com.jcraft:jsch` 已停止维护，无法连接现代 OpenSSH 服务端。规格要求不要引入 BouncyCastle，
因此也不使用 BC 的 Ed25519 提供者（见下一节）。

### 为什么命令统一用 `bash -lc`

`bash -lc '<cmd>'` 走登录 shell，会加载 `/etc/profile` 与用户登录环境，从而拿到
`systemctl`、`docker`、`nvm` 等工具的 PATH。非交互登录 shell（如直接 `sh -c`）常常
`command not found`。同时不使用 pty，因此明确不支持 `sudo`、`vim`、`htop` 等交互式程序。

### 为什么 `allowBackup="false"` 且排除设备迁移

凭据用 AndroidKeystore 密钥加密，密钥不离设备。若把数据库备份到新设备，
密文无法解密，会出现「恢复后密码全乱码」。因此禁用备份，并在
`res/xml/data_extraction_rules.xml` 中显式排除云备份与设备迁移的所有数据域。

### 为什么没有空壳设置页

§3 明确要求只建三个屏幕。预留一个点进去空白的菜单项是缺陷，因此只在导航层保留
`SettingsRoute` 类型与注释，不创建 composable、不添加菜单项。

### 为什么没有 TypeConverter

`passwordEnc` / `keyEnc` / `passphraseEnc` 直接用 Base64 `String` 存 TEXT 列。
`ByteArray` 没有重写 `equals`，放进 data class 会让相等性退化为引用比较，
破坏 Flow 的 `distinctUntilChanged` 与 Compose 稳定性。Room 的内置 enum 转换器负责
`AuthType` / `RunState`，全项目不写任何 TypeConverter。

### 为什么自带 Ed25519 实现

mwiede/JSch 的 Ed25519 签名实现只存在于 multi-release JAR 的 `META-INF/versions/15` 中，
依赖 JDK 15+ 的 EdDSA JCE；Android 运行时不会加载该版本，因此 Ed25519 私钥与 Ed25519
主机密钥在 Android 上不可用。规格同时要求支持 Ed25519 且禁止引入 BouncyCastle，
所以本项目在 `data/ssh/crypto` 里实现了一个只依赖 `MessageDigest` 与 `BigInteger` 的
RFC 8032 实现，并通过 `JSch.setConfig("ssh-ed25519", ...)` 注入。它已用 RFC 8032
官方测试向量和真实 OpenSSH 10.2 服务端双向验证。

### 主机密钥校验

采用 TOFU 两步流程：未知主机 → 弹窗展示 `SHA256:` 指纹 → 用户核对后写入 `known_hosts`
并自动重试一次；已信任但指纹变化 → 只提示「可能存在中间人攻击」并阻止连接，
**不提供任何忽略按钮**。绝不使用 `StrictHostKeyChecking=no`。

## 隐私

本应用不收集、不上报任何数据。唯一的网络行为是你主动发起的、到你指定服务器的 SSH 连接。
密码、私钥与 passphrase 只以 AndroidKeystore 加密后的 Base64 密文保存在本地数据库；
日志、通知与界面文案中不会出现它们。

## 权限

Manifest 只声明以下权限：

| 权限 | 用途 |
| --- | --- |
| `INTERNET` | 到你指定服务器的 SSH 连接 |
| `POST_NOTIFICATIONS` | API 33+ 的执行状态通知（拒绝也照常执行） |
| `FOREGROUND_SERVICE` | 执行期间的前台服务 |
| `FOREGROUND_SERVICE_DATA_SYNC` | targetSdk 34+ 对 `dataSync` 前台服务的强制要求 |

此外 AndroidX Core 会在合并 Manifest 时自动加入一条
`com.jimmyji.pwcord.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`（`signature` 级别，
应用内部用于保护动态广播接收器，用户不可授予、也不会出现在系统权限设置里）。

## 已知限制

- 进程被系统或省电策略强杀时，正在执行的命令会中断（不使用 WorkManager，也不做重试链）。
- 不支持 `sudo`、`htop`、`vim` 等交互式程序（不开 pty）。
- 已信任主机密钥变更后，应用内没有「重置」入口（规格要求不提供忽略按钮）；确属服务器重装时需清除应用数据后重新信任。
- Ed25519 私钥需为 OpenSSH 或 PEM 格式；PKCS8 编码的 Ed25519 私钥暂不支持。
- 每个 `host:port` 只保存一条主机密钥记录；客户端算法偏好是固定的（Ed25519 → ECDSA → RSA），正常情况下不会误报。
- 验收设备为 Android 12（SDK 31）真机；targetSdk 36 的前台服务类型权限与
  `POST_NOTIFICATIONS` 运行时权限在低于 34/33 的系统上不会触发，但代码与 Manifest 已按新版本要求实现。

## 如何新增设置页

在 `ui/nav/PwcordNavHost.kt` 里为 `SettingsRoute` 新增一个 `composable`，再在列表页溢出菜单加一项即可
（约两处改动，不需要新的导航结构）。

## 许可证

GPL-3.0，全文见 [LICENSE](LICENSE)。
