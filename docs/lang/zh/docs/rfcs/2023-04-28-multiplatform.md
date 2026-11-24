| 中文 | [EN](/docs/rfcs/2023-04-28-multiplatform.md) |

# 跨平台

SimpleX 支持 Android、iOS 和桌面端（仅终端模式）。我们的想法是做一个带 UI 的桌面应用，它像一个独立客户端一样工作，不链接任何移动应用。架构与移动端相同（UI + 通过 Haskell 库的后端）。UI 将使用我们已经熟悉的 Jetpack Compose 构建，但采用其多平台版本 [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform)，由 Jetbrains 团队（Kotlin 和 Intellij IDEA 背后的团队）开发。通过使用 Compose 的多平台版本，应用可以运行在任何支持 JVM 的平台上（初始迭代将仅基于 JVM，不含原生部分）。
使用 JVM 的优点：
+ 应用当前使用的库在那里也能得到支持（除了 Android 专属库，它们在桌面版中完全不用）
+ 在调用平台相关方法（如获取时间）方面，代码只需稍作修改。若用原生版本，则需要使用提供这些数据的多平台库
+ 它支持 Swing，可以让我们在显示一些非普通控件（如视频播放器）时更灵活
+ 很多库只存在于 JVM 世界
+ 性能好。

使用 JVM 的缺点：
- 必须把 JVM 运行时放进二进制里，或向应用的最终用户提供如何安装 JVM 的文档
- 与原生版本相比内存占用更高。

迁移到多平台包括以下步骤：
- 使用 `.kts` 文件作为 Gradle 项目，把文件移动到 Compose Multiplatform 项目结构中
- 把代码划分为仅 Android、仅桌面和公共部分。公共部分调用的方法表现得像接口，在当前平台上执行，公共部分无需关心实现
- 在桌面部分为视频/音频/麦克风/摄像头等硬件功能创建 stub，Android 部分保持原样
- 让项目在桌面端不使用硬件功能的情况下成功构建
- 像[这里](https://github.com/JetBrains/compose-multiplatform/blob/master/experimental/components/VideoPlayer/demo/src/jvmMain/kotlin/org/jetbrains/compose/videoplayer/demo/Main.kt)那样实现视频支持。底层使用 [vlcj](https://github.com/caprica/vlcj) 库，它使用 VLC 原生库
- 使用同一个 `vlcj` 库实现音频支持
- 使用 [webcam-capture](https://github.com/sarxos/webcam-capture/tree/master/webcam-capture-drivers/driver-vlcj) 实现摄像头支持，它同样使用 `vlcj`
- 由于在此阶段我们已有可用的摄像头，二维码扫描器也将由 Android 上已在使用的库实现
- 借助 [webrtc-java](https://github.com/devopvoid/webrtc-java) 辅助库为使用 Google 的 WebRTC 库重写整个 WebRTC 栈，但使用 [我们自己的 WebRTC 库构建](https://github.com/simplex-chat/WebRTC)，因为它包含我们对加密/解密可能性的修改。Android 也必须使用它
- 确保应用可以在所有带 JDK 的平台上运行
- 准备每个平台的二进制分发。
