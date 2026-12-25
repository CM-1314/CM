# 格式大师 · Format Master v1.3.1

离线运行的 Android 格式转换工具：没有网络权限、没有广告、没有水印。
应用图标换成蓝青 3D 循环箭头 + 文档 + 水晶方块；界面重做成「纸感 + 钴蓝点缀」的中性色设计，
主按钮是自绘的液态玻璃（透镜渐变、手指光斑跟手、按压缩回弹、松手涟漪、待机扫光），支持深色模式。

## 三个主界面（底部导航）

| 页签 | 内容 |
| --- | --- |
| 转换 | 顶部「通用转换」主卡：上传文件后自动识别类型并列出它能转成的所有格式；下方 11 个常用工具（顺序可在设置里调整） |
| 批量 | 一次多选文件 → 每个文件各自挑目标格式 → 逐个排队转换并显示进度 → 「保存全部结果」批量写入你选的文件夹 |
| 应用 | 应用中心：关于我们、赞助我们（赞赏码 + 分享给朋友）、设置（深色模式 + 功能排序）、使用指南、开源协议、清理缓存 |

另外支持从别的应用「打开方式」把文件直接带进通用转换。

## 能转的格式（23 种）

MP3、M4A、WAV、MP4、GIF、PNG、JPG、WEBP、BMP、ICO、PDF、TXT、HTML、RTF、MD、JSON、CSV、TSV、XML、YAML、ZIP、TAR、TAR.GZ

通用转换会识别 7 大类源文件（视频 / 音频 / 图片 / PDF / 文本 / 表格数据 / 压缩包），
列出所有可用目标并排除和源文件相同的格式；每个目标都有一句说明与可选项：

* 视频 → MP3 / M4A / WAV / GIF（开头时长、宽度）
* 音频 → MP3 / M4A / WAV（码率）或 MP4 纯黑画面视频（9:16、16:9、1:1 等，1080×1920，15 fps）
* 图片 → PNG / JPG / WEBP / BMP / ICO / GIF / PDF（缩放边长、质量、ICO 尺寸）
* PDF → 每页一张 PNG / JPG / WEBP
* 文本（txt / md / html / rtf 等）→ TXT / HTML / RTF / MD / PDF / PNG / JPG / WEBP（字号、底色、页宽）
* 表格数据（CSV / TSV / JSON）→ JSON / CSV / TSV / XML / YAML / HTML
* 压缩包（zip / tar / tar.gz / tgz / gz）→ ZIP / TAR / TAR.GZ，另有「解压到文件夹」

## v1.3.1 更新

* MP3 编码器 jump3r 不再只附预编译的 `libs/jump3r.jar`：完整源码放进 `third_party/jump3r/`
  （`de.sciss:jump3r:1.0.5-sources.jar` 原样 74 个 `.java`，逐字节核对与原先 jar 同版本），
  附带 `LICENSE`（LGPL-2.1 全文）与 `NOTICE.md`（来源、作者、改动说明）。
* `build.sh` 与 `app/build.gradle` 改为直接编译 `third_party/jump3r` 源码，删除 `libs/jump3r.jar`，
  仓库内已无任何预编译二进制依赖，克隆下来即可从源码完整构建。
* 补充 Android 缺失的 `javax.sound.sampled.AudioSystem` 替身（仅 `NOT_SPECIFIED` 常量），
  与原有 `AudioFormat` 替身一起让 jump3r 源码在手机上编译通过；上游命令行 `Main.java` 原样保留但不参与编译。
* `LICENSE` 新增第九条「第三方组件」：jump3r 适用 LGPL-2.1+，其授权独立于本项目协议。

## v1.3.0 更新

* 赞助我们：内置作者的微信赞赏码（黑金海报风格的原图，直接显示在卡片里，圆角裁切），
  新增「保存赞赏码」按钮（经系统文件选择器保存到手机，方便在微信里识别），
  并保留「分享给朋友」的推荐分享按钮（文案改为免费开源版本）。
* 新增「开源协议」页面（应用中心 → 开源协议）：说明本项目为公开源码的开源项目；
  允许个人学习、自用、修改与非商业分享；明确禁止商用、禁止任何形式牟利；
  禁止去除署名、冒名、以其他许可再授权；并附分发条件、授权终止、免责声明与侵权追究。
