# Lynk03Dash

开源、纯本地、免登录的 **2025款领克03（DesaySV CS11_A4 / 15.4 英寸横屏 / 高通 8155 / Android 11）** 车机仪表盘应用（Kotlin + Jetpack Compose）。

## 核心特性
- **完全本地免登录**：无账号体系、无云端验证、打开即进入全屏横屏仪表，所有设置与日志均保存在本地。
- **多通道实时数据引擎**：
  1. **车机原生 + VHAL + GNSS 自动模式**：
     - 反射读取 `ECARX AdaptAPI`（`ISensor`：车速 / 仪表车速 / 转速 `1050880` / 档位 / 水温 / 环温 / 续航 / 总里程 / 油量 / 油门深度；`TPMS`：四轮胎压 kPa→bar；`ICarFunction`：驾驶模式；`Device`：日夜模式）。
     - 反射兼容 AOSP `CarPropertyManager`（同步查找 `car_service` 与兼容 ECARX 的 `Car.createCar(Context, ServiceConnection)` 双通道兜底）。
     - 支持 Android `GPS_PROVIDER` 车速兜底。
  2. **蓝牙 & Wi-Fi ELM327 OBD-II**：
     - 支持 **蓝牙 SPP** 与 **Wi-Fi TCP (`192.168.0.10:35000`)** 双通道（无线 CarPlay 占用车机蓝牙时推荐使用 Wi-Fi OBD），同时保留原车 TPMS / 档位 / 驾驶模式读取。
     - 实时轮询转速、车速、涡轮增压（MAP 换算 bar）、水温、机油温度、进气温度、节气门开度、发动机负载、电瓶电压，以及**纯只读**读取 ECU 故障码（已移除清除故障码写指令，避免误清冻结帧影响质保诊断）。
  3. **离线演示模式**：无实车环境下可随时预览仪表动效与切换布局。
- **赛道与日常实用功能**：
  - **三套横屏主题**：赛道红黑（`LYNK_SPORT`）/ 极简数字（`NORDIC_MINIMAL`）/ 赛道遥测（`TRACK_TELEMETRY`）
  - **顶部渐进式换挡提示灯**：支持自定义换挡提示 RPM
  - **超速与高温声光警示**：支持超速阈值及水温（`>=106°C`）/ 机油温（`>=122°C`）蜂鸣提示（可关闭）
  - **本地 CSV Datalog 录制**：一键录制行车数据到 `Documents/Lynk03Dash/`，无需外部存储权限弹窗
  - **0–100 km/h 加速计时与本次行驶极值记录**（点击清零）

## 构建（GitHub Actions）
已内置 `.github/workflows/android.yml`，推送到 GitHub 即可自动执行单元测试（`:app:testDebugUnitTest`）、Lint 并产出 `lynk03dash-debug-apk`。
