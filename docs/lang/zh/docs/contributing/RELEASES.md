| 中文 | [EN](/docs/contributing/RELEASES.md) |

# 库与软件包发布

## 发布

| 发布 | 位置 | 版本 | 发布时机 |
|---|---|---|---|
| libsimplex | simplex-chat-libs release `core-<version>` | `simplex-chat.cabal` 的 `version` | 以新核心版本 push 到 master 或 stable |
| Node.js 插件（add-on） | simplex-chat-libs release `nodejs-addon-<提交的前 7 个字符>` | | 以未发布的插件源码 push 到 master 或 stable |
| `@simplex-chat/types` | npm | `packages/simplex-chat-client/types/typescript/package.json` 的 `version` | 库发布时带有未发布的 types 版本 |
| `simplex-chat` | npm | `packages/simplex-chat-nodejs/package.json` 的 `version` | 以未发布版本 push 到 master 或 stable |
| `@simplex-chat/mcp` | npm | `packages/simplex-chat-mcp/package.json` 的 `version` | 以未发布版本 push 到 master 或 stable，且其锁定的 `simplex-chat` 与 `@simplex-chat/types` 版本已在 npm 上 |
| `simplex-chat` | PyPI | `packages/simplex-chat-python/src/simplex_chat/_version.py` 的 `__version__` | 以未发布版本 push 到 master 或 stable |

插件（add-on）源码：
- `packages/simplex-chat-nodejs/binding.gyp`
- `packages/simplex-chat-nodejs/cpp/`
- `packages/simplex-chat-nodejs/package.json` 的 `devDependencies` 中的 `node-addon-api` 版本

Types 源码，与该分支上一次库发布比较：
- `packages/simplex-chat-client/types/typescript/src/`
- `packages/simplex-chat-client/types/typescript/package.json`，除 `version` 和 `simplexChatCore` 外（这两项由库发布写入）

simplex-chat-libs 中的发布状态：

```
draft       由 maybe-release 创建；资产由构建任务上传
published   所有资产齐全；由 releases 任务发布
```

npm tag：带 prerelease 部分的版本用 `beta`，否则用 `latest`。

发布与发行独立于 Haskell 测试结果。

simplex-chat-libs 的 `releases.toml`，由 `build.yml` 写入：

```
core.<branch>.<version>     库发布对应的提交；branch：master 或 stable
npm.<package>.<version>     发行对应的提交
pypi.<package>.<version>    发行对应的提交
```

## 库发布

1. 在 master 或 stable 上，`git pull` 之后：

   ```
   python3 scripts/ci/packages_release.py core-release <version>
   ```

   校验：版本高于该分支记录的最高版本。

   写入：
   - `simplex-chat.cabal` 的 `version`
   - 若 types 自该分支上一次库发布以来有变更：types 的 `version`（递增）、`simplexChatCore`、types README 的 `SimpleX Chat core:` 行

   `--types-version` 设置 types 版本，用于某个应用版本的首次发布，例如 `--types-version 7.1.0-beta.7.1`。

2. 提交，push 到同一分支。

3. `build.yml` 的运行：
   - `maybe-release`：为该提交申明版本，创建 draft `core-<version>`
   - 构建任务：上传 6 个库 zip；macOS 库以 Developer ID 签名并公证
   - `releases`：发布 release
   - `publish`：发布 `@simplex-chat/types`（当其版本未发布时）
   - `record`：记录 types 版本

申明失败（所有构建任务被跳过）的情形：
- 版本低于该分支记录的最高版本
- types 有变更，但该 types 版本已发布
- types 有变更，但 `simplexChatCore` 与核心版本不一致

申明失败后，会 push 一个修复提交；版本由下一次 push 申明。

不完整的 draft：由该次运行中失败任务的重跑补全。由于该版本已记录为属于另一个提交，后续 push 会跳过它。

## 插件（add-on）发布

以未发布的插件源码 push 到 master 或 stable 时 `build.yml` 的运行：
- `maybe-release`：创建 draft `nodejs-addon-<提交的前 7 个字符>`，说明为 `sources: <插件源码的哈希>`
- 构建任务（5 个平台）：构建插件，用该分支最新的库发布进行测试，上传
- `releases`：发布 release

不完整的 draft：由重跑或下一次以相同插件源码的 push 补全。

## 软件包发布