* 关于我们：新增「开源项目」「禁止商用」标签与「开源协议」信息行；使用指南新增第 15 条。
* 源码根目录新增 `LICENSE`（格式大师开源许可协议 1.0 / FMOSL 1.0，含英文摘要）。

## 开源协议摘要

本项目以 `LICENSE`（格式大师开源许可协议 1.0）发布：**开源项目，禁止商用，禁止任何形式牟利**。
内嵌的第三方组件 jump3r 例外，适用其自身的 LGPL-2.1+ 许可（见 `third_party/jump3r/`）。
欢迎个人学习、自用、修改与非商业分享（须保留署名「CM程沐」与本协议）；不得收费售卖、付费下载、
内购、投广告、捆绑收费、引流变现或用于任何经营性用途。完整条款以根目录 `LICENSE` 为准。

## v1.2.1 修复

* 启动崩溃：`FlowLayout` 继承了 `ViewGroup` 但没提供默认 `LayoutParams`，首页「通用转换」卡片里的两枚小标签 `addView` 时抛出 `IllegalArgumentException: generateDefaultLayoutParams() cannot return null`。已补齐 `generateDefaultLayoutParams / generateLayoutParams / checkLayoutParams`（统一返回 `MarginLayoutParams`），裸 `addView` 与 `measureChildWithMargins` 都能正常工作。

## 已知未真机验证项

开发环境没有模拟器/真机，以下依赖系统编解码器与 GPU 的部分需要装机确认：
`MediaCodec` 音视频解码编码、`PdfRenderer` 渲染 PDF、液态玻璃按钮观感、深色模式实际渲染、自适应图标在各家桌面上的裁切。

## 构建

* 直接装：`格式大师-v1.3.1.apk`（v1+v2 签名，minSdk 26 / Android 8.0+，versionCode 6，可直接覆盖 v1.3.0）
* 命令行：先安装 JDK 及 Android SDK Build Tools / Platform，再设置 `ANDROID_SDK_ROOT`，运行 `bash build.sh`。默认只生成未签名 APK，不会生成或读取仓库内的签名密钥。
* 可选签名：设置 `SIGNING_KEYSTORE`、`SIGNING_KEY_ALIAS`、`SIGNING_STORE_PASSWORD`，如密钥密码不同再设置 `SIGNING_KEY_PASSWORD`。请只在自己的安全环境中提供这些变量，绝不要把密钥库或密码提交到 Git。
* Gradle：仓库带 AGP 8.1.4 配置，`File → Open` 根目录即可；Gradle 与 `build.sh` 均使用 Java 8 源/目标兼容级别。MP3 编码器 jump3r 的源码在 `third_party/jump3r/`（LAME 的纯 Java 移植，LGPL-2.1+），Gradle 与 build.sh 都直接编译这份源码

## 目录

```
app/src/main/java/com/kongzan/formatmaster/
  MainActivity.java   三页签界面、通用/工具/批量任务流
  Prefs.java          深色模式与排序
  core/               Formats、ConvertEngine、AudioExtract、AudioToVideo、Mp3Writer、GifEncoder、
                      PdfTool、ImageTool、ImageCodec、DocFormat、DataFormat、ArchiveTool 等
  ui/                 Ui（浅/深色板）、GlassButton、HeroBackdrop、Toggle、FlowLayout、IconView
app/src/main/res/drawable-nodpi/reward_qr.jpg   赞助页赞赏码原图
LICENSE              格式大师开源许可协议 1.0
third_party/jump3r/  第三方组件 jump3r 1.0.5 完整源码 + LICENSE(LGPL-2.1) + NOTICE.md + pom.xml
```

版权所有 © CM程沐


## 发布与签名安全说明

公开源码包不包含 Android 发布签名私钥（keystore）。仓库中的 APK（如有）只包含用于验证签名的公钥证书信息，不包含签名私钥。请勿上传 `*.jks`、`*.keystore`、`*.p12`、密码或其他签名凭据；`.gitignore` 已加入相应忽略规则。若签名私钥曾经公开，应评估密钥泄露风险；更换密钥可能导致旧安装无法直接覆盖升级。

## 许可范围说明

根目录 FMOSL 1.0 对格式大师自有代码施加非商业限制，并非 OSI 认可的标准开源许可证。jump3r 是例外，继续独立适用 LGPL-2.1-or-later。若目标是符合 OSI 定义的“开源软件”，必须另行调整格式大师自有代码的许可条款；仅公开源代码并不自动构成标准意义上的开源。
