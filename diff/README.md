# 本分支的补丁集合

本目录是本 Fork（`Jim` 分支）相对官方 SimpleX 的全部自定义改动，基线是官方 tag **`v7.1.10`**（2026-12-19 变基）。

补丁按**功能**划分，不按提交划分：一个补丁文件 = 本分支的一个特色功能。文件名不带数字前缀。

## 一条命令得到本分支

```bash
git clone https://github.com/Jimmy32767255/Simplex-Chat-Jim.git
cd simplex-chat
git checkout v7.1.10
git apply /path/to/diff/all-features.patch
```

`all-features.patch` 是 `v7.1.10` → 本分支全部改动的合并补丁（不含 `diff/` 目录本身），每次本分支更新都会重新生成。

## 想只启用某个功能？

每个 `<功能名>.patch` 都是**独立**的：它由「该功能在 `v7.1.10` 上单独重建」得到，可以直接打到干净的官方 `v7.1.10` 上：

```bash
git clone https://github.com/Jimmy32767255/Simplex-Chat-Jim.git
cd simplex-chat
git checkout v7.1.10
git apply /path/to/diff/network-status-dot.patch
```

注意：因为每个功能都独立基于 `v7.1.10`，**多个功能补丁之间不能叠加**（它们会修改同一批文件、同一个位置）。要一次获得全部功能，请用 `all-features.patch`。

## 补丁清单

| 补丁 | 功能 |
| --- | --- |
| [`desktop-enter-key-settings.patch`](desktop-enter-key-settings.patch) | 桌面端可分别选择「发送」与「换行」的按键组合 |
| [`group-wide-switch-address.patch`](group-wide-switch-address.patch) | 一键更改群中所有成员的接收地址（重建全部连接） |
| [`batch-add-servers.patch`](batch-add-servers.patch) | 手动添加服务器支持一次粘贴多台（换行分隔） |
| [`server-group-and-note.patch`](server-group-and-note.patch) | 自定义服务器分组与备注 |
| [`view-and-copy-avatar.patch`](view-and-copy-avatar.patch) | 点击头像可查看大图并复制图片 |
| [`group-members-connection-rate.patch`](group-members-connection-rate.patch) | 群成员连接率与百分比显示（含仅计自己一次的修复） |
| [`collapse-group-members.patch`](collapse-group-members.patch) | 收起/展开群成员列表 |
| [`network-status-dot.patch`](network-status-dot.patch) | 私聊标题、主页用户名与群成员名旁的连接状态圆点（含状态来源与启动显示两处修复） |
| [`servers-import-export.patch`](servers-import-export.patch) | 自定义服务器的导入与导出（JSON，带安全提示） |
| [`group-connection-dot-home.patch`](group-connection-dot-home.patch) | 主页聊天列表群名左侧的成员连接率圆点 |
| [`favorites-pinned-first.patch`](favorites-pinned-first.patch) | 设置项：把收藏的联系人/群视为置顶 |
| [`copy-selected-messages.patch`](copy-selected-messages.patch) | 多选消息批量复制（含自身署名、最旧在前、特殊消息与媒体占位符、`yyyy/MM/dd HH:mm` 绝对发送时间） |
| [`time-format.patch`](time-format.patch) | 时间制式：跟随系统 / 12 小时 / 24 小时 |
| [`select-to-here.patch`](select-to-here.patch) | 多选模式下的「选择到此处」 |
| [`rainbow-theme.patch`](rainbow-theme.patch) | 自定义主题颜色的彩虹模式（含变速、聊天颜色、文字彩虹、低性能模式与聊天页刷新修复） |
| [`message-preview.patch`](message-preview.patch) | 发送键旁的消息预览（渲染发送后效果） |
| [`copy-with-quote.patch`](copy-with-quote.patch) | 复制消息时带上引用内容 |
| [`chat-export.patch`](chat-export.patch) | 聊天记录导出为 TXT（设置页入口，多会话多选、类型/方向/日期筛选，按会话导出文件；含其依赖的复制格式化函数） |
| [`in-app-chat-translation.patch`](in-app-chat-translation.patch) | 应用内聊天翻译（右键/输入框/自动翻译、多服务商、语言方向与布局修复） |
| [`desktop-packaging-native-core.patch`](desktop-packaging-native-core.patch) | 桌面分发包打包原生核心库，修复启动 UnsatisfiedLinkError 与按版本安装 |
| [`android-core-libs-per-version.patch`](android-core-libs-per-version.patch) | 安卓核心库按版本安装，修复 7.1.2 链接失败 |
| [`desktop-data-and-download-folders.patch`](desktop-data-and-download-folders.patch) | PC 端自定义数据目录与下载目录（含启动参数可见性修复） |
| [`destroy-all-data.patch`](destroy-all-data.patch) | 主页工具栏销毁按钮：清空全部本机数据并回到引导页 |
| [`interface-font.patch`](interface-font.patch) | 外观设置里选择界面字体 |
| [`ripple-responder.patch`](ripple-responder.patch) | Android 注册为 Ripple（PanicKit）响应者：已连接触发应用的信号立即销毁全部数据（独立补丁包含其依赖的 `destroy-all-data` 销毁逻辑） |
| [`material-you.patch`](material-you.patch) | 支持 Material You 并在外观设置中添加开关（Android 12+，开启后动态调色板完全接管主题颜色） |
| [`hide-from-recents.patch`](hide-from-recents.patch) | 隐私设置“设备”区块新增“不在任务切换器中显示”开关及说明（Android 端排除最近任务并关闭其截图） |

