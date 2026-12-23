# Lynk03Dash

开源、纯本地、免登录的 **2025款领克03（CS11_A4 / 15.4 英寸横屏）** 车机仪表盘应用（Kotlin + Jetpack Compose）。

## 核心特性
- **完全本地免登录**：无账号体系、无联网鉴权、打开即进入全屏横屏仪表。
- **多数据源适配**：
  1. **车机原生 + GNSS 自动模式**：反射读取 `ECARX AdaptAPI`（`ISensor` 车速、档位、转速、环境温度），同时支持 Android `GPS_PROVIDER` 车速兜底。
  2. **蓝牙 OBD-II (ELM327)**：标准 SPP 协议实时轮询转速、车速、涡轮增压（MAP 换算 bar）、水温、机油温度、进气温度、节气门开度、电瓶电压，以及读取/清除 ECU 故障码。
  3. **离线演示模式**：无实车环境下可随时预览仪表动效与切换布局。
- **三套横屏主题与实用功能**：
  - 赛道红黑（`LYNK_SPORT`）/ 极简数字（`NORDIC_MINIMAL`）/ 赛道遥测（`TRACK_TELEMETRY`）
  - 顶部渐进式换挡提示灯（可自定义阈值）
  - 0–100 km/h 加速计时与本次行驶极值记录（点击清零）

## 构建（GitHub Actions）
已内置 `.github/workflows/android.yml`，推送到 GitHub 即可自动执行单元测试、Lint 并产出 `lynk03dash-debug-apk`。
