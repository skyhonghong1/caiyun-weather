# 彩云天气开源版

非官方的开源安卓天气应用，使用你自己的 [彩云天气 API](https://docs.caiyunapp.com/weather-api/) Token。与彩云科技没有任何隶属关系。

## 功能

- 实况、分钟级降水、逐小时（最长 360 小时）、逐日（最长 15 天）、预警、空气质量、生活指数
- 温度曲线、降水图和逐日温度区间条
- 首页卡片和实况指标可隐藏、排序
- GPS 定位、离线搜索中国市区县、收藏多个城市
- 桌面小部件、降雨和预警通知（默认关闭）
- 公制/英制、深色模式

**实际能看到哪些数据取决于你的 Token 套餐。** 例如分钟级降水和预警可能不对免费 Token 开放，应用会标注“当前套餐不可用”。

## 安装

1. 在仓库的 Releases 页面下载 APK（或在 Actions 的构建记录中下载 `apk` 附件）。
2. 在手机上打开安装（需允许“安装未知应用”）。要求 Android 8.0 或更高。
3. 在 [开放平台](https://platform.caiyunapp.com/) 申请 Token，填入应用设置页，点“保存并测试”。

每次刷新消耗 1 次调用额度。默认只手动刷新；设置自动刷新间隔后，通知和小部件才会后台更新。

## 隐私

- Token 用 Android Keystore 加密保存在本机。
- 应用只访问 `api.caiyunapp.com`，查询时会把所选地点的经纬度和 Token 发给彩云。
- 没有广告和统计代码。

## 编译

需要 JDK 17、Android SDK 35 和 Gradle 8.11.1。先生成地名数据：从 [AreaCity 发布页](https://github.com/xiangyuecn/AreaCity-JsSpider-StatsGov/releases/tag/2025.251231.260403) 下载 `ok_geo.csv.7z` 并解压，然后运行：

```bash
python3 tools/build_places.py ok_geo.csv app/src/main/assets
gradle testDebugUnitTest assembleDebug
```

### 正式签名（GitHub Actions）

在仓库 Settings → Secrets and variables → Actions 中添加 `KEYSTORE_BASE64`（密钥库文件的 base64）和 `KEYSTORE_PASSWORD`，密钥别名为 `release`。之后推送 `v1.0.0` 这样的标签即发布 Release。不配置时只产出调试版 APK，不同次构建的调试版无法互相覆盖安装。

## 数据与许可

- 代码：MIT。
- 区县坐标和省界：由 [AreaCity-JsSpider-StatsGov](https://github.com/xiangyuecn/AreaCity-JsSpider-StatsGov)（MIT，见 `tools/LICENSE-AreaCity`）经 `tools/build_places.py` 简化生成。该项目的坐标采集自地图服务商，如需商用请自行评估数据来源风险。省界仅用于判断是否做坐标偏移，不代表任何边界主张。
- 天气数据版权归彩云天气，使用须遵守其服务条款。
