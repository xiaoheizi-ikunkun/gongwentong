# 通文 · 公文通助手（Android）

把深圳技术大学公文通的全量通知，收敛成「跟这个学生有关的那几条」。

课程设计作品（计算与人工智能基础 A），与学校无隶属关系。

## 现在能做什么

| 功能 | 状态 |
|---|---|
| 采集公文通列表 / 正文 / 附件清单 | ✅ 免登录读公开网页 |
| 增量更新（按文章 ID 判断新增） | ✅ 打开即最新 |
| 三个页签：校级通知 / 我的学院 / 其他学院 | ✅ |
| 学院多选 + 主学院 | ✅ |
| 身份过滤（本科生 / 研究生 / 教职工） | ✅ 部门先验规则 |
| 单篇 AI 对话（正文 + 附件） | ✅ 5 条预设 + 自由输入 |
| 总 AI：时间窗扫描 + 相关度打分 + 批量问答 | ✅ |
| 会话命名 / 新会话 / 删除 | ✅ |
| 常用提示词自定义 | ✅ |
| 引用校验（引号内文字必须能在原文找到） | ✅ |

### 这一版明确不做的

- **PDF 附件不解析**。docx / xlsx / txt 会读，PDF 只给「下载 / 打开原文」。理由：手机上做 PDF 文本抽取要么塞重依赖，要么效果差，不如诚实。
- **没有服务端**。所有数据只在本机，AI Key 也只在本机。
- **不做后台常驻采集**。Android 的周期任务最短 15 分钟，且公文通不是实时业务，改成「打开即最新」。

## 技术栈

- Kotlin + Jetpack Compose（Material 3）
- OkHttp 直连 `nbw.sztu.edu.cn`，Jsoup 解析
- SQLite（框架原生 `SQLiteOpenHelper`，不用 Room，少一层注解处理器）
- OpenAI 兼容接口，用户自填 baseUrl / key / model
- 构建：Gradle 8.9 + AGP 8.5.2 + Kotlin 2.0.20，JDK 17

## 目录

```
apk/
├── .github/workflows/android-release.yml   CI：打 tag 自动出 APK 并发 Release
├── app/src/main/java/com/tongwen/app/
│   ├── MainActivity.kt / TongwenApp.kt
│   ├── AppViewModel.kt          全部状态与业务动作
│   ├── data/                    模型、解析、网络、缓存、附件抽取、设置
│   │   ├── Depts.kt             43 个发文单位静态表（16 学院 + 27 职能部门）
│   │   ├── Parser.kt            列表页 / 详情页选择器
│   │   ├── Doc.kt               docx / xlsx 文本抽取
│   │   ├── Db.kt                SQLite
│   │   └── Prefs.kt             配置与提示词
│   ├── ai/                      LLM 客户端、提示词、引用校验
│   └── ui/                      6 个界面
└── release.jks                  签名证书（**不进仓库**）
```

## 本地构建

需要 JDK 17 + Android SDK（`ANDROID_HOME`）。没有 Gradle 也行，用 Android Studio 打开这个目录即可。

```bash
gradle assembleDebug          # 调试包，装手机上直接跑
gradle assembleRelease        # 需要自备签名证书，通过 KEYSTORE_PATH / KEY_ALIAS 等环境变量配置
```

只改文案 / 提示词的话，主要看这三个文件：

- `ai/Prompts.kt` —— 系统提示词全文
- `data/Prefs.kt` —— 默认的常用提示词
- `data/Depts.kt` —— 学院与部门名单（学校新设学院时补这里）
