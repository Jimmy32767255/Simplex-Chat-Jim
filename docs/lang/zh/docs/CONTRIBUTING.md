| 中文 | [EN](/docs/CONTRIBUTING.md) |

---
title: Contributing guide
revision: 25.07.2025
---

| 更新于 25.07.2025 | 语言: 中文, [EN](/docs/CONTRIBUTING.md), [FR](/docs/lang/fr/CONTRIBUTING.md), [CZ](/docs/lang/cs/CONTRIBUTING.md), [PL](/docs/lang/pl/CONTRIBUTING.md) |

# 贡献指南

## 关注用户问题

我们不会为了改进代码而修改代码——任何改动都必须解决具体的用户问题或请求。

## 尽早讨论计划

请在贡献之前与项目团队讨论你想解决的问题以及详细的实现方案，以避免浪费时间与返工。你的贡献能否被接受，取决于你是否愿意并有能力对提交的内容进行迭代，以达到项目团队所要求的交付质量、编码风格、测试覆盖度以及符合团队对用户需求的理解。

## 遵循项目结构、编码风格与方法

./contributing/PROJECT.md 包含关于本 `simplex-chat` 仓库结构的信息。

./contributing/CODE.md 包含 `simplexmq` 和 `simplex-chat` 两个仓库通用要求的具体说明。

仓库根目录的 CLAUDE.md 为 Claude Code 导入了这些文件、本指南和 ../scripts/ci/README.md；apps/ios/CLAUDE.md 和 apps/multiplatform/CLAUDE.md 各自导入对应应用的 README。

## 启用 SQLCipher 加密编译

在项目根目录添加 `cabal.project.local`，写入 OpenSSL 头文件和库的位置，并设置加密模式标志：

```
cp scripts/cabal.project.local.mac cabal.project.local
# 或
# cp scripts/cabal.project.local.linux cabal.project.local
```

## MacOS 上的 OpenSSL

MacOS 默认自带 LibreSSL，从源码编译 SimpleX 必须安装 OpenSSL。

可以通过 `brew install openssl@3.0` 安装 OpenSSL。

你还需要将 `/opt/homebrew/opt/openssl@3.0/bin` 加入 PATH，一切才能正常工作。


## 项目分支

**simplex-chat 仓库中**

- `stable` - 应用的稳定版本，可用于从上一个稳定版本更新（GHC 9.6.3）。

- `master` - 用于发布 beta 版本的分支（同时兼容 GHC 9.6.3 和 8.10.7）。Nix 构建时，Android armv7a 核心库使用 GHC 8.10.7，其余核心库使用 GHC 9.6.3。

**simplexmq 仓库中**

- `master` - 同时兼容 GHC 9.6.3 和 8.10.7。

## 开发与发布流程

1. simplex-chat 和 simplexmq 两个仓库的 PR _只_提交到 `master` 分支。

2. 要为 Android、iOS 和 Windows 构建核心库，需将 `master` 分支推送到 GitHub。

3. 所有核心库都应从 `master` 分支构建。

4. 要构建 Desktop 和 CLI 应用，在 `master` 分支打 tag，APK 文件应附加到 release 中。

5. 在 App Store 和 Play Store 公开发布之后，将 `master` 合并到 `stable`。

6. 另外，在稳定版发布时，simplexmq 仓库的 `master` 分支也应合并到 `stable` 分支。

## 分支与 PR

PR 名称的第一个词使用改动范围（或逗号分隔的多个范围），后跟冒号。提交名称本身应使用小写、现在时。

simplex-chat 仓库的 PR 名称会用于发布说明，应描述所解决的问题而非改动本身。可选的 PR 范围：
- ios
- android
- desktop
- core
- docs
- website
- ci

我们采用 squash 合并 PR，评审之后不要重写分支历史。

对于一些复杂功能，我们会创建 feature 分支，完成后合并——不要直接向其提交 commit，应向 feature 分支提交 PR。

## Pull request 与 CI

1. 以 draft 形式打开指向 `master` 的 pull request。draft 状态下，CI 运行精简构建：一个 Linux 任务构建并测试改动的范围，以及仅当 iOS 代码有变化时才运行的一个 macOS 任务（CI 指南：scripts/ci/README.md）。
2. 在描述的 `ci-tests` 块中选择核心测试，每行一个 hspec 匹配模式。`/` 运行所有测试；没有该块时，精简构建不运行任何核心测试。
3. 继续向同一分支推送改动；draft 状态下，每次推送都会运行精简构建。
4. 一旦就绪，将 pull request 标记为 ready for review。此后 CI 在每次推送时运行完整矩阵，并请求代码所有者评审。
5. 需要继续开发时再标回 draft。批准后，CI 通过即以 squash 方式合并 pull request。
6. 对尚无 CI 测试的范围的改动，会在同一个 pull request 中把它的构建和测试加入 CI。

## GHC 8.10.7 与 GHC 9.6.3 的差异

1. 主要差异与 `DuplicateRecordFields` 扩展有关。

在 GHC 9.6.3 中使用 selector 时无法再指定类型，需要改用 OverloadedRecordDot 扩展和语法，而这些在 GHC 8.10.7 中必须移除：

```haskell
{-# LANGUAGE DuplicateRecordFields #-}
-- GHC 9.6.3 中需要时使用
{-# LANGUAGE OverloadedRecordDot #-}

-- GHC 9.6.3 语法
let x = record.field

-- GHC 8.10.7 语法（在 GHC 9.6.3 中已移除）
let x = field (record :: Record)
```

使用 record update 语法时仍可指定类型，用该 pragma 抑制编译器警告：

```haskell
-- GHC 9.6.3 中需要时使用
{-# OPTIONS_GHC -fno-warn-ambiguous-fields #-}

let r' = (record :: Record) {field = value}
```

2. 大多数 monad 函数现在必须从 `Control.Monad` 导入，而不是从特定的 monad 模块（例如 `Control.Monad.Except`）导入。

```haskell
-- GHC 9.6.3 中需要时使用
import Control.Monad
```

[这个 PR](https://github.com/Jimmy32767255/Simplex-Chat-Jim/pull/2975/files) 包含了全部差异。


## 改善远程桌面连接的跨版本兼容性

UI 已经可以处理聊天和聊天项的 JSON 转换失败，这同时有助于调试和降级。

虽然可以通过提高远程连接的版本来让不同版本互不兼容，但这会损害远程连接的体验，因为受不同发布周期影响，用户在很多情况下无法同时升级移动端和桌面端应用。

这对 Android 应用用户尤其成问题，因为他们只能通过导出/导入来降级——旧版本无法直接覆盖安装在新版本之上。

PR #6105 通过以下方式改善了这一点：
- 添加 CInfoInvalidJSON 构造器，使无法解析的聊天在远程连接中显示为 "invalid chat"（如同 UI 中存在 API 中没有的字段），
- 修改 CIContent 的 JSON 解析，使其在平台专属的 JSON 解析器中回退到 CIInvalidJSON。

为避免列表中出现 "invalid" 聊天，我们需要在 JSON 编码层面维护 AChat 类型及其子类型的前向兼容性：
- 新增字段一律以可选形式加入这些类型，
- 在合适的情况下，为新字段的类型添加 FromJSON 实例的 `omittedField` 方法以提供默认值，
- 将新定义的必需（非可选）原始字段定义为 newtype，并在 JSON 实例中提供 `omittedField`。

为避免聊天项回退为无效 JSON，应对 ChatItem 类型及其子类型做同样的处理。当向所有 CIContent 都会用到的类型添加字段时尤其重要，否则所有聊天项都会损坏。
