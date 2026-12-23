<p align="center">
  <img src="docs/app-icon.png" alt="小玉米积分图标" width="96" />
</p>

<h1 align="center">小玉米的积分 · 星际银行</h1>

<p align="center">
  一个面向儿童与家庭的<strong>纯离线、本地存储</strong>积分激励 Android 应用。<br/>
  完成习惯打卡点亮 22 颗星球图鉴，所有数据仅保存在手机本地，<strong>不申请任何网络权限</strong>。
</p>

---

## 界面预览

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/01-home-atlas.jpg" alt="首页主卡与宇宙图鉴" width="260" /><br/>
      <sub><b>首页主卡 &amp; 宇宙图鉴</b>（22 级星球点亮）</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/02-trend-details.jpg" alt="近8周趋势与积分明细" width="260" /><br/>
      <sub><b>近 8 周趋势 &amp; 积分明细</b>（按天分组与筛选）</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/screenshots/03-ranking.jpg" alt="项目累计榜" width="260" /><br/>
      <sub><b>项目累计榜</b>（加分 / 兑换次数与总分排行）</sub>
    </td>
    <td align="center" width="50%">
      <img src="docs/screenshots/04-add-record.jpg" alt="记一笔积分底部抽屉" width="260" /><br/>
      <sub><b>记一笔抽屉</b>（常用项 / 分值胶囊 / 快捷日期）</sub>
    </td>
  </tr>
</table>

---

## 核心特性

- **自定义宝贝头像与名称**：点击左上角头像或标题即可打开设置抽屉，从手机相册选择宝贝照片（本地自动居中裁剪并压缩保存）并自定义顶部显示名称与导出备份文件名，随时可一键恢复默认
- **深空 Hero 主卡**：实时展示可用积分、当前等级星球、星际进化进度条，以及本周 / 本月 / 累计的获得、兑换与净结余统计
- **宇宙图鉴（22 级星球）**：分为「太阳系（10 颗）」与「恒星系（12 颗）」两个标签页，可折叠展示，解锁后点击可查看趣味科普卡片
- **便捷记一笔**：右下角悬浮按钮 + 底部抽屉，支持加分 / 兑换切换、常用项目快捷胶囊、常用分值胶囊、今天 / 昨天快捷日期，支持透支提醒与输入草稿自动记忆
- **自定义快捷项管理**：可在抽屉内自由添加 / 删除自定义快捷项，或隐藏 / 恢复内置快捷项
- **积分明细与统计**：
  - 按天分组展示并计算当日净结余，支持「全部 / 加分 / 兑换」筛选，点击条目展开编辑与删除
  - 内置「近 8 周趋势图」与「项目累计榜」
- **原生体验优化**：
  - 深浅主题切换（默认深色），状态栏与导航栏图标极性自动同步并持久化记忆
  - Android 15/16 Edge-to-Edge 无缝融合布局，星空渐变背景延伸至系统栏、挖孔/灵动岛及底部手势条下方，滚动时顶部淡入毛玻璃遮罩防遮挡
  - 自适应图标（Adaptive Icon）：全新设计的无文字 3D 金星 + 星环 + 小火箭图标，兼容圆形、圆角矩形及异形桌面图标遮罩
  - 加分音效、粒子动效、飞分效果、升级解锁弹窗与随机鼓励副标题

---

## 下载与安装