`project-bookkeeping.patch` 不属于功能：它包含本分支的跟踪文档（`TODO.md`、`apps/multiplatform/product/`、`apps/multiplatform/spec/`、`plans/`、`apps/multiplatform/plans/`、`apps/multiplatform/README.md`、`.gitignore`）。这些文档在官方仓库里也存在且上游会持续改动，因此从功能补丁中剥离，单独维护。

## 自检脚本

```bash
bash diff/regen.sh --features        # 重新生成全部补丁（读 feat/* 分支）
bash diff/compile-check.sh <临时 worktree>              # 每个补丁单独 apply 到 v7.1.10 并编译
bash diff/compile-check.sh <临时 worktree> --test       # 同上，跑 :common:desktopTest
```

`compile-check.sh` 存在的理由：**补丁能干净 apply 不代表能独立编译**。功能之间会共享符号（同一文件里的 import、helper 函数、偏好项），拆分时容易漏。脚本会为每个补丁准备环境（复制 nanohttpd 子模块、必要核心库）、强制 `-Pkotlin.compiler.execution.strategy=in-process`（沙箱里 `~/.local/share/kotlin/daemon` 只读），再跑 `:common:compileKotlinDesktop`。

注意（本机沙箱）：7.1.6 起 skiko 为 `0.9.24`，它会往 `~/.skiko` 解压 native 库，而本机该目录只读，`:common:desktopTest` 的渲染类测试会报 `IOException`/`UnsatisfiedLinkError`。跑测试时用可写目录里的 `libskiko-linux-x64.so`：`-Dskiko.library.path=<可写目录>`（通过 Gradle init 脚本对 `Test` 任务设 `systemProperty`）。该原生库必须从 Gradle 缓存的 `skiko-awt-runtime-linux-x64-0.9.24.jar` 解出（含 `_nSetFontRastrSettings` 等符号）；`~/.skiko/skiko-linux-x64-c733456…` 那份是坏缓存，加载它会报 `UnsatisfiedLinkError: _nSetFontRastrSettings`。`FallbackFontTest` 会 fork 独立 JVM，不继承该参数，属于环境限制。

注意：`feat/*` 分支上编译时**不要用符号链接**借用子模块——`git add -A` 会把符号链接记成 `120000` 条目，让补丁指向本机绝对路径、在别的机器上不可用。要用 `cp -r` 复制真实目录，并删掉复制过来的 `.git` 文件（否则 worktree 里后续 git 命令会报 "gitfile 没有指向一个有效的仓库"）。

## 与历史版本的关系

- 2026-11-09 之前基于官方 7.0.4；之后升到 7.1.2；2026-11-16 升到 7.1.4；2026-12-02 起基线为 7.1.6；2026-12-07 起基线为 7.1.7；2026-12-16 起基线为 7.1.9；2026-12-19 起基线为 7.1.10。
- 旧补丁 `0000-todo-list.patch` … `0039-*.patch` 按提交编号生成，已被本目录的按功能划分方案取代。
