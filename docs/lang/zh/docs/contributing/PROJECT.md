| 中文 | [EN](/docs/contributing/PROJECT.md) |

# SimpleX-Chat 仓库

本文件提供关于项目结构的指引，帮助在本仓库中进行代码工作。

## 项目概览

SimpleX Chat 是一个去中心化、注重隐私的消息平台，**没有用户标识符**。用户的身份由一次性、按连接划分的消息队列地址标识，而不是任何持久 ID。

**关键组件：**
- **核心库**（Haskell）：`src/Simplex/Chat/` - 聊天协议、控制器、消息处理、数据库存储
- **终端 CLI**：`src/Simplex/Chat/Terminal/`
- **移动应用**：`apps/multiplatform/`（Kotlin Compose Multiplatform，Android/Desktop）
- **iOS 应用**：`apps/ios/`（SwiftUI）
- **机器人框架**：`bots/`、`packages/simplex-chat-nodejs/`
- **网站**：`website/`（11ty + Tailwind CSS）

## 规范文档

聊天协议：docs/protocol/simplex-chat.md

RFC：docs/rfcs

## 核心 Haskell 模块

- `Controller.hs` - 主聊天控制器，统筹所有聊天操作
- `Types.hs` - 核心类型定义（联系人、群组、消息、用户资料）
- `Protocol.hs` - 聊天协议的编码/解码
- `Messages.hs` - 消息类型与处理
- `Store/` - 数据库层（默认 SQLite，可选 PostgreSQL）
  - `Messages.hs` - 消息存储
  - `Groups.hs` - 群组存储
  - `Direct.hs` - 直接聊天存储
  - `Connections.hs` - 连接管理
- `Mobile.hs` - FFI 接口
- `Library/` - 命令与事件处理
  - `Commands.hs` - 所有受支持的聊天命令。可通过 CLI 或 FFI 函数发送。
  - `Subscriber.hs` - 处理来自 [agent](/simplexmq/src/Simplex/Messaging/Agent/Protocol.hs) 的事件

### 数据库迁移

SQLite 迁移位于 `src/Simplex/Chat/Store/SQLite/Migrations/`。PostgreSQL 迁移位于 `src/Simplex/Chat/Store/Postgres/Migrations/`。每个迁移是一个独立模块，命名为 `M{YYYYMMDD}_{description}.hs`。

**重要：** 两个迁移目录中的 `chat_schema.sql` 文件是**由测试自动生成的**——不要直接编辑。它们反映的是所有迁移应用之后的最终 schema 状态。

创建新迁移时：
1. 创建迁移模块（例如 `M20260122_feature.hs`）
2. 在对应的 `Migrations.hs` 文件中注册它
3. 将该模块添加到 `simplex-chat.cabal` 的 exposed-modules 中
4. 运行测试时 schema 文件会自动更新

### 测试结构

测试位于 `tests/`：
- `ChatTests/` - 集成测试（直接聊天、群组、文件、用户资料）
- `ProtocolTests.hs` - 协议编码/解码测试
- `JSONTests.hs` - JSON 序列化测试
- `Bots/` - 机器人相关测试

## 关键依赖

项目使用若干通过 `cabal.project` 管理的自定义 fork：
- `simplexmq` - 核心 SimpleX Messaging Protocol（独立的[仓库](/simplexmq/README.md)）
- `direct-sqlcipher` - 带加密的 SQLite
- `aeson` - JSON 序列化（自定义 fork）

## Android/Desktop（Kotlin Multiplatform）

```bash
cd apps/multiplatform

# 构建 Android 调试 APK；`foss` 发布到 F-Droid/GitHub，`google` 加入 Play Billing。
# 聚合任务按设计会失败，见 apps/multiplatform/README.md
./gradlew assembleFossDebug

# 构建桌面版
./gradlew :desktop:packageDistributionForCurrentOS

# 运行 Android 测试
./gradlew connectedFossDebugAndroidTest
```

### iOS

在 Xcode 中打开 `apps/ios/SimpleX.xcodeproj`。构建目标包括主应用、Share Extension 和 Notification Service Extension。

### 网站

```bash
cd website
npm install
npm run start   # 开发服务器
npm run build   # 生产构建
```