- **直接下载最新 APK（`v1.0.3`，1.7 MB）**：
  - [releases/xiaoyumi-points-v1.0.3.apk](releases/xiaoyumi-points-v1.0.3.apk)
  - 或前往 [GitHub Releases](https://github.com/zenglihunter/xiaoyumi-points/releases) 查看版本说明并下载
- **系统要求**：Android 7.0 及以上（`minSdk 24` / `targetSdk 35`）
- **应用信息**：包名 `com.xiaoyumi.points` ｜ 桌面名称 `小玉米积分`
- **安装说明**：下载后在手机上点击 APK 安装（首次安装如提示“允许安装未知来源应用”，按系统引导开启即可）
- **覆盖升级**：保持同一签名即可直接覆盖安装升级，不会丢失手机本地记录（`v1.0.3` 签名 SHA-256：`6caf4cbe675f8be6fe706d7f2b8e18cd2c66fd5449ec0b388fcf27d10ad86704`）

---

## 隐私与本地存储说明

- **零网络权限**：`AndroidManifest.xml` 未声明 `INTERNET` 或任何联网权限，不会上传任何数据，无统计、无广告、无第三方追踪 SDK
- **本地原子写入**：积分记录与自定义项目以 JSON 文件形式保存在应用私有目录（`filesDir/db_*.json`），每次写入先写临时文件并 `fsync`，再原子替换目标文件，降低异常断电损坏风险
- **用户可控备份**：仅在你主动点击「💾 导出备份」或「📥 导入恢复」时，调用 Android 系统文件对话框（SAF）读写 `.csv` 文件；同时开启了 `android:allowBackup="true"` 以兼容系统换机备份
- **不含个人数据**：本开源仓库不包含任何个人积分记录、签名密钥（`.keystore`）或私有环境配置

---

## CSV 备份与导入格式

应用使用 UTF-8（含 BOM）编码的 4 列 CSV 文件进行备份与恢复：

```csv
事项,类型,积分变动,日期
8点前完成作业,加分,20,2026-12-20T12:00:00+08:00
平板手机时间,兑换扣分,-10,2026-12-20T18:30:00+08:00
```

- **列名**：`事项,类型,积分变动,日期`
- **类型取值**：`加分` 或 `兑换扣分`（导入时会自动按类型修正正负号）
- **日期格式**：支持 `YYYY-MM-DD` 或完整 ISO-8601 时间戳（如 `2026-12-20T12:00:00Z` / `+08:00`）
- **智能去重**：基于「事项 + 类型 + 分值 + 完整时间戳（至秒）」的计数匹配去重，既不会误删同一天不同时间的同类记录，也能在重复导入同一备份文件时精确跳过已有条目

---

## 从源码自行编译

无需 Gradle 联网拉依赖，直接使用 Android SDK 工具链（`aapt2`、`javac`、`d8`、`zipalign`、`apksigner`）即可秒级离线编译。

### 环境依赖
- JDK 11+（含 `javac`、`keytool`）
- Android SDK（需安装 `build-tools/35.0.0` 与 `platforms/android-35`，并设置 `ANDROID_HOME`）
- Python 3（用于打包 `classes.dex`）

### 编译命令

```bash
chmod +x android/build-apk.sh
./android/build-apk.sh
```

默认会在仓库根目录输出 `xiaoyumi-points-v1.0.2.apk`（如不存在签名文件，会自动在 `android/debug.keystore` 生成本地调试密钥）。

### 自定义签名与版本号

如需使用自己的正式密钥保持跨版本覆盖升级，可通过环境变量传入：

```bash
VERSION_CODE=43 \
VERSION_NAME=1.0.3 \
KEYSTORE_PATH=/path/to/your-release.keystore \
KEYSTORE_PASS="your_store_pass" \
KEY_ALIAS="your_alias" \
KEY_PASS="your_key_pass" \
./android/build-apk.sh
```

> 请勿将 `.keystore` / `.jks` 签名密钥或个人 `.csv` 备份提交到 Git 仓库（`.gitignore` 已默认排除密钥与构建临时目录）。

---

## 目录结构

```text
.
├── android/
│   ├── build-apk.sh                                   # 离线一键编译与签名脚本
│   └── app/src/main/
│       ├── AndroidManifest.xml                        # 无网络权限声明、图标与 Activity 配置
│       ├── java/com/xiaoyumi/points/MainActivity.java # WebView 宿主、Edge-to-Edge、主题同步、本地存储与 SAF 文件桥接
│       ├── assets/www/
│       │   ├── index.html                             # 界面与交互逻辑（深空 UI、图鉴、统计、CSV 导入导出）
│       │   ├── local-bridge.js                        # 本地 JSON 存储适配器
│       │   └── assets/                                # 25 张星球、宇航员与图标静态资源
│       └── res/
│           ├── mipmap-anydpi-v26/                     # Adaptive Icon 定义
│           ├── drawable-nodpi/                        # 自适应图标背景与透明前景
│           ├── mipmap-{m,h,xh,xxh,xxxh}dpi/           # 兼容旧版 Android 的多分辨率桌面图标
│           └── values/                                # 应用名称与透明系统栏主题配置
├── docs/
│   ├── app-icon.png                                   # README 展示用圆角图标
│   └── screenshots/                                   # 应用实机界面截图
├── releases/
│   └── xiaoyumi-points-v1.0.3.apk                     # 已签名的离线安装包
└── README.md
```

---

## 版本更新记录

### v1.0.3
- **支持自定义宝贝头像与标题**：点击左上角头像或标题即可打开「自定义宝贝信息」抽屉，支持从相册上传图片（本地自动居中裁剪为 `256×256` 并压缩保存至手机私有目录 `filesDir/db_app_profile.json`）、自定义标题文字，并同步更新页面标题与 CSV 导出文件名，随时支持恢复默认
- **原生文件选择器按类型分流**：`onShowFileChooser` 在上传头像时直接唤起系统图片选择器（`image/*`），导入 CSV 时保持 `*/*` 宽泛兼容

### v1.0.2
- **修复 CSV 导入去重漏单问题**：去重签名改为包含具体时间戳（至秒），并改用计数匹配去重，避免同一天出现同名同分记录时被误删
- **状态栏 / 导航栏无缝融合**：启用透明 Edge-to-Edge 显示并禁用系统强制对比遮罩，让星空渐变背景直通顶部与底部；配合 CSS 安全区变量与滚动毛玻璃顶栏，静止无接缝、滚动防遮挡
- **全新 3D 应用图标**：重新设计无文字金星 + 星环 + 小火箭图标，并适配 Android Adaptive Icon 多种遮罩形状

### v1.0.1
- 适配 Android 15/16 Edge-to-Edge 安全区，修复顶部标题与状态栏、挖孔/灵动岛及软键盘重叠的问题
- 状态栏与导航栏图标颜色随深浅主题自动切换并持久化记忆
- 放宽 CSV 文件选择器 MIME 类型过滤，兼容各类 Android 文件管理器

### v1.0.0
- 首个离线本地版 APK：完整迁移核心积分管理功能至手机本地私有 JSON 存储，内置全部静态资源与原生 CSV 导入导出对话框
