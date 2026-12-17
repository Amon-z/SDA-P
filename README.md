<div align="center">

# 排班助手 · Scheduling Assistant

**给倒班的人用的安卓排班 App —— 定好「N 天一轮」，日历、提醒、工时统计都跟着走**

<sub>Kotlin 重写版 · v1.9.0 · 安装包 2.40 MB · Android 8.0+</sub>

</div>

<p align="center">
  <img src="dist/screenshots/v1.7/01-calendar.png" width="23%">
  <img src="dist/screenshots/v1.7/04-cycle-schedule.png" width="23%">
  <img src="dist/screenshots/v1.7/02-day-detail.png" width="23%">
  <img src="dist/screenshots/v1.7/05-stats.png" width="23%">
</p>

---

## 它是给谁的

如果你的班不是"周一到周五"，而是**四天一轮、做二休二、白白夜夜休休**这种，普通日历就帮不上忙了——你得自己数今天是第几天、自己算哪天休息、还得记着提前多久出门。

这个 App 把这些交给机器：

> 定义一次周期 → 它一路铺到三个月后 → 每天醒来只需要看一眼"今天上什么班、几点走"。

---

## 功能

### 📅 周期排班（核心）

排班不是"选周几上什么班"，而是**先定一个周期**：

- **N 天一轮，每天一个班次**——4 天、6 天、10 天都行，点方块就能换
- **周期起点**决定第 1 天是哪天，改一下就能整体平移排班
- 定好之后**一路铺到 3 个月**，日历上直接标出"今天是周期第几天"
- 内置常见班制：做五休二 / 白白夜夜休休 / 做二休二 / 上二休一 / 做一休一

### ⚖️ 休息日与权重

- **周末 + 法定节假日自动休息**（内置 2025–2026 节假日，调休上班日不算休息日）
- 班次和休息日撞在同一天时，**谁的权重大谁生效**：
  - 默认排班权重 2 > 休息日 1 → 排班盖过周末
  - 想让某个班周末让位？把它的权重调低就行
- 日历上点哪天都能单独改，改完会告诉你"这天是周六，但排了班（班次权重高于休息日）"

### 🗓️ 月 / 周 / 日视图与批量编辑

- **月 / 周 / 日三种视图**：左右滑动切换上一月、上一周或上一天，顶部日期切换按钮会随当前视图联动
- **翻页不改变选中日期**：在月或周视图翻到其他周期后，下方仍展示原选中日期的班次；只有手动点日期才会改变选择
- **批量编辑**：进入批量模式后可多选日期，统一设为某个班次或清除班次，支持全选当前周期与撤销
- 月视图的班次颜色只改变日期背景，不改变文字颜色

### 🧩 桌面小组件与底栏自定义

- **本周排班小组件**：4×4 横向 7 行，固定周一为第一天，一眼看清本周班次
- **底部导航栏自定义**：「我的 → 底部导航栏」可分别开启或关闭日历、班次、提醒、统计入口；「我的」始终显示，默认全部显示

### 🔔 提醒跟着班次走

- 按班次类型设提前量：预设选项之外，还可按天 / 小时 / 分钟自定义 1 分钟～7 天的提前量
- 精确闹钟 + 后台兜底双保险；**开机、改时间、更新 App 后自动恢复**
- 当前选中的提前量会明确高亮，首次引导可直接跳转到本应用的精确闹钟权限设置
- 删掉排班不会留下"幽灵提醒"

### 📊 统计与导出

- 月工时、平均/最长/最短、班次分布环形图、每日工时柱状图
- **工作强度分析**：最长连续上班、夜班天数、最短休息间隔
- 一键导出 **CSV**（Excel 打开中文不乱码）和 **PDF 月报**

### 💾 数据不丢

- **JSON 备份与恢复**：换手机、重装都能搬，恢复失败自动回滚
- **云盘 / NAS 同步（WebDAV）**：坚果云、Nextcloud、群晖、威联通都行
  —— 本地始终是主副本，断网、关同步都不影响使用
- 主题跟随系统 / 浅色 / 深色，首次启动有权限引导

---

## 更多截图

<p align="center">
  <img src="dist/screenshots/v1.7/03-shift-types.png" width="23%">
  <img src="dist/screenshots/v1.7/06-reminders.png" width="23%">
  <img src="dist/screenshots/v1.7/07-profile.png" width="23%">
</p>

---

## 大概架构

一句话：**界面只负责显示，规则集中在领域层，数据落本地数据库。**

```
界面（Compose）→ 领域逻辑（周期排班 / 提醒 / 统计）→ 数据（本地数据库 + 设置）
```

| 部分 | 用的什么 |
| :--- | :--- |
| 界面 | Kotlin + Jetpack Compose + Material 3 |
| 逻辑 | 周期推进、休息日与权重判定、提醒排期、工时统计（纯函数，可单测） |
| 数据 | Room（本地数据库）+ DataStore（设置） |
| 同步 | WebDAV（一套协议同时覆盖云盘与 NAS） |

核心规则都写成了不依赖 Android 框架的纯逻辑，所以能直接用单元测试覆盖（目前 118 个用例）。

想自己编译：见 [docs/开发环境.md](docs/开发环境.md)。

---

## 下载与安装

- **最新版本（v1.9.0，GitHub Releases）**：
  [SchedulingAssistant-1.9.0-release.apk](https://github.com/Amon-z/SDA-P/releases/download/v1.9.0/SchedulingAssistant-1.9.0-release.apk)
- **GitHub Releases**（源码与历史版本）：[Releases](https://github.com/Amon-z/SDA-P/releases/latest)
- **国内直连（v1.7.1 历史版本）**：
  [SchedulingAssistant-1.7.1-release.apk](https://gitee.com/zpf666/SDA-P/releases/download/v1.7.1/SchedulingAssistant-1.7.1-release.apk)（Gitee）
- **安装与升级说明**：[dist/安装说明.md](dist/安装说明.md)
- **版本历史**：[CHANGELOG.md](CHANGELOG.md)
- 注意：**v1.7.2 起使用新的发布签名密钥**，与此前 v1.7.1 发布包不能直接覆盖升级；
  从 v1.7.1 及更早版本升级需先导出 JSON 备份、卸载后重装再导入。v1.9.0 与 v1.7.2、v1.8.0 使用同一签名，可直接覆盖升级。

---

## 🙏 致敬原项目

这个 App 的起点是 GitHub 上的开源项目：

- **原项目**：[xiaolin0429/SchedulingAssistant](https://github.com/xiaolin0429/SchedulingAssistant)
- **原作者**：[@xiaolin0429](https://github.com/xiaolin0429)

产品定位、功能规划、班次与统计的思路都来自原项目，我是在原作者打好的底子上按自己的班制改造的：

- 把 Java + XML 界面整体迁移到 **Kotlin + Jetpack Compose**
- 重做排班模型：从"周模板"改为**周期优先 + 权重**（见上文）
- 补上提醒闭环、节假日日历、统计导出、备份恢复与云盘 / NAS 同步

谢谢原作者的开源 🙏

---

## 许可证

本项目采用 **MIT 许可证**，版权归原作者所有，详见 [LICENSE](LICENSE)。