1. 在 master 或 stable 上，`git pull` 之后：

   ```
   python3 scripts/ci/packages_release.py prepare [nodejs] [python]
   ```

   未列出时处理两个软件包。

   校验：
   - 该分支已记录已发布的库发布
   - 插件发布已带全部资产发布（Node.js）
   - types 版本已在 npm 上发布（Node.js）
   - Python types 自被锁定库发布的提交以来无变更（Python）
   - 被锁定的发布已发布，且 SHA-256 一致
   - 每个被锁定的资产下载后 SHA-256 均匹配

   写入：
   - `packages/simplex-chat-nodejs/src/release.ts` 与 `_version.py` 中的锁定（pins）：该分支最新的库发布、当前源码对应的插件发布（Node.js）、每个资产的 SHA-256
   - `@simplex-chat/types` 依赖：`^<types version>`（Node.js）
   - 软件包版本：当锁定或软件包文件有变更时递增已发布版本

   `--nodejs-version` 与 `--python-version` 设置版本，用于某个应用版本的首次发布，例如 `--nodejs-version 7.1.0-beta.7.1 --python-version 7.1.0b7`。

2. 提交，push 到同一分支。

3. `build.yml` 的运行：
   - 构建任务（5 个平台）：测试软件包，Node.js 使用被锁定的插件
   - `publish`：检查 5 个平台的软件包测试与锁定，未发布版本以 trusted publishing 发布
   - `record`：记录已发布版本

失败后仍未发布的版本：由下一次对该分支的 push 发布。

## MCP 服务器发布

1. 在 master 或 stable 上，在 `packages/simplex-chat-mcp` 中：设置 `package.json` 的 `version`，必要时更新 `simplex-chat` 与 `@simplex-chat/types` 的锁定，然后：

   ```
   npm install --package-lock-only
   ```

2. 提交，push 到同一分支。

3. `build.yml` 的运行：
   - `publish`（在被锁定版本已上 npm 时）：用 `npm ci` 从已发布的软件包安装该软件包，进行类型检查与单元测试，然后以 trusted publishing 发布，其中打包了该次安装所用的生产软件包（`bundleDependencies`），且不带 lockfile
   - `record`：记录已发布版本

5 个平台的软件包测试在此不需要。

在同一提交中锁定版本并同时递增 `simplex-chat` 或 `@simplex-chat/types` 的版本：该版本要在该次运行之后才会上 npm，因此 MCP 版本由之后对该分支的 push 发布，且该运行会显示一条指明被锁定版本的提示。

## 本地发行

1. 软件包发布的第 1 步。

2. 在 Python 虚拟环境中、在本地平台上进行软件包测试（`linux-x86_64`、`linux-aarch64`、`macos-aarch64`、`macos-x86_64` 或 `windows-x86_64`）：

   ```
   scripts/ci/package-tests.sh publish <platform> nodejs python
   ```

3. 在 `packages/simplex-chat-nodejs` 中，带上该版本的 npm tag：

   ```
   npm publish --access public --tag beta
   ```

4. 在 `packages/simplex-chat-python` 中：

   ```
   python -m pip install build twine
   python -m build
   twine upload dist/simplex_chat-<version>*
   ```

5. 提交，push 到同一分支。本地发行的版本会被 `build.yml` 跳过，也不会记录进 `releases.toml`。

## 设置

- simplex-chat-libs：启用了 release 不可变性
- secret `NODEJS_REPO_TOKEN`：simplex-chat-libs 的内容，读写
- secrets `APPLE_SIMPLEX_SIGNING_KEYCHAIN`、`APPLE_SIMPLEX_NOTARIZATION_APPLE_ID` 与 `APPLE_SIMPLEX_NOTARIZATION_PASSWORD`：macOS 库的签名与公证，与桌面应用构建共用
- npm 上 `simplex-chat`、`@simplex-chat/types` 与 `@simplex-chat/mcp` 以及 PyPI 上 `simplex-chat` 的 trusted publisher：workflow `build.yml`
- secrets `NPM_TOKEN` 与 `PYPI_API_TOKEN`：设置时替代 trusted publishing 使用
- 变量 `NPM_SCOPE`、`PYPI_PROJECT`、`PYPI_URL` 与 `PYPI_UPLOAD_URL`：以其他名称发行，用于测试仓库

## Pull request

- `build.yml`，对其为之运行的每个 pull request：在 4 个平台上构建插件并测试软件包（不含 Linux aarch64）；核心有变更时 Linux x86_64 使用由该 pull request 构建的库，其他平台使用被锁定的库
- `packages.yml`，对带有软件包变更但不含 `build.yml` 路径的 pull request：在 5 个平台上构建插件并测试软件包
