# Pwcord

一个单功能的 Android 小工具：预编辑 SSH 命令片段并保存，**点击即可快捷执行片段**。

<img width="1840" height="1172" alt="4a59cdb6e5969da900950c84c2c68e56" src="https://github.com/user-attachments/assets/293d6ea0-8efc-4452-a051-bc1b45c0acca" />

## 环境

| 组件 | 版本 |
| --- | --- |
| JDK | 17 |
| Android SDK | `platforms;android-36`、`build-tools;35.0.0`、`platform-tools` |
| Gradle | 8.13 |
| Kotlin / AGP | Kotlin 2.3.21 / AGP 8.13.2 |

首次构建前在仓库根目录创建 `local.properties`，指向你的 Android SDK：

```properties
sdk.dir=/path/to/Android/sdk
```

## 构建、测试与检查

Linux / macOS：

```bash
./gradlew assembleDebug          # 构建 debug APK
./gradlew testDebugUnitTest      # JVM 单元测试
./gradlew lint                   # Lint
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

仓库根目录存在 `keystore.properties` 时，`assembleRelease` 会自动使用它签名；
该文件与 `*.jks` 都已被 `.gitignore` 忽略，不会进仓库。

```properties
storeFile=pwcord-release.jks
storePassword=******
keyAlias=pwcord
keyPassword=******
```

```bash
./gradlew assembleRelease
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

缺失 `keystore.properties` 时 release 构建为未签名产物，不影响 debug 构建与 CI。
请备份 keystore 与密码：更换签名密钥后无法覆盖安装旧版本。

## 隐私

本应用不收集，不上传任何数据。仅在用户执行代码片段时需要网络活动。密码、私钥与 passphrase 只以 AndroidKeystore 加密后的 Base64 密文保存在本地数据库。

## 权限

Manifest 只声明以下权限：

| 权限 | 用途 |
| --- | --- |
| `INTERNET` | 到指定服务器的 SSH 连接 |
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


## 许可证

GPL-3.0，全文见 [LICENSE](LICENSE)。
