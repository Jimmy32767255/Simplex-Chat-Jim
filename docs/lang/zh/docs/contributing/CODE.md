| 中文 | [EN](/docs/contributing/CODE.md) |

# 编码与构建

本文件提供关于编码风格与方法以及代码构建的指引。

## 代码安全

零信任：服务提供者和服务器所有者无法访问用户的数据——设计每个功能时都要以这一约束为前提。每项代码与设计决策都要考虑两个威胁向量：
1. 用户攻击服务提供者；
2. 服务提供者或服务器所有者攻击用户。

默认采用端到端加密、最小化元数据暴露，以及以密码学验证替代信任假设。审查已记录的威胁模型，并监督其遵守情况。

在设计代码和规划实现时：
- 采用对抗性思维，考虑当通信一方为恶意方时可能发生什么。
- 为每项变更制定明确的威胁模型——谁在何种情况下能做出哪些不良行为。

## 代码风格、格式化与方法

项目使用 **fourmolu** 格式化 Haskell 代码。配置位于 `fourmolu.yaml`。

**关键格式化规则：**
- 2 空格缩进
- 函数箭头与逗号尾随、导入/导出风格
- 记录花括号后不加空格：`{field = value}`
- 声明之间单个空行
- 绝不使用 Unicode 符号
- 行内 `let` 风格，`in` 右对齐

**提交前格式化代码：**

```bash
# 格式化单个文件
fourmolu -i src/Simplex/Messaging/Protocol.hs
```

部分使用 CPP 语言扩展的文件无法整体格式化，因此需要逐个格式化代码片段。

**遵循既有代码模式：**
- 与周围代码风格保持一致
- 使用带短别名的限定导入（如 `import qualified Data.ByteString.Char8 as B`）
- 对多字段的类型使用记录语法
- 优先使用显式模式匹配，而非部分函数

**注释政策：**
- 避免复述代码本身已表达的冗余注释
- 只对不明显的设计决策或棘手的实现细节加以注释
- 函数名与类型签名应能自解释
- 不要添加诸如“wire format encoding”（Encoding 类本身就是线上格式）或“check if X”（函数名已经说明）之类的注释
- 假设读者是合格的 Haskell 开发者

**Diff 与重构：**
- 避免不必要的变更与代码移动
- 绝不重命名现有变量、参数或函数，除非重命名本身正是本次变更的目的
- 绝不做重构，除非它实质性地降低解决当前问题的成本（包括重构本身的成本）
- 以最小化代码变更为目标——只做解决用户问题所需的最小改动

**类型驱动开发：**
- 类型必须反映业务语义，而非数据形状。例如 `CIChannelRcv`（频道消息）与 `CIGroupRcv GroupMember`（成员消息）在语义上是不同的——不要仅因数据重叠就把它们合并成 `CIGroupRcv (Maybe GroupMember)`。跨语义构造器重复的模式匹配分支是可以接受的。
- 函数体的重复不可接受。在为既有行为添加新变体时，应参数化现有函数以同时处理两种变体——不要把函数体复制到平行的代码路径中。
- 具体例子：如果 `groupMessageFileDescription` 与 `channelMessageFileDescription` 共享 90% 的逻辑，应提取共享的辅助函数并让两者成为薄封装——不要维护两个几乎相同的函数体。
- 当各变体的返回类型不同时（例如一个返回 `Maybe X`，另一个返回 `()`），使用更一般的返回类型，让调用方丢弃不需要的部分。

**文档与代码结构：**
- **绝不移动既有代码或章节**——在合适的位置添加新内容，不重组既有结构。
- 在文档中添加新章节时，延续既有的编号方案。
- 尽量减小 diff 大小——优先小的、有针对性的变更，而非重组。
- 当你改变了用户在应用中所见或所做的事情时，请在同一个 pull request 中更新用户指南（docs/guide）。

**代码分析与审查：**
- 端到端追踪数据流：从来源，经存储/参数，到消费。标记那些被丢弃后又从部分数据重建的值（例如从缺少原始字段的 URI 中提取）——这通常是 bug。
- 阅读被调用函数的实现，而不仅是签名——如果重复涉及某个被调用函数，检查分解该函数是否能消除重复。
- 不要在分析上省时间。即使接口看起来清晰，也要阅读数据流中的每一个函数——对内部实现的错误假设是遗漏 bug 的主要来源。

### Haskell 扩展
- 默认启用 `StrictData`
- 使用 STM 实现安全并发
- 假定 PostgreSQL 查询存在并发
- 全面的警告标志，配以严格的模式匹配

## 构建命令

```bash
# 标准构建
cabal build

# 快速构建
cabal build --ghc-options -O0

# 构建指定可执行文件
cabal build exe:simplex-chat

# 构建 PostgreSQL 客户端支持
cabal build -fclient_postgres

# 仅客户端库构建（不含服务器代码）
cabal build -fclient_library

# 查找二进制位置
cabal list-bin exe:simplex-chat
```

### Cabal 标志

- `swift`：启用 Swift JSON 格式
- `client_library`：构建不含服务器代码
- `client_postgres`：agent 持久化使用 PostgreSQL 而非 SQLite
- `server_postgres`：服务器队列/通知存储的 PostgreSQL 支持

## 外部依赖

`cabal.project` 中指定的自定义 fork：
- `aeson`、`hs-socks`（SimpleX fork）
- `direct-sqlcipher`、`sqlcipher-simple`（加密 SQLite）
- `warp`、`warp-tls`（HTTP 服务器）
