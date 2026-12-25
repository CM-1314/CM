# jump3r（第三方开源组件）

格式大师的 MP3 编码由本目录的 jump3r 源码完成。

| 项目 | 内容 |
| --- | --- |
| 名称 | jump3r · Java Unofficial MP3 EncodeR |
| 坐标 | `de.sciss:jump3r:1.0.5`（Maven Central） |
| 来源 | `jump3r-1.0.5-sources.jar`，与原先直接打包的 `jump3r.jar` 同一版本（逐字节一致） |
| 上游 | https://git.iem.at/sciss/jump3r |
| 简介 | LAME 3.98.4 的纯 Java 移植：由 Ken Händel 为 jump3r 项目从 C 代码译出，Vadym Vikulin、Hanns Holger Rutz 等维护 |
| 许可 | GNU Lesser General Public License v2.1 或更高版本（LGPL-2.1+），全文见同目录 `LICENSE` |
| 版权 | LAME 项目（Mark Taylor、Takehiro Tominaga 等）、Ken Händel、Vadym Vikulin、Hanns Holger Rutz |

## 目录

```
third_party/jump3r/
  LICENSE                           LGPL-2.1 全文
  NOTICE.md                         本说明
  pom.xml                           上游 1.0.5 的 Maven 描述文件（原样保留）
  src/main/java/de/sciss/jump3r/
    lowlevel/LameEncoder.java       编码入口（被 core/Mp3Writer.java 调用）
    lowlevel/LameDecoder.java
    mp3/*.java                      LAME 编码器移植
    mpg/*.java                      MPEG 解码相关（LAME 内部混响等使用）
    Main.java                       上游的命令行前端，Android 构建时不参与编译
```

## 格式大师做了哪些改动

* 源码原样取自 `de.sciss:jump3r:1.0.5-sources.jar`，**没有改动任何一行代码**。
* `Main.java`（上游的命令行前端）依赖 `java.beans.PropertyChangeSupport` 与 `javax.sound.sampled.AudioSystem` 的桌面端能力，Android 上不可用，因此构建时只编译 `lowlevel / mp3 / mpg` 三个包；`Main.java` 仅作原样保留。
* `LameEncoder` 引用的 `javax.sound.sampled.AudioFormat` 与 `AudioSystem.NOT_SPECIFIED` 在 Android 上不存在，项目在 `app/src/main/java/javax/sound/sampled/` 提供了最小替身类。
* 原先放在 `libs/jump3r.jar` 的预编译包已删除，改为直接用本目录源码参与编译（`build.sh` 与 `app/build.gradle` 均已指向这里）。

## 许可提示

jump3r 本身适用 LGPL-2.1+，可以自由使用、研究、修改与再分发，包括商业用途。
格式大师项目整体以根目录 `LICENSE`（格式大师开源许可协议 1.0：禁止商用、禁止任何形式牟利）发布，
该协议只约束格式大师自己的代码与整体作品；就 jump3r 库本身而言，任何人仍可直接依据 LGPL-2.1+ 行使其权利。
