# 网络监测

实时监测网络环境，网络出入口，检测网站延迟。

> 网境通 · Android 网络环境监测应用

面向 Android 的实时网络环境检测应用（简体中文）。用于查看出口 IP、IP 纯净度、本机网络状态、延迟，以及时区 / 语言 / SIM 与出口归属是否一致。

## 功能

- 并发查询多家免密钥公共 IP 情报源（`ipapi.is`、`ipwho.is`、`ip-api.com`、`ipinfo.io`、Cloudflare Trace、ipify、geojs），单源失败自动回退
- 展示出口 IPv4 / IPv6、国家省市、ISP / 组织、ASN
- 以中文标注 IP 类型：家宽（住宅）/ 移动网络 / 商业宽带 / 机房（数据中心）
- 展示 Proxy / VPN / Tor / Hosting 标记、原生或广播提示，以及可解释的 0–100 纯净度评分与 S/A/B/C/D 等级
- 读取 `ConnectivityManager` / `NetworkCapabilities`：传输类型、VPN 隧道、本地地址、DNS、Wi-Fi 信号
- 基于 `TrafficStats` 的实时上下行速率与迷你曲线
- 对 Cloudflare、Google、GitHub、百度、阿里 DNS 做并发延迟探测
- 环境一致性检测：出口国家 vs 系统时区、区域设置、SIM / MCC
- 一键复制中文检测报告

应用不申请定位权限。Wi-Fi SSID 在未授权定位时可能隐藏，信号强度与链路速率仍会尽量显示。`READ_PHONE_STATE` 仅用于更准确的 4G/5G 与双卡信息，拒绝后其余检测仍可用。

## 环境要求

- JDK 17 或更高
- Android SDK：`platforms;android-35`、`build-tools;35.0.0`
- 设备或模拟器：Android 8.0（API 26）及以上

## 构建

```bash
# 在项目根目录
export ANDROID_HOME="$HOME/android-sdk"   # 按本机 SDK 路径调整
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

Release 包使用默认 debug 签名，便于直接安装：

```text
app/build/outputs/apk/release/app-release.apk
```

安装：

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

如需沿用本仓库交付文件名：

```bash
cp app/build/outputs/apk/release/app-release.apk NetEnvMonitor.apk
```

## 单元测试覆盖

- IP 情报响应解析（含免费层精简字段与完整隐私字段）
- 纯净度评分与等级
- 住宅 / 机房等 IP 类型共识
- 环境一致性检测（时区、语言区域、SIM / MCC）
- 多源合并与失败回退

## 权限说明

| 权限 | 用途 |
| --- | --- |
| `INTERNET` | 查询公共 IP 情报与延迟探测 |
| `ACCESS_NETWORK_STATE` | 读取当前网络能力与 DNS |
| `ACCESS_WIFI_STATE` | 读取 Wi-Fi RSSI / 速率 / 频率 |
| `READ_PHONE_STATE` | 可选：蜂窝网络代际与双卡信息 |

## 说明

纯净度与一致性结果来自公共情报与本机信号，仅供自检参考。部分情报源有频率限制，短时间反复刷新可能被暂时拒绝，应用会继续使用其余成功来源。


## APK 下载

仓库内提供已构建安装包：[NetEnvMonitor.apk](release/NetEnvMonitor.apk)。
