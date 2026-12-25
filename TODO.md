# 我给 SimpleX 的建议/想要的功能：

目前所有更改以 7.1.10 为基础版本（2026-12-19 由 7.1.9 变基到官方最新正式版 v7.1.10；2026-12-16 由 7.1.7 变基到 v7.1.9；2026-12-07 由 7.1.6 变基到 v7.1.7；2026-12-02 由 7.1.4 变基到 v7.1.6；2026-11-16 由 7.1.2 变基到 v7.1.4；更早的 2026-11-09 由 7.0.4 变基到 7.1.2。旧条目里写的「基于 7.0.4」「基于 7.1.2」「基于 7.1.4」指当时实现的基线），改完一个就在这个文档的对应条目下面新增详细说明，并且将更改存储为差异补丁文件（diff），在进行更改时，应尽量考虑可移植/可升级性，为以后适配官方更高版本做准备。

补丁的组织方式（2026-11-24 起）：`diff/` 里的补丁**按功能划分**，一个补丁文件 = 一个本分支特色功能，文件名不带数字前缀（如 `network-status-dot.patch`）。每个功能补丁都从官方 `v7.1.10` 独立重建，因此可以单独打到干净的官方仓库上；多个功能补丁之间**不能叠加**。需要一次获得全部功能时用 `diff/all-features.patch`：克隆官方仓库、`git checkout v7.1.10`、`git apply diff/all-features.patch`，即可得到与本分支一致的代码。跟踪文档（本文件、`product/`、`spec/`、`plans/` 等）的改动单独放在 `diff/project-bookkeeping.patch`。详见 `diff/README.md`。

对于 AI：假如遇到无法实现、实现困难、官方已实现、破坏现有逻辑和功能、或者改动不确定的地方，请询问我

## feat & add:

- [x] 给外观设置里面加一个选择界面字体的功能
  - **已实现（基于 7.1.4）**：外观页在「字体大小」上方新增「界面字体」分类，一个下拉框提供 5 个选项：`Inter（默认）`、`无衬线`、`衬线`、`等宽`、`手写体`。选择后立即生效，无需重启。
  - 字体作用到整个界面，聊天消息正文也包括在内：`MaterialTheme` 的排版不再写死 `Inter`，而是由 `typographyFor(font)` 按所选字体重建同一套字号与字重；`SimpleXTheme` 与 `SimpleXThemeOverride` 都接入，后者负责聊天界面，漏掉它会让会话仍显示旧字体。
  - 默认值 `Inter` 与改动前完全一致（同一份内置字体、同样的字号与字重），因此不动设置时外观没有任何变化；字符串、聊天列表里原先写死的 4 处 `fontFamily = Inter`（`ChatPreviewView` 两处、`ContactRequestView`、`ContactConnectionView`）已改为跟随主题。
  - 只提供内置 Inter 与 Compose 的四个通用系统字体族，不支持导入字体文件：系统字体族在两端都必然能解析到真实字形，导入字体一旦缺失或损坏没有用户可见的回退。表情（`EmojiFont`）与代码/等宽片段仍用各自字体，因为那是语义而不是风格。
  - 安卓输入框是原生 `EditText`，不继承 Compose 排版，新增 `interfaceTypeface` 同步字体；带自身字体家族的样式（短表情放大样式）保持原样。
  - 偏好项 `interfaceFont`（`AppFont` 枚举，`mkSafeEnumPreference` 存储，未知值安全回退到 `Inter`）**没有**加入 `AppSettings` 跨设备导入/导出结构，备份格式不变；理由与 `fontScale`、`densityScale` 相同——字体依赖具体设备。
  - 改动文件：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/model/SimpleXAPI.kt`（`AppFont`、`interfaceFont`）、`.../ui/theme/Type.kt`（`typographyFor`、`appTypography`、`AppFont.fontFamily`）、`.../ui/theme/Theme.kt`、`.../views/usersettings/Appearance.kt`（`InterfaceFontSection`）、`.../views/usersettings/Appearance.android.kt` 与 `Appearance.desktop.kt`（区块接入）、`.../views/chatlist/ChatPreviewView.kt`、`ContactRequestView.kt`、`ContactConnectionView.kt`、`common/src/androidMain/kotlin/chat/simplex/common/platform/PlatformTextField.android.kt`（`interfaceTypeface`）、`moko-resources/{base,zh-rCN}/strings.xml`（8 个新字符串）。
  - 已知限制：气泡的首行基线内边距仍使用为 Inter 标定的 `INTER_CAP_HEIGHT` 常量，换用更宽的字体族时该内边距会有零点几磅的偏差；布局本身按真实文本测量，不假设字形宽度，因此不会错位或重叠。
  - 文档：`spec/services/theme.md`（新增 Typography and the interface font 小节与源文件表）、`spec/state.md`（`interfaceFont` 偏好行）、`product/views/settings.md`（Appearance 表新增行）、`product/rules.md`（RULE-34，并补齐 RULE-32/33 缺失的目录项）、`product/concepts.md`（PC50）、`product/README.md`、`spec/impact.md`、`spec/README.md`、`plans/2026-11-24-interface-font.md`。
  - 测试：新增 `apps/multiplatform/common/src/desktopTest/kotlin/chat/simplex/app/InterfaceFontTest.kt`（6 个用例：默认值为 Inter、四个系统字体族映射、五种字体下 8 种排版的字号与字重均不变、仅字体家族不同、选项集合去重）；`./gradlew :common:desktopTest --tests "chat.simplex.app.InterfaceFontTest"` 通过。全套 `:common:desktopTest` 为 472 个用例、46 个失败，失败全部是需要 X11/显示环境的渲染类测试（`BubbleLayoutTest`、`TerminalMetaLayoutTest` 等，报 `Can't connect to X11 window server`），与本次改动无关且在改动前同样失败；`:common:compileDebugKotlinAndroid` 通过。差异补丁见 `diff/`。
- [x] 多选消息复制在选中特殊消息（重新协商加密、连接变化、删除群成员等）时没有反应
  - **已实现（基于 7.1.4）**：根因不在复制本身，而在按钮的启用逻辑：`SelectableChatItemToolbars.kt` 的 `recheckItems` 用 `canCopyChatItem` 对选中项逐条取「与」，只要有一条不是普通消息（`msgContent == null`）就把复制按钮整体置灰，点击自然没有任何反应。现在改为：只要有选中项按钮就可用，复制时逐条跳过产不出文本的条目（例如已删除消息），不会因为其中一条特殊消息而整体失效。
  - `canCopyChatItem` 的判据从「必须有 `msgContent`」改为「该条目有可复制文本」，只排除已删除、举报、语音占位（live dummy）这几类；`ChatModel.kt` 新增 `ciCopyBody` 统一决定每条复制出来的正文。
  - 普通文本消息保持原样（发送者、发送时间、正文、引用行）；图片、视频、语音在没有文字说明时复制为界面语言的占位符 `[图片]` / `[视频]` / `[语音消息]`（新字符串 `copy_image_placeholder`、`copy_video_placeholder`、`copy_voice_placeholder`），有说明文字时占位符单独一行、说明在下一行，不丢失用户输入；文件仍复制文件名。
  - 系统消息（`RcvGroupEventContent`、`SndGroupEventContent`、`RcvConnEventContent`、`SndConnEventContent`、`RcvDirectEventContent`、聊天/群功能与偏好变更、通话、群邀请、E2EE 信息等）复制为「时间」换行「事件描述」两行，没有发送者行；收到的群事件保留界面里显示在事件前的成员名（例如「已连接」单独出现没有主语），自己的事件不加名字。连续的合并事件按「逐条」复制，不按界面折叠后的一行复制，因为复制跟随用户勾选的内容。
  - 单条右键菜单同步补齐：原来菜单只在 `msgContent != null` 的分支里给 Copy，系统消息完全没有复制项；新增 `SpecialItemDropdownMenu`（Copy、Info、Delete、Select），覆盖事件、功能变更、E2EE 信息、通话、群邀请等分支，避免改动普通消息菜单里的回复/编辑/转发等条件。
  - 当选中项全部无法产出文本（例如只选了已删除消息）时，点击复制不再静默复制空字符串，而是提示 `nothing_to_copy`（「没有可复制的内容」）。
  - 改动文件：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/model/ChatModel.kt`（`canCopyChatItem`、`ciCopyBody`、`ciTextWithQuote`、`chatItemsToText`、新增 `copyItemsText`）、`.../views/chat/SelectableChatItemToolbars.kt`（复制按钮启用逻辑）、`.../views/chat/ChatView.kt`（`copyItems` 与空内容提示）、`.../views/chat/item/ChatItemView.kt`（`SpecialItemDropdownMenu`、`SpecialItemCopyAction`、通话与邀请分支）、`moko-resources/{base,zh-rCN}/strings.xml`（4 个新字符串）。
  - 文档：`product/views/chat.md`（单条 Copy 与多选 Copy 两行）、`product/rules.md`（RULE-26 第 4 条改写并新增 4a、4b）、`spec/client/chat-view.md`（多选复制小节与右键菜单 Copy 行）、`spec/impact.md`、`product/concepts.md`（PC42 源文件清单）、`plans/2026-11-17-copy-special-messages.md`。
  - 测试：扩充 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/SelectedMessagesCopyTest.kt`（新增 9 个用例：特殊条目可复制、连接事件只带时间、群事件保留成员名、混选不再整体禁用、图片无说明占位符、图片有说明保留说明、视频与语音占位符、文本消息行为不变、全部不可复制时结果为空），`./gradlew :common:desktopTest --tests "chat.simplex.app.SelectedMessagesCopyTest"` 通过。差异补丁见 `diff/0036-copy-special-messages.patch`。

- [x] 在桌面端选择换行键组合（比如用回车键发送，控制加回车换行，或者反过来，又或者把控制改成上挡之类的，总之是两个下拉菜单，分别控制发送以及换行，但是不知道放哪，可以在设置页面里开一个新的分类）
  - **已实现（基于 7.0.4）**：设置页新增桌面端专属「消息发送」分类，内含「发送消息的快捷键」与「换行的快捷键」两个下拉菜单，均提供 `Enter`、`Shift + Enter`、`Ctrl + Enter`、`Alt + Enter` 四种组合。
  - 新增枚举 `ChatEnterKeyCombination` 与偏好项 `messageSendKey`（默认 `Enter`）/ `messageNewlineKey`（默认 `Shift + Enter`），位置：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/model/SimpleXAPI.kt`。使用 `mkSafeEnumPreference` 存储，遇到不认识的旧值会安全回退到默认值，便于日后升级。
  - 两个组合始终互不相同：选择对方已占用的组合时会自动交换；含 `Cmd`/`Win` 的组合一律不匹配；未分配的修饰键组合不发送消息，而单独按 `Enter` 仍会换行，保证换行始终可用。
  - 输入框改动：`apps/multiplatform/common/src/desktopMain/kotlin/chat/simplex/common/platform/PlatformTextField.desktop.kt`；设置界面改动：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/usersettings/SettingsView.kt`。
  - 未加入 `AppSettings` 跨设备导入/导出结构（该设置与设备、输入方式相关），因此备份格式保持不变。
  - 测试：新增 `ChatEnterKeyCombinationTest`，`./gradlew :common:desktopTest` 全部通过。差异补丁见 `diff/`。
- [x] PC 端自定义数据目录和下载目录
  - **已实现（基于 7.1.4）**：设置页在桌面端「消息发送」区块之后新增「存储」区块（`DesktopStorageSection`），包含数据文件夹、下载文件夹和「保存时不再询问」三项；安卓不显示（应用私有存储）。
  - 数据文件夹的解析顺序固定为：启动参数 `--data-dir <路径>`（或 `--data-dir=<路径>`）→ 配置文件里的指针 `<配置目录>/data_dir` → 平台默认目录。指针必须放在配置目录而不是数据目录，否则把数据搬走时指针本身也会跟着丢。解析出的目录在进程内固定：数据库、附件、壁纸、核心临时目录、单实例锁都由它派生，所以改完只能重启，界面在每次更改或重置后都会明确提示重启，而不是假装已生效。
  - 切换时先做校验，四种情况直接拒绝并说明原因：与当前目录相同、位于当前数据目录内部、是当前数据目录的上级、目标目录非空。随后弹窗让用户选「复制数据」或「使用空文件夹」；复制保留原目录不动，跳过 `simplex.started` 单实例锁与 `simplex.show` 信号文件（它们只描述当前这次运行），并且**只有在复制成功后才写入指针**，所以复制中途失败时下次启动仍会回到原目录。迁移完成后不删除旧目录，作为反悔的兜底。
  - 若目录来自 `--data-dir`，该参数每次启动都会覆盖指针，因此界面会直接说明「参数优先」，而不是写入一个下次启动会被忽略的设置。链接参数解析也同步剥离了 `--data-dir`，避免它的值被当成第二个参数导致启动链接丢失。
  - 下载文件夹（偏好键 `"DesktopDownloadDir"`）是保存对话框的默认打开位置；留空时保持系统对话框上次的位置。配置的目录若已不存在（例如挂载卷被卸载），会回退到平台默认的 `~/Downloads`，而不是每次保存都失败。「保存时不再询问」（偏好键 `"DesktopSaveWithoutAsking"`，默认关闭）只有在已设置下载文件夹时才生效，避免默认目录被静默改变；静默保存时同名文件（包括同名文件夹）会自动加数字后缀，**永不覆盖**。
  - 静默保存只作用于聊天附件：`FileChooserLauncher.attachmentSave` 由 `rememberSaveFileLauncher` 置位，数据库备份与主题导出仍保留确认对话框。
  - 两个偏好都没有加入 `AppSettings`（都是与具体机器相关的路径），备份格式不变。
  - 改动文件：新增 `apps/multiplatform/common/src/desktopMain/kotlin/chat/simplex/common/platform/DataDir.kt`（参数解析、指针读写、目录解析、迁移校验与复制）、`.../platform/DownloadDir.kt`（下载目录解析与防覆盖命名）、`.../views/usersettings/DesktopStorageSection.kt`（存储区块）、`.../views/usersettings/DataDirActions.kt`（校验、迁移确认、写指针、重启提示）。
  - 修改文件：`.../platform/Files.desktop.kt`（`dataDir` 改用解析结果、`attachmentSave`、对话框初始目录、静默保存）、`.../platform/Files.kt` 与 `.../platform/Files.android.kt`（新增 `attachmentSave`）、`.../views/chat/item/CIFileView.kt`（标记附件保存）、`.../DesktopApp.kt`（`DialogParams.initialDir`）、`.../views/helpers/DefaultDialog.desktop.kt`（两个分支都支持初始目录）、`.../model/SimpleXAPI.kt`（`downloadDir`、`saveWithoutAsking`）、`.../AppLinks.kt`、`apps/multiplatform/desktop/src/jvmMain/kotlin/chat/simplex/desktop/Main.kt`（在任何 `dataDir` 读取前设置 `desktopLaunchArgs`）、`.../views/usersettings/SettingsView.kt` 与 `SettingsView.android.kt`（`DesktopStorageSection` 的 expect/actual）、`moko-resources/{base,zh-rCN}/strings.xml`。
  - 文档：`spec/services/files.md`（新增 Data folder resolution 与 Download folder 小节，`dataDir` 行改写）、`spec/state.md`（新增 Desktop Storage 偏好小节）、`product/views/settings.md`（新增 Storage Section 与平台差异行）、`product/rules.md`（RULE-32）、`product/concepts.md`（PC48）、`product/README.md`、`spec/impact.md`（PC48 与新增源文件行）、`spec/README.md`（概念数量）、`plans/2026-11-17-desktop-data-and-download-folders.md`。
  - 测试：新增 `apps/multiplatform/common/src/desktopTest/kotlin/chat/simplex/app/DataDirTest.kt`（12 个用例：两种参数写法与缺值、最后一个参数生效且不误读、链接参数剥离、参数/指针/默认的优先级、指针等于默认、空白或缺失指针、指针往返与重置无残留临时文件、四种拒绝原因、复制时不带单实例锁、静默保存的同名/同名文件夹/空名处理）；`./gradlew :common:desktopTest` 全套通过（48 个测试类、450 个用例、0 失败），`:common:compileKotlinDesktop` 与 `:common:compileDebugKotlinAndroid` 均通过。差异补丁见 `diff/0034-desktop-data-and-download-folders.patch`。

- [x] 一键更改群中所有人的接收地址（其实就是重建所有连接，基本上相当于重新进群）
  - **已实现（基于 7.0.4）**：群资料页成员列表下方新增「更改所有成员的接收地址」一行（仅普通群显示，频道/中继群不显示），点击后先弹确认框。
  - 确认后对每一个拥有活动连接的成员依次调用既有的 `apiSwitchGroupMember`，并把返回的连接状态通过 `updateGroupMemberConnectionStats` 写回模型（主、副聊天上下文都会更新），行为与成员详情页里单个成员的「更改接收地址」完全一致。
  - 没有活动连接的成员会被跳过：核心端对这类成员会返回 `CEGroupMemberNotActive`；没有任何成员连接时该行不显示。单个成员失败只弹一次 `error_changing_address` 提示，不会中断其余成员。
  - 改动位置：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/chat/group/GroupChatInfoView.kt`（新增回调与按钮行）、`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/chat/ChatInfoView.kt`（`SwitchAllMembersAddressButton`、`showSwitchAllMembersAddressAlert`）。
  - 不修改核心（Haskell）与网络协议，纯粹复用已有的单连接切换命令，便于日后跟随官方版本升级。
  - 测试：`./gradlew :common:desktopTest` 通过（该改动为 UI + 既有 FFI 调用序列，无独立可测纯函数）。差异补丁见 `diff/`。
- [ ] 手动指定接收地址（更改接受地址的时候添加一个手动选择的按钮，然后列出当前所有服务器，全部变成复选框的形式，还要有全选和反选按钮）
  - **需核心改动，暂缓（基于 7.0.4）**：已核实无法只改客户端。simplexmq（`cabal.project` 中固定版本 `efaad8e7`）的 `switchConnectionAsync :: AgentClient -> ACorrId -> ConnId -> AE ConnectionStats` 第二个参数只是命令关联 ID，不是服务器地址；目标服务器由 `switchDuplexConnection` 内部调用 `getNextSMPServer c userId (当前连接用到的服务器)` 自动挑选，没有外部指定入口。chat 层的 `APISwitchContact`/`APISwitchGroupMember`（含官方 stable 最新版）也都不带服务器参数，说明官方尚未实现该功能。
  - 要让「复选框选择服务器」真正生效，必须同时修改 simplexmq 与 simplex-chat 两个 Haskell 包；而 simplexmq 是外部 pin 住的 `source-repository-package`，本机也没有 cabal/stack/ghcup（只有 `/usr/bin/ghc`），核心无法编译与测试，故本轮暂缓，先做其余条目。
  - 日后有核心构建环境时的实现路径：simplexmq 支持指定目标服务器（扩展 `switchConnectionAsync`/`switchDuplexConnection`）→ chat 层扩展或新增切换命令并在 `Commands.hs` 解析新 JSON 参数 → 客户端在「更改接收地址」流程中加入复选框服务器列表（含全选/反选）。
- [x] 批量添加服务器（在 设置→高级设置→网络和服务器→你的服务器→添加服务器→手动输入服务器 里面允许一次添加多台服务器，使用换行分隔，这一次添加的所有服务器都统一使用下方的设置）
  - **已实现（基于 7.0.4）**：「添加服务器 → 手动输入服务器」的地址输入框现在支持多行：每行一个地址，一次即可添加多台服务器；空行会被忽略，重复地址只添加一次，每行首尾空白会去掉。
  - 本次添加的所有服务器共用同一份设置（「用于新连接」开关、角色等），逐行解析出各自所属的服务器运营商后再分别写入服务器列表，因此同一批可以混入不同运营商的地址。
  - 校验按行独立进行：只要有一行非法就会显示警告图标，但不会阻止其余合法地址被添加；非法地址会在提示框里逐条列出。多行输入时「测试服务器」不可用（结果有歧义），二维码也只在恰好一个合法地址时显示。
  - 编辑已有服务器时行为不变（`allowMultipleAddresses` 默认 `false`），避免影响既有流程。
  - 改动位置：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/usersettings/networkAndServers/NewServerView.kt`（新增 `serverAddresses`，重写 `addServer` 支持批量）、`.../networkAndServers/ProtocolServerView.kt`（`CustomServer` 新增 `allowMultipleAddresses` 参数）、`apps/multiplatform/common/src/commonMain/moko-resources/{base,zh-rCN}/strings.xml`（新增提示文案 `smp_servers_new_server_multiple_hint`）。
  - 不修改核心（Haskell）与网络协议，仅把多行地址在客户端展开成多条既有的 `UserServer` 记录，便于日后跟随官方版本升级。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/BatchServersTest.kt`（6 个用例，覆盖单地址、多地址、`\r\n`/`\r` 换行、空行与空白、去重顺序、空输入），`./gradlew :common:desktopTest` 全部通过。差异补丁见 `diff/`。
- [x] 服务器分组和备注（对手动添加的服务器允许手动分组和添加备注，不然现在全是地址根本不可读）
  - **已实现（基于 7.0.4）**：「添加服务器 → 手动输入服务器」与「编辑已有服务器」两个界面都新增了「分组与备注」一栏：分组名可选，备注可选，填写后服务器列表按分组显示（无分组的排在最前，保持原有顺序，之后按分组首次出现的顺序依次显示分组标题），备注作为第二行小字显示在地址下方。
  - 分组/备注只保存在客户端偏好里（`AppPreferences.serverMetadata`，`Map<String, ServerMeta>`，以服务器地址字符串为键），**不会**写进 `UserServer`：因为 `UserServer` 会被序列化成核心命令 `/_servers` 并从句柄端读回，任何客户端专属字段都会在下一次往返时丢失。因此不动核心（Haskell）与网络协议，便于日后跟随官方版本升级。
  - 编辑服务器地址时分组/备注会跟着迁移到新地址（旧键会被删除）；分组与备注都清空时对应记录会被删除，不留空条目。
  - 批量添加服务器时，本次成功添加的每个地址都会写入同一份分组/备注（非法地址会被跳过）。
  - 改动位置：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/model/SimpleXAPI.kt`（新增 `ServerMeta`、`SHARED_PREFS_SERVER_METADATA`、`serverMetadata`）、`.../views/usersettings/networkAndServers/ProtocolServersView.kt`（`ServersSection`、`serverGroup`、`updatedServerMetadata`、`saveServerMetadata`）、`.../networkAndServers/ProtocolServerView.kt`（`ServerGroupAndNoteSection`）、`.../networkAndServers/NewServerView.kt`、`apps/multiplatform/common/src/commonMain/moko-resources/{base,zh-rCN}/strings.xml`。
  - 与条目 1 一致，未加入 `AppSettings` 跨设备导入/导出结构，备份格式保持不变（代价是分组/备注不会随设备迁移一起带走，日后如需可再补上，新增可空字段是向后兼容的）。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/ServerMetadataTest.kt`（8 个用例，覆盖新增/更新/清空删除/改地址迁移/保留其他条目/分组名归一化），`./gradlew :common:desktopTest` 全部通过。差异补丁见 `diff/`。
- [x] 查看和复制头像（点击群和其他用户头像的时候）
  - 已实现（基于 7.0.4）：点击头像打开全屏查看弹窗（`ProfileImageViewer`，`ModalManager.fullscreen`），窗口内提供「复制图片」按钮；没有自定义头像（只有默认图标）时点击无任何反应。
  - 可点击位置：联系人详情页头部头像、群详情页头部头像、群详情页成员列表中的头像、群成员详情页头部头像。聊天列表、选人列表、欢迎页等处的头像保持原样（那些行本身已有自己的点击行为）。
  - 新增平台剪贴板接口 `expect fun copyImageToClipboard(image: ImageBitmap): Boolean`（`common/.../platform/Images.kt`）：桌面端用 AWT `Transferable`（只支持 `DataFlavor.imageFlavor`），Android 端把 PNG 写到应用文件目录的 `clipboard_image.png` 并通过 `FileProvider` 内容 URI 写入系统剪贴板（每次覆盖同一文件，剪贴板始终指向存在的文件）。
  - 新增字符串 `copy_image`、`image_copied`、`image_copy_failed`（base + zh-rCN）。
  - 与条目 1、5 一致，未改动 `AppSettings` 跨设备导入/导出结构，也未改核心（纯客户端功能）。
  - 测试：新增 `apps/multiplatform/common/src/desktopTest/kotlin/chat/simplex/app/ImageClipboardTest.kt`（4 个用例，覆盖 imageFlavor 支持、其他 flavor 不支持、取回同一张图、不支持 flavor 抛 `UnsupportedFlavorException`；因单元测试 JVM 不加载 Skia 原生库，测试直接覆盖 `bufferedImageToTransferable` 而非 `ImageBitmap` 转换），`./gradlew :common:desktopTest` 全部通过。差异补丁见 `diff/`。
- [x] 群成员连接率和百分比显示（在群成员列表标题处，就像主页上方标题一样）
  - 已实现（基于 7.0.4）：群详情页成员列表的分组标题右侧新增连接率指示：`已连接/总数 (百分比%)` 文字 + 一个会变色的圆点（全部连接为绿色 `ic_circle_filled`，部分连接为黄色 `ic_pending_filled`，无人连接为灰色 `ic_error_filled`），样式参照主页标题的订阅状态指示。
  - 「已连接」只统计 `GroupMember.ready`（即 `activeConn?.connStatus == ConnStatus.Ready`）的成员；仅 prepared/SndReady/失败的连接不算已连接。新增 `groupMembersConnection(members, currentMembership)` 计算分子分母，自己的成员身份同时计入分子与分母，因此与同一标题里的「N 位成员」保持一致，全部连接时显示 `N/N (100%)`。
  - 百分比用 `floor` 取整（与主页订阅指示一致），因此只有真正全部连接时才会出现 100%。
  - 只在非中继（`!groupInfo.useRelays`）且未处于 `nextConnectPrepared` 的群成员区显示，与原有成员区显示条件一致；成员搜索框不会影响该比率（用全量成员计算）。
  - 改动位置：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/chat/group/GroupChatInfoView.kt`（新增 `GroupMembersConnectionRate`、`groupMembersConnection`、`groupMembersConnectionRate`、`GroupMembersConnectionStatus`，标题改用 `SectionViewWithButton`）、`.../views/helpers/Section.kt`（`SectionViewWithButton` 新增可选的 `cardShape` 参数并把标题行改为垂直居中，默认值保证其他调用点行为不变）。
  - 与条目 1、5、6 一致，未改动 `AppSettings` 跨设备导入/导出结构，也未改核心（纯客户端显示）。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/GroupMembersConnectionRateTest.kt`（8 个用例，覆盖全部连接/部分连接/无人连接、SndReady 不计入、空群只算自己、总数与上界），`./gradlew :common:desktopTest` 全部通过。差异补丁见 `diff/`。
- [x] 收起群成员列表（不然在大群里拉到最下面要很长时间）
  - 已实现（基于 7.0.4）：群详情页成员列表标题行右侧新增折叠箭头（展开时 `ic_chevron_up`，收起时 `ic_chevron_down`），点击即可收起/展开成员列表。
  - 收起后会隐藏该区块里的「添加成员」按钮、成员搜索框、自己的那一行以及下方所有成员行，只保留「N 位成员 + 连接率」这行标题，因此在成员很多的群里可以快速滑到页面下方的群设置、清空聊天、删除群组、退出群组等操作。
  - 折叠状态按群保存、仅在弹窗打开期间有效（`rememberSaveable(groupInfo.id)`）：浏览某位成员详情再返回不会丢失，关闭弹窗后重置；不写入偏好设置，也未加入 `AppSettings` 跨设备导入/导出结构。收起不会清空成员搜索词或已勾选的成员，展开后恢复原状。
  - 可见性判断抽成语义化的纯函数 `groupMembersSectionVisible(nextConnectPrepared, useRelays)` 与 `groupMembersRowsVisible(nextConnectPrepared, useRelays, collapsed)`，成员区原有的显示条件（非中继群、且不在 `nextConnectPrepared` 状态）保持不变。
  - 改动位置：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/chat/group/GroupChatInfoView.kt`、`apps/multiplatform/common/src/commonMain/moko-resources/{base,zh-rCN}/strings.xml`（新增 `collapse_verb`，复用已有的 `expand_verb`）。
  - 测试：`apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/GroupMembersConnectionRateTest.kt` 扩充至 10 个用例（新增成员区与成员行可见性判定），`./gradlew :common:desktopTest` 全部通过。差异补丁见 `diff/`。
- [ ] 删除已保存的消息（长按一条消息点开信息的时候，允许在历史记录那里对任何历史记录进行仅客户端侧的删除）
  - **暂缓（基于 7.0.4，经确认后跳过）**：已核实这条需求有两种理解，且成本差别很大，与用户确认后决定先跳过、继续其余条目。
  - 理解一（删除「历史记录」标签页里列出的单个编辑版本）：核心（Haskell）的 `chat_item_versions` 表只有整条消息级的删除（`deleteChatItemVersions_`/`deleteMemberCIs` 按 `chat_item_id` 全删），`APIDeleteChatItem` 也只接受 `chatItemIds`，没有任何按单个版本删除的命令。要实现必须在核心新增命令，本机没有 cabal/stack/ghcup，核心无法编译与测试，因此和条目 3 一样只能暂缓。
  - 理解二（在信息弹窗里删除整条消息、仅本机）：客户端已经具备该能力（长按菜单的「DeleteItemAction」→「仅为我删除」走 `CIDeleteMode.cidmInternal`，频道/群管理员走 `cidmHistory`），信息弹窗内没有必须补的缺口，单独加一个按钮收益有限。
  - 日后如有核心构建环境且确认要做理解一，实现路径：核心新增「按 `chat_item_version_id` 删除单条版本」的命令（`Controller.hs` 的 API 命令 + `Store/Messages.hs` 删除函数 + `Library/Commands.hs` 处理）→ 客户端在 `ChatItemInfoView.ItemVersionView` 的下拉菜单里加「仅本机删除该版本」（必要时刷新 `apiGetChatItemInfo`）。
- [x] 成员头像旁边的网络状态图标（其实就是把用户 页面→服务器→网络状态 右边的那个会变色的点，也复制到私聊标题、主页用户名左侧以及群用户列表的用户名左边）
  - 已实现（基于 7.0.4）：把联系人详情页「服务器」区里「网络状态」那一行的圆点抽成公共组件 `SubscriptionStatusDot`（`views/helpers/SubscriptionStatusDot.kt`），并在三处复用：私聊标题、主页（聊天列表）每行的联系人名字左侧、群成员列表每个成员的名字左侧。图标与颜色和信息页完全一致（`Active` 绿色 `ic_circle_filled`、`Pending` `ic_pending_filled`、`Removed`/`NoSub` `ic_error_filled`，后两者用主题 secondary 色）。
  - 状态来源：7.0.4 客户端原本只跟踪「当前打开的聊天」的订阅状态（`chatSubStatus`/`chatAgentConnId`），核心在 `CEvtSubscriptionStatus` 里带出的其它连接状态（`connections` 是 agent 连接 id 列表）被丢弃；现在 `ChatModel.connectionSubStatuses`（agent 连接 id → `SubscriptionStatus`）记录每条连接的状态，取值优先级为「实时事件 → 该连接最近一次拉取的 `ConnectionStats.subStatus`」，由纯函数 `connectionSubStatus(conn, liveStatuses)` 封装。这样聊天列表和成员列表里的连接也有状态可显示（`connectionStats` 只在打开信息页/同步等操作时才拉取）。
  - 私聊标题的兜底：只有当连接的 `agentConnId` 等于当前打开聊天的 `chatAgentConnId` 时才回退到 `chatSubStatus`（`chatSubStatus` 在关闭聊天时不会重置，否则会显示过期状态）。原来的 `SubStatusView`/`SubProgressView`（Active 不显示、Pending 显示转圈、失败显示错误图标）已删除，改由统一的圆点显示，因此连接正常时标题也会显示绿点。
  - 「主页用户名左侧」按主页聊天列表里每行的联系人名字处理（主页顶部只有头像和「聊天」标题，没有用户名）；群/频道行不显示圆点（没有单一连接），群成员的圆点在成员列表里。
  - 没有状态时圆点不渲染任何内容（`SubscriptionStatusDot(null)` 直接返回），不占位、不影响行高；成员行额外要求 `activeConn != null`，联系人要求 `ready && active`（与信息页一致）。
  - 与条目 1、5、6、8 一致：未改动 `AppSettings` 跨设备导入/导出结构，未改核心（纯客户端显示），未新增字符串（复用已有的 `icon_descr_server_status_connected`/`icon_descr_server_status_disconnected`/`icon_descr_server_status_error`）。
  - 改动位置：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/helpers/SubscriptionStatusDot.kt`（新增）、`.../model/ChatModel.kt`（`connectionSubStatuses`、`connectionSubStatus`）、`.../model/SimpleXAPI.kt`（`CR.SubscriptionStatusEvt` 处理）、`.../views/chat/ChatView.kt`、`.../views/chatlist/ChatPreviewView.kt`、`.../views/chat/group/GroupChatInfoView.kt`、`.../views/chat/ChatInfoView.kt`（`SubStatusRow` 改用公共组件，删除私有 `ServerImage`）。
  - 文档：`product/concepts.md`（PC38）、`product/rules.md`（RULE-22）、`product/README.md`、`product/views/{chat-list,chat,contact-info,group-info}.md`、`spec/impact.md`（新增 PC38 行与 `SubscriptionStatusDot.kt` 行，并补齐缺失的 PC34–PC37 图例）、`spec/state.md`、`spec/client/{chat-list,chat-view}.md`。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/ConnectionSubStatusTest.kt`（7 个用例，覆盖无连接、无状态、实时事件优先、回退到 `connectionStats`、忽略其它连接的状态、`Removed`、`NoSub`），`./gradlew :common:desktopTest` 全部通过。差异补丁见 `diff/`。
- [ ] 反撤回（拒绝任何来自服务端的删除信息请求，比如管理员删除，也忽略限时消息超时自动删除，要能允许对每一个私聊/群设置）
  - **暂缓（基于 7.0.4，经确认后跳过）**：已核实 7.0.4 核心（Haskell）的三种删除机制，纯客户端无法做到「拒绝删除 + 保留内容 + 忽略限时超时」，与用户确认后决定先跳过、其余条目照旧。
  - 私聊/群的「对所有人删除」：核心收到对端的 `XMsgDel` 后走 `Subscriber.hs:2053 messageDelete`（私聊）与 `Subscriber.hs:2333 groupMessageDelete`（群）。删还是留由**接收端自己**已有的功能开关决定：`featureAllowed SCFFullDelete`/`SGFFullDelete` 为真时执行 `Internal.hs:467 deleteDirectCIs`/`:479 deleteGroupCIs`（`DELETE FROM chat_items` 并顺带删 `chat_item_messages`、`chat_item_versions`，内容不可恢复）；为假时执行 `Internal.hs:562 markDirectCIsDeleted`/`:574 markGroupCIsDeleted`，即 `Store/Messages.hs:2645 markDirectChatItemDeleted` 只更新 `item_deleted`/`item_deleted_ts`/`updated_at`，**内容列仍然保留**。私聊还有 78 小时的窗口限制（`Subscriber.hs:2073 rcvItemDeletable`）。
  - 群管理员删除本来就是「标记」而非真删（`Subscriber.hs:2220 markGroupCIsDeleted … (Just moderator)`），内容同样保留。
  - 客户端目前不管内容是否还在，都只渲染通用占位文本：`MarkedDeletedItemView.kt` 的 `markedDeletedText` 只返回 `marked_deleted_description`、`moderated_item_description` 等固定文案，从不显示仍留在 `ci.content` 里的原文。
  - 限时消息超时删除是**真删**：`Internal.hs:1647 deleteTimedItem` 在到期后调用 `deleteDirectCIs`/`deleteGroupCIs`，内容被销毁，客户端无法恢复。能否安排删除定时器在收到消息那一刻就已决定：只有该聊天开着「限时消息」偏好时，`Messages.hs:586 contactTimedTTL`/`:594 groupTimedTTL` 才会让收到的消息带上 `timed_delete_at`（`Messages.hs:605 rcvCITimed_`）。
  - 因此忠实实现需要在核心新增一个**独立的**每私聊/群偏好（当前两种删除都复用互相协商的 `SCFFullDelete`/`SGFFullDelete` 与 `SCFTimedMessages`/`SGFTimedMessages`，把它们当反撤回开关会同时改变对端看到的能力），并让 `messageDelete`/`groupMessageDelete`/`deleteTimedItem` 在该偏好下跳过删除或改为标记。本机没有 cabal/stack/ghcup，核心无法编译与测试，只能提交未经编译验证的补丁，日后适配官方新版也更麻烦，所以按 TODO 头部的约定询问后跳过。
  - 纯客户端的近似做法及其代价（未采用）：借用既有开关——关掉该聊天的「完整删除」使对端撤回只标记、关掉「限时消息」使收到的消息不再安排删除定时器，再让客户端显示标记删除项保留的原文。代价是本端也失去「对所有人删除」的能力，且对端会看到本端不支持这两个功能，与需求语义不完全一致。
  - 日后如有核心构建环境且确认要做，实现路径：`Types/Preferences.hs` 新增 `SCFKeepDeleted`/`SGFKeepDeleted`（补进 `allChatFeatures`/`allGroupFeatures`、`chatPrefSel`/`groupPrefSel`、`allChatPrefs`/`allGroupPrefs` 的映射与序列化）→ `Store/SQLite/Migrations` 加迁移、`Store/Shared.hs` 读写偏好列 → `Subscriber.hs` 的 `messageDelete`/`groupMessageDelete`/管理员删除分支与 `Internal.hs:1647 deleteTimedItem` 在该偏好下跳过删除或改为标记 → 复用既有 `APIUpdateChatItem`/群偏好命令下发 → 客户端在 `ContactPreferences.kt`/`GroupPreferences.kt` 加开关，并让 `MarkedDeletedItemView` 显示保留的原文。
- [x] 导入和导出自定义服务器（导出为 JSON 文件；导出时提示小心服务器验证密钥和地址泄漏；导入时提示仅应导入受信任的服务器）
  - 入口：在「你的服务器」页面（`NetworkAndServersLayout`，SOCKS 代理脚注与「保存服务器」之间）新增「导入和导出服务器」区块 `ServersImportExportSection`，导出、导入各一行；导出前弹确认框提示「文件包含你自定义服务器的地址和验证密钥，请妥善保管」（地址串里带 key hash 与 basic-auth 密码），导入前弹确认框提示「请仅导入你信任的服务器」（导入的服务器可以看到连接元数据）。
  - 导出：只导出非预设（`preset = false`）、未删除、地址非空的服务器，SMP 与 XFTP 分开；每条保留 `enabled`/`tested`/角色覆盖（`ServerRolesOverride`）/所属 `OperatorTag`，以及客户端侧 `serverMetadata` 里的分组与备注。文件为 `kotlinx.serialization` 生成的 JSON（`version = 1`，prettyPrint、写出默认值、忽略未知字段），保存对话框默认文件名 `simplex-servers.json`。
  - 导入：文件解析失败弹「导入服务器出错」；成功则按协议分别校验每个地址（用核心的 `parseServerAddress`），与所在列表协议不一致、无法解析或无效的计入 `invalid`，已存在于同协议的计入 `duplicates`，**从不替换现有列表**。有效的服务器追加到 `OperatorTag` 相同的分组；文件里没带标签或找不到该分组时落到「无 operator」分组，必要时新建。确认框会先列出「将添加 N 个 / 已存在跳过 N 个 / 无效跳过 N 个」，确认后写回 `serverMetadata` 并复用既有 `saveServers`（`setUserServers` + 刷新 `currUserServers`/`userServers`），与手动添加服务器走同一条保存与校验路径。
  - 结构与可测性：纯逻辑单独放在 `ServersBackup.kt`；因为 `chatParseServer` 是 JNI 调用、桌面单测无法加载，地址解析器以参数注入（默认 `ServerAddress.parseServerAddress`），导出过滤、JSON 编解码、合并去重与元数据合并都可单测。UI 必须放在 `NetworkAndServers.kt` 内，因为 `saveServers` 是文件私有。
  - 不改动 `AppSettings`/核心：没有新增或改动 `/_servers`（`UserServer` 仍会被核心原样回读），备份 JSON 只是客户端本地文件；与条目 1、4、5、6、8、10 的约定一致。导入的服务器一律 `preset = false`、`deleted = false`、无 `remoteHostId`/`serverId`。
  - 改动位置：新增 `apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/usersettings/networkAndServers/ServersBackup.kt`（`ServersBackup`、`ServersBackupItem`、`serversBackupOf`、`exportServersBackup`、`parseServersBackup`、`mergeServersBackup`、`importedServerMetadata`）；`.../networkAndServers/NetworkAndServers.kt`（`ServersImportExportSection`、`serversImportSummary` 及调用点）；`common/src/commonMain/moko-resources/base/strings.xml` 与 `MR/zh-rCN/strings.xml`（各 13 条新字符串）。
  - 文档：`product/concepts.md`（PC39）、`product/rules.md`（RULE-23）、`product/README.md`、`product/views/settings.md`（新增「Import and Export」小节）、`spec/impact.md`、`spec/api.md`（§2.11 服务器备份 JSON 格式）、`spec/state.md`。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/ServersBackupTest.kt`（17 个用例：导出过滤预设/已删除/空地址、保留设置与分组备注、XFTP 导出、JSON 往返与非法输入、合并到同名 operator 分组、无标签回退、新建无 operator 分组、去重、已删除地址视为不存在、无效与协议不匹配、保留导入设置、同组追加 SMP+XFTP、元数据写回与清理陈旧项），`./gradlew :common:desktopTest` 全部通过（17/17）。差异补丁见 `diff/`。
- [x] 在主页聊天列表的群名称左侧显示群成员连接率圆点（把「群成员连接率和百分比显示」里的那个会变色点也放到主页群名左边，样式同条目 10 的网络状态图标；主页列表本身没有成员数据，需要后台预取每个群的成员列表）
  - 已实现（基于 7.0.4）：主页聊天列表里，普通群聊的名称左侧新增成员连接率圆点——全部成员已连接为绿色 `ic_circle_filled`，部分连接为黄色 `ic_pending_filled`，无人连接为灰色 `ic_error_filled`。它与群详情页成员列表标题用的是同一个组件 `GroupMembersConnectionRateDot` 和同一套计算 `groupMembersConnection`/`groupMembersConnectionRate`，两处不会出现不一致。
  - 主页列表本身没有成员数据，因此在 `ChatListView` 里按会话后台预取：每个普通群只调用一次 `apiListMembers`（已请求的群记录在 `ChatModel.groupRateRequested`），跳过频道/中继群（`useRelays`）和自己已不在群里的群，结果写入会话级缓存 `ChatModel.groupMembersForRate`。预取在后台线程串行进行，不显示任何进度；请求失败（例如群恰好被删除）会被捕获并静默忽略，只是不显示该群的圆点。
  - 成员变化由 `CR.GroupMemberUpdated` 驱动 `ChatModel.updateGroupMembersForRate` 更新缓存：活跃成员替换或追加、失效成员移除、未缓存的群忽略，因此连接率会随后台事件刷新，无需重新打开聊天。
  - 圆点只在成员列表已知时显示（不会为了"占位"而显示未知状态），中继群和 `nextConnectPrepared` 状态的群不显示（与群详情页 `groupMembersSectionVisible` 的判断一致），无圆点时不留空隙、不影响行高。
  - 改动位置：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/chatlist/ChatPreviewView.kt`（群名左侧圆点）、`.../views/chatlist/ChatListView.kt`（后台预取）、`.../views/chat/group/GroupChatInfoView.kt`（抽出公共组件 `GroupMembersConnectionRateDot`）、`.../model/ChatModel.kt`（`groupMembersForRate`、`groupRateRequested`、`updateGroupMembersForRate`、`groupChatsForConnectionRate`）、`.../model/SimpleXAPI.kt`（`CR.GroupMemberUpdated` 刷新缓存）。
  - 与条目 1、5、6、8、10 一致：不修改核心（Haskell）与网络协议，不修改 `AppSettings` 跨设备导入/导出结构，未新增字符串（复用已有的 `ic_circle_filled`/`ic_pending_filled`/`ic_error_filled`），缓存只在本次会话内存中存在、不写入磁盘。
  - 文档：`product/concepts.md`（PC40）、`product/rules.md`（RULE-24）、`product/README.md`、`product/views/chat-list.md`、`product/views/group-info.md`、`spec/impact.md`、`spec/state.md`、`spec/client/chat-list.md`。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/GroupConnectionRateCacheTest.kt`（10 个用例：普通群/频道/未激活成员/已请求/非群聊的预取筛选，以及成员更新时的替换、追加活跃成员、移除失效成员、忽略未缓存群、不追加失效的新成员），`./gradlew :common:desktopTest` 全部通过（10/10，全部 17 个测试类无失败）。差异补丁见 `diff/`。

- [x] 在设置里添加一个开关允许将收藏视为置顶（开启后已收藏的联系人或群会永远显示在主页对话列表的最上方）
  - 已实现（基于 7.0.4）：新增客户端布尔偏好 `AppPreferences.favoritesAsPinned`（默认关闭，键名 `FavoritesAsPinned`），设置页新增「对话列表」（`settings_chat_list`）分区，其中的开关「将收藏视为置顶」（`favorites_as_pinned`）带一行说明文字。开启后主页对话列表把已收藏的联系人和群整体移到最上方。
  - 排序实现是纯显示层的：`ChatModel.kt` 新增 `isFavoriteChat(chat)`（即 `chat.chatInfo.chatSettings?.favorite == true`，与收藏筛选和星标图标用同一个字段）和 `favoritesPinnedFirst(chats, favoritesAsPinned)`（用 `partition` 稳定分组，收藏在前、其余在后，两组内部原有顺序不变）；`ChatListView` 在 `filteredChats(...)` 之后调用它，偏好关闭时原样返回。`ChatModel.chats` 的顺序、内核数据和数据库都没有被改动，关掉开关立即恢复原顺序。
  - 只影响主页对话列表：复用 `filteredChats` 的其他界面（例如分享列表）不会被重排；搜索/筛选结果同样适用这条规则（收藏永远在上方），这一点也已写进文档。
  - 不修改核心（Haskell）与网络协议，不修改 `AppSettings` 跨设备导入/导出结构（新的偏好只是本机设置），未改任何既有字符串。
  - 改动文件：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/model/SimpleXAPI.kt`（`favoritesAsPinned` + `SHARED_PREFS_FAVORITES_AS_PINNED`）、`.../model/ChatModel.kt`（`isFavoriteChat`、`favoritesPinnedFirst`）、`.../views/chatlist/ChatListView.kt`（应用排序）、`.../views/usersettings/SettingsView.kt`（「对话列表」分区与开关）、`common/src/commonMain/moko-resources/base/strings.xml` 与 `MR/zh-rCN/strings.xml`（新增 3 条字符串）。
  - 文档：`product/rules.md`（RULE-25）、`product/concepts.md`（PC41）、`product/README.md`、`product/views/chat-list.md`（Chat List Order）、`product/views/settings.md`（Chat List Section）、`spec/client/chat-list.md`（Chat List Order）、`spec/state.md`（`favoritesAsPinned`）、`spec/impact.md`、`plans/2026-10-22-favorites-pinned-first.md`。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/FavoritesPinnedFirstTest.kt`（8 个用例：关闭时顺序不变、收藏移到最上方、两组内部顺序保持、没有收藏/全是收藏时不变、空列表、无聊天设置的对话不算收藏、联系人与群都被识别），`./gradlew :common:desktopTest` 全部通过（8/8，全部 19 个测试类共 115 个用例无失败），`:common:compileDebugKotlinAndroid` 也通过。差异补丁见 `diff/`。

- [x] 添加选中消息后批量复制到剪贴板的功能（包含发送者名称（如果有备注先用备注）、发送时间（不是收到时间）和正文内容（最新版本））
  - 已实现（基于 7.0.4）：多选工具栏（删除/举报/转发那一行）最右侧新增「复制选中消息」按钮，一键把选中的消息复制为一整段文本，说明文字为内容描述（`copy_selected_messages`），使用现有的 `ic_content_copy` 图标，无可复制内容时置灰。每条消息的格式为 `发送者, 发送时间` 换行 `正文`，消息之间用一个空行分隔，顺序与聊天中的对话顺序一致，最旧的消息在最前面（`ChatModel.chatItems` 本身就是最旧在前，界面只是用 `reverseLayout` 反向渲染；复制时由 `selectedChatItemsInOrder` 原样保留这个顺序，不做反转）。
  - 三处要求的取值：① 发送者名称为收件消息的发送者——群聊取群成员、私聊取联系人，并按 `localAlias.ifEmpty { displayName }` 优先使用「备注」（`ciSenderName`）；自己发送的消息与本地笔记没有发送者名称，只复制时间，与聊天里的显示一致。② 时间用 `meta.itemTs`（发送时间）经现有的 `getTimestampText` 格式化，绝不使用 `meta.createdAt`（收到时间），也不需要新增时间格式字符串。③ 正文用 `ChatItem.content.text`，即内核在每次编辑后替换成的最新版本；历史版本只存在 `ChatItemInfo.itemVersions` 里，需要额外请求，因此批量复制不拉取它、不产生网络往返。
  - 边界：只复制可复制的项（`canCopyChatItem` 排除墓碑/实时的语音占位（`isLiveDummy`）与举报内容），已删除项会被跳过，不会产生空段落；文件与语音按 `ChatItem.text` 复制成文件名或「语音消息（时长）」的描述，而不是像单选复制那样在桌面端先下载再复制路径（批量下载不可行）；复制上限 200 条（与删除一致），避免超大选择卡住界面或撑爆剪贴板。
  - 改动文件：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/model/ChatModel.kt`（新增纯函数 `ciSenderName`、`canCopyChatItem`、`chatItemToText`、`chatItemsToText`、`selectedChatItemsInOrder`，时间格式化由调用方注入以便测试）、`.../views/chat/SelectableChatItemToolbars.kt`（复制按钮 + `recheckItems` 里的可用性计算）、`.../views/chat/ChatView.kt`（两处工具栏调用点的 `copyItems` 回调；举报内容那一处传空实现）、`common/src/commonMain/moko-resources/base/strings.xml` 与 `MR/zh-rCN/strings.xml`（新增 1 条字符串）。
  - 与条目 1、5、6、8、10、13、14 一致：不修改核心（Haskell）与网络协议，不修改 `AppSettings` 跨设备导入/导出结构，不新增偏好或持久化状态，纯客户端拼接文本。
  - 文档：`product/rules.md`（RULE-26）、`product/concepts.md`（PC42）、`product/README.md`、`product/views/chat.md`（多选工具栏与右键菜单表格）、`spec/client/chat-view.md`（§3 消息列表与源文件表）、`spec/impact.md`、`plans/2026-10-28-copy-selected-messages.md`。
  - 修复记录：初次提交（`19a6203e2`）里复制顺序反了——误以为 `ChatsContext.chatItems` 是最新在前，于是多做了一次 `asReversed()`，导致最新的消息跑到文本开头。实际上该列表是最旧在前（界面靠 `reverseLayout` + `asReversed()` 渲染），已去掉多余的反转，并抽出 `selectedChatItemsInOrder` 把「原样保留列表顺序」这件事固定下来（附两个用例）。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/SelectedMessagesCopyTest.kt`（14 个用例：群消息用备注、群消息无备注用昵称、私聊用备注/无备注、自己的消息无名称、用的是发送时间而不是收到时间、多条消息按对话顺序并用空行分隔、已删除项被跳过、文件消息复制文件名、空选择得空文本、`canCopyChatItem` 判断、本地笔记无发送者名称、选择顺序保留最旧在前、选择忽略未选中项并保持顺序），`./gradlew :common:desktopTest` 全部通过（14/14，全部 20 个测试类共 129 个用例无失败）。差异补丁见 `diff/`。

- [x] 复制选中消息时，自己发送的消息前面也带上自己的名字
  - 已实现（基于 7.0.4）：`ciSenderName` 增加 `ownName` 参数，自己发送的消息不再留空——群聊里用「你在该群的成员名」（`groupInfo.membership.displayName`，与群资料页显示的一致，可与主资料不同名；为空时退回 `ownName`），私聊以及与自己的笔记聊天用个人资料名（`ownName`，`ChatView` 传入 `chatModel.currentUser.value?.profile?.displayName`）。频道消息没有个体发送者，保持无名字。
  - 这样导出的整段对话里每条消息都带署名，双向对话不会因为自己一侧没有名字而显得断裂；`ChatItem` 里本来就带有群成员信息，因此不需要新增请求或改动核心。
  - 改动文件：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/model/ChatModel.kt`（`ciSenderName`、`ownGroupMemberName`、`chatItemToText`、`chatItemsToText`）、`.../views/chat/ChatView.kt`（`copyItems` 传入自己的名字）。
  - 文档：`product/rules.md`（RULE-26 第 3 条改为「每条消息都署名，备注优先」）、`spec/client/chat-view.md`、`product/views/chat.md`、`plans/2026-11-02-own-name-and-time-format.md`。
  - 测试：`SelectedMessagesCopyTest` 扩充到 18 个用例（新增：自己的私聊消息带名字、群消息用群成员名、群成员名为空时退回个人资料名、笔记聊天也带名字），`./gradlew :common:desktopTest` 全部通过。差异补丁见 `diff/`。

- [x] 聊天记录复制的时间改为绝对时间（如 `2026/12/06 09:14`，不再近消息只显示时间、远消息只显示日期）
  - **已实现（基于 7.1.10）**：多选复制的每条消息头行仍为「发送者, 时间」，但时间不再根据消息远近只显示时间（`09:14`）或只显示日期（`06/12`），而是统一显示完整日期加时分，例如 `2026/12/06 09:14`；这样复制出的对话在任何时候、任何时区阅读都能确定完整时间。小时部分跟随现有「时间制式」设置（跟随系统 / 12 小时 / 24 小时），12 小时制时按 Locale 显示上下午（如 `2026/12/06 9:14 AM` 或 `2026/12/06 9:14 上午`），日期始终固定为 `yyyy/MM/dd`。
  - 实现：`ChatModel.kt` 新增纯函数 `absoluteTimestampText(t: Instant, use24Hour: Boolean)`（本机时区，`yyyy/MM/dd HH:mm` 或 `yyyy/MM/dd h:mm a`）与 `preferredAbsoluteTimestampText(t)`（读取 `ChatController.appPrefs.timeFormat` 与 `systemUses24HourFormat()` 决定小时制）；`ChatView.kt` 的 `copyItems` 把 `copyItemsText(...) { getTimestampText(it) }` 改为 `preferredAbsoluteTimestampText(it)`。`getTimestampText` 本身未改，聊天界面显示保持原样。
  - 独立补丁：`feat/copy-selected-messages` 分支同步更新为 `absoluteTimestampText(it, use24Hour = true)`（该独立分支不含「时间制式」功能，固定 24 小时制；`absoluteTimestampText` 自包含不依赖 `TimeFormat` 枚举），因此多选复制补丁仍能单独应用到干净官方 `v7.1.10` 并编译。
  - 测试：`SelectedMessagesCopyTest.kt` 新增 `testAbsoluteTimestampText`（24 小时制输出 `yyyy/MM/dd HH:mm`、12 小时制输出 `yyyy/MM/dd h:mm a` 并跟随 Locale 的上下午）与 `testAbsoluteTimestampKeepsDateAndTimeForRecentAndOldMessages`（近消息与旧消息都保留完整日期和时分）；`SelectedMessagesCopyTest`、`TimeFormatTest`、`CopiedQuoteTest` 均通过。
  - 改动文件：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/model/ChatModel.kt`、`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/chat/ChatView.kt`、`apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/SelectedMessagesCopyTest.kt`；未改核心（Haskell）、网络协议与 `AppSettings`。

- [x] 聊天记录导出为 TXT（设置页入口，选会话与内容筛选，一次导出多个文件）
  - **已实现（基于 7.1.10）**：设置页「聊天列表」区块新增「导出聊天记录」一行，点击打开导出页面：上方是会话多选列表（备注优先显示，右侧标出「联系人 / 群 / 笔记」），中间是筛选——消息类型三个复选框（文本消息；没有说明的多媒体；事件与成员变化）、方向单选（全部 / 我发出的 / 收到的）、日期区间两个可选输入（`yyyy/MM/dd`，按发送时间筛选，包含首尾两天，留空表示不限）。
  - 导出方式按你的要求：选多个会话，但**每个会话一个 TXT 文件**；点「选择文件夹并导出」后选一个目录，按会话名自动命名（只用会话名，不含「 / 全名」；路径分隔符与 Windows 非法字符 `: * ? " < > |` 替换为 `_`；同一次导出里重名会加 ` (2)`、` (3)`），逐会话写入该目录。桌面端用系统文件夹选择器；安卓端用 SAF 目录树权限（`OpenDocumentTree` + `DocumentsContract.createDocument`），两端都只选一次目录。
  - 正文与多选复制完全一致：每条消息由 `chatItemToText` 渲染（发送者名、`preferredAbsoluteTimestampText` 的绝对发送时间、引用行与正文），所以导出与复制不会不一致；已删除条目跳过。完整历史通过 `apiGetChat` 分页拉取（先 `Initial`，再用 `Before(<最旧id>)` 向更早翻页），页结果反转并去重；单个会话加载失败不会中断其余会话。
  - 文件格式参考你提供的样例：首部 `SimpleX Chat / Fork: Jim / Ver: 7.1.10(409或181) / User: <资料名> / <Group|Contact|Note>: <会话名> / Introduction: <简介或 (None)> / E2EE: Quantum resistant`，随后 `---Welcome-Msg---`（群简介；私聊与笔记为 `(None)`）与 `---Chat-Log-Export---`，正文为「发送者, yyyy/MM/dd HH:mm」换行正文、空行分隔、最旧在前。
  - 改动文件：新增 `apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/model/ChatExport.kt`、`.../views/chat/ChatHistoryExport.kt`、`.../views/usersettings/ChatExportView.kt`；修改 `.../platform/Files.kt` 与 `Files.desktop.kt`、`Files.android.kt`（`ExportDir` / `ExportDirLauncher` / `rememberExportDirLauncher`）、`.../views/usersettings/SettingsView.kt`（入口）、`.../model/ChatModel.kt`（`CIContent.isEventItem` 开放为 `internal` 以便导出与复制共用同一判据）、`moko-resources/{base,zh-rCN}/strings.xml`（24 条新字符串）。
  - 未改核心（Haskell）、网络协议与 `AppSettings`，未新增偏好或持久化状态；纯客户端读取已加载/可加载的消息。
  - 文档：新增 `spec/services/chat-export.md`、`plans/2026-12-21-chat-history-export.md`；更新 `spec/README.md`（索引）、`spec/impact.md`（PC51 与三个源文件行）、`product/README.md`（能力表）、`product/views/settings.md`（Chat List Section 行）、`product/concepts.md`（PC51）、`product/rules.md`（新增第 23 节 RULE-35，含目录项与续号）。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/ChatExportTest.kt`（22 个用例：消息分类、每个筛选维度及其组合、日期区间含首尾、已删除项、文件名（分隔符/Windows 字符/空名/重名）、日期解析、头部字段、欢迎消息、整体格式、筛选作用于正文、空选择），`:common:desktopTest` 中该测试类全部通过；`:common:compileKotlinDesktop` 与 `:common:compileDebugKotlinAndroid` 均编译通过。

- [x] 注册为 Ripple（PanicKit）响应者，收到已连接触发应用的信号时立即销毁全部数据
  - **已实现（基于 7.1.10）**：Android 新增导出的无界面 `PanicResponderActivity`（`TRIGGER` / `CONNECT` / `DISCONNECT`）；`CONNECT` 记录调用方包名为已连接触发应用并完成 PanicKit 握手（通知旧触发方 `DISCONNECT`、新触发方 `CONNECT`，返回 `RESULT_OK`，Ripple 才会把本应用记为已连接），`DISCONNECT` 校验调用方后清除；`TRIGGER` 仅在 `panicTriggerAllowed(callingPackage, connectedPackage)` 为真（调用方正是已连接触发应用）时处理，其他应用发来的信号直接忽略。
  - 收到有效信号时**不弹确认框**，立即销毁：`destroyAllDataFromPanicSignal()` 等待/必要时先 `initChatController()`（冷启动也能工作），随后复用主页销毁按钮的同一套销毁逻辑（`deleteChatAsync` 清核心存储与本地文件、移除两个密码、重置状态并回到引导页）；核心删除失败时仍会删除本地数据库、文件和数据库密钥后再清理其余状态，避免失败时残留数据。
  - 响应者 Activity 使用半透明主题并在销毁完成前保持存活；`MainActivity` 是 `singleTask` 无法取到调用方包名，因此必须使用独立 Activity。清单新增 `CONNECT`/`DISCONNECT` 的 `<queries>` 以便握手解析触发应用。连接的触发应用包名只保存在 Android 私有的 `panic_responder` 偏好中，未改核心/协议/`AppSettings`。
  - 改动文件：新增 `apps/multiplatform/android/src/main/java/chat/simplex/app/PanicResponderActivity.kt`、`apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/PanicResponderTest.kt`；修改 `apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/helpers/DataDestruction.kt`（新增 `panicTriggerAllowed`、`destroyAllDataFromPanicSignal`，抽出共享 `destroyAllDataSuspend`）、`apps/multiplatform/android/src/main/AndroidManifest.xml`。
  - 文档：新增 `spec/services/panic-responder.md`、`plans/2026-12-25-ripple-panic-responder.md`；更新 `spec/README.md`、`spec/architecture.md`、`spec/impact.md`、`product/concepts.md`（PC52）、`product/rules.md`（RULE-36）、`product/README.md`、`product/views/chat-list.md`。
  - 测试：`PanicResponderTest`（4 个用例：已连接包名接受、其他包名拒绝、无连接拒绝、空/无调用方拒绝）；桌面 `:common:desktopTest` 与安卓编译通过。

- [x] 支持 Material You，并在外观设置中添加开关
  - **已实现（基于 7.1.10）**：外观设置的「主题」区块下新增「Material You」小节与「使用壁纸颜色」开关（仅 Android 12+ 显示，桌面与旧版安卓隐藏）。开启后由系统壁纸取色**完全接管所有颜色**：`ThemeManager.currentColors()` 在任何自定义层级之前直接返回动态调色板，忽略全局/单用户/单聊自定义颜色与壁纸预设色（保存的主题、自定义颜色和壁纸仍保留，关闭开关即恢复）；浅色/深色跟随当前主题或系统模式；浅色卡片底色改用动态 `surface` 而非固定纯白。
  - 动态调色板读取 Android 12+ 的 `system_accent1/2/3_*` 与 `system_neutral1/2_*` 资源，按 Material 3 的动态方案角色映射（浅色 primary 40 / container 90，深色 80 / 30，表面使用 neutral-variant 98 / 6，缺失色调按 CieLab 亮度推导）生成 Material2 `Colors` 与聊天用 `AppColors`（发出的气泡用 `primaryContainer`，收到的气泡用 surface container，引用行由气泡色混合得到）；桌面端 actual 报告不支持、返回 null。
  - 偏好 `AppPreferences.materialYou`（键名 `MaterialYou`，默认关闭，属于设备本地显示偏好，不进入 `AppSettings` 导入/导出）；切换开关调用 `ThemeManager.applyTheme(...)` 立即刷新 `CurrentColors` 与系统栏。彩虹模式仍是纯显示效果，可继续在动态颜色上旋转色相。未改核心与协议。
  - 改动文件：新增 `apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/ui/theme/MaterialYou.kt`、`common/src/androidMain/kotlin/chat/simplex/common/ui/theme/MaterialYou.android.kt`、`common/src/desktopMain/kotlin/chat/simplex/common/ui/theme/MaterialYou.desktop.kt`、`common/src/commonTest/kotlin/chat/simplex/app/MaterialYouTest.kt`；修改 `.../model/SimpleXAPI.kt`、`.../ui/theme/ThemeManager.kt`、`.../ui/theme/Theme.kt`、`.../views/usersettings/Appearance.kt`、`moko-resources/{base,zh-rCN}/strings.xml`。
  - 文档：新增 `plans/2026-12-25-material-you.md`；更新 `spec/services/theme.md`（Material You 小节与源文件表）、`spec/state.md`（`materialYou`）、`spec/architecture.md`、`spec/impact.md`、`product/concepts.md`（PC53）、`product/rules.md`（RULE-37）、`product/views/settings.md`、`product/README.md`。
  - 测试：新增 `MaterialYouTest`（3 个用例：浅/深色角色与气泡色、表面来自中性变体调色板、引用色由气泡派生且不相同）；`:common:desktopTest` 与桌面/安卓编译通过。

- [x] 设置 -> 你的隐私设置 -> 设备里新增“不在任务切换器中显示”开关及说明
  - **已实现（基于 7.1.10）**：Android 隐私设置的「设备」区块在「保护应用程序屏幕」下方新增「不在任务切换器中显示」开关（仅 Android 显示），下方放置用户提供的完整说明文字；开关对应偏好 `AppPreferences.privacyHideFromRecents`（键名 `PrivacyHideFromRecents`，默认关闭），并纳入 `AppSettings` 导出/导入（仅在值与默认不同时导出）。
  - 开关开启时通过 `applyHideFromRecents` 找到当前 Activity 的任务并调用 `ActivityManager.AppTask.setExcludeFromRecents(true)`，使应用不出现在任务切换器中；Android 13+ 同时调用 `Activity.setRecentsScreenshotEnabled(false)` 关闭最近任务预览图。`MainActivity` 在 `onCreate` 与 `onResume` 都按偏好应用，设置里切换时立即生效，关闭后恢复正常任务条目。它与「保护应用程序屏幕」(`FLAG_SECURE`) 相互独立，不改核心与协议。
  - 改动文件：新增 `apps/multiplatform/common/src/androidMain/kotlin/chat/simplex/common/platform/Recents.android.kt`、`apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/HideFromRecentsTest.kt`；修改 `.../model/SimpleXAPI.kt`、`apps/multiplatform/android/src/main/java/chat/simplex/app/MainActivity.kt`、`.../views/usersettings/PrivacySettings.android.kt`、`moko-resources/{base,zh-rCN}/strings.xml`。
  - 文档：新增 `spec/client/privacy.md`、`plans/2026-12-25-hide-from-recents.md`；更新 `spec/README.md`、`spec/state.md`、`spec/impact.md`、`product/concepts.md`（PC54）、`product/rules.md`（RULE-38）、`product/README.md`、`product/views/settings.md`。
  - 测试：新增 `HideFromRecentsTest`（默认关闭、仅在不同于默认值时导出）；`HideFromRecentsTest` 通过，桌面与安卓编译通过。

- [x] 时间制式跟随系统的 12/24 小时制设置，并在设置里提供手动选项（跟随系统/12 小时制/24 小时制）
  - 已实现（基于 7.0.4）：新增客户端枚举偏好 `TimeFormat`（`SYSTEM`、`HOUR_12`、`HOUR_24`，默认 `SYSTEM`，键名 `TimeFormat`），设置页新增一行下拉框「时间制式」（`ic_schedule` 图标，选项文案 `time_format_system`/`12h`/`24h`）并带一行说明文字。
  - 「跟随系统」通过新增的 `expect fun systemUses24HourFormat()` 读取真实系统设置：Android 用 `android.text.format.DateFormat.is24HourFormat(androidAppContext)`（这是独立于语言的系统开关），桌面端读取默认语言短时间格式中的 `H`/`k`（24 小时）与 `h`（12 小时）。解析统一走纯函数 `uses24HourFormat(format, systemUses24Hour)`：显式选择优先，`SYSTEM` 才看系统。
  - 生效范围：`getTimestampText`（对话列表、消息时间、联系人请求等）与 `localTimestamp`（消息信息页、服务器统计等）的时间部分改为按 `timeOfDayPattern(use24Hour)` 输出 `HH:mm` 或 `h:mm a`（`localTimestamp` 保留秒，即 `HH:mm:ss` / `h:mm:ss a`）；日期部分仍用本地化格式，因此只有 12/24 制变化，其它排版不动。默认值 `SYSTEM` 与原行为一致，未改设置的用户看不到差别。
  - 立即生效：解析函数读取 `AppPreferences.timeFormat.state`，切换下拉框会让所有正在显示的时间重新组合，无需重启或重新拉取数据。
  - 不修改核心（Haskell）与网络协议，不修改 `AppSettings` 跨设备导入/导出结构（时间制式只是本机显示设置）。
  - 改动文件：`.../model/SimpleXAPI.kt`（`TimeFormat`、`AppPreferences.timeFormat`、`SHARED_PREFS_TIME_FORMAT`）、`.../model/ChatModel.kt`（`uses24HourFormat`、`timeOfDayPattern`、`timeOfDayPatternWithSeconds`、`preferredTimeFormatUses24Hour`、`getTimestampText`、`localTimestamp`）、新增 `.../platform/TimeFormat.kt` 与 `TimeFormat.android.kt`、`TimeFormat.desktop.kt`、`.../views/usersettings/SettingsView.kt`（下拉框）、`MR/base/strings.xml` 与 `MR/zh-rCN/strings.xml`（新增 5 条字符串）。
  - 文档：`product/rules.md`（RULE-27）、`product/concepts.md`（PC43）、`product/README.md`、`product/views/settings.md`（Time Format Section）、`spec/state.md`（`timeFormat`）、`spec/architecture.md`（expect/actual 表）、`spec/impact.md`、`spec/client/chat-view.md`、`plans/2026-11-02-own-name-and-time-format.md`。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/TimeFormatTest.kt`（4 个用例：`SYSTEM` 跟随系统、显式选项覆盖系统、两种时间模式、默认值为 `SYSTEM`），`./gradlew :common:desktopTest` 全部通过（21 个测试类、137 个用例无失败），`:common:compileDebugKotlinAndroid` 也通过。差异补丁见 `diff/`。

- [x] 在聊天记录多选模式下加入像 QQ / 微信一样的「选择到此处」按钮，放在视图的顶端和底端
  - 实现方法：多选激活时，在消息列表的顶端（`FloatingDate` 下面）和底端（输入框上方）各显示一个圆角悬浮按钮（带向上／向下箭头 + `select_to_here` 文案）。点击后把「锚点消息 → 该边缘所在行」之间的所有消息加入当前选择；锚点就是用户最后一次手动选中的那条（`selectionAnchor`，按聊天 id 记忆，复选框遮罩和整行点击两条路径都会更新它），所以可以连续按多次逐步扩大范围；范围只增不减，误触再点一次同一条消息即可取消。
  - 行与消息的对应：列表渲染的是 `MergedItems`（同一发送者连续消息合并成一行、可折叠），范围以「行」为单位整行选取（`mergedItemChatItemIds`），因此折叠的群组会和手动点它一样被整组选中；行号取 `MergedItems.indexInParentItems`（即 LazyColumn 的行号），不是 `chatsContext.chatItems` 的下标。边缘行取自 `listState.layoutInfo.visibleItemsInfo`（列表是 `reverseLayout = true`，所以顶端是最大行号、底端是最小行号），保证选的是屏幕上真正看到的那一行。
  - 范围说明：没有选中项、没有锚点、或范围没有新增任何消息（`selectionToHereAddsItems`）时两个按钮都不渲染，避免出现空操作；纯客户端视图状态，未改核心、未新增偏好或 `AppSettings` 字段、未新增数据库写入。
  - 改动文件：新增 `apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/chat/ChatSelectionRange.kt`（`mergedItemChatItemIds`、`selectionRangeRows`、`selectionToHereIds`、`selectionToHereAddsItems`、`visibleEdgeRows` 纯函数）、`.../views/chat/ChatView.kt`（`selectionAnchor`、两处 `SelectToHereButton` 调用、`SelectToHereButton` 组合函数）、`MR/base/strings.xml` 与 `MR/zh-rCN/strings.xml`（新增 `select_to_here`）。
  - 文档：`product/views/chat.md`（多选工具栏表新增 Select to here 行与锚点说明）、`spec/client/chat-view.md`（Selection Mode / Select to here 条目）、`product/rules.md`（新增第 16 节 RULE-28）、`product/concepts.md`（PC44）、`spec/impact.md`（PC44 与 `views/chat/ChatSelectionRange.kt` 行）、`plans/2026-11-02-select-to-here-range.md`。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/ChatSelectionRangeTest.kt`（9 个用例：单条消息的行只含一个 id、折叠组整组展开、锚点向上／向下的范围行、锚点行等于边缘行、没有锚点或边缘行未知时返回空、范围展开为合并行的全部 id、只补未选中的 id、反向列表的可见边缘行），`./gradlew :common:desktopTest` 全部通过（22 个测试类、146 个用例无失败）。差异补丁见 `diff/`。

- [x] 在 设置→外观→自定义主题→颜色调整 里加入「彩虹模式」开关（开启后界面颜色会一直循环彩虹变色，RGB 效果），颜色色块本身也跟着循环
  - 实现方法：新增 `ui/theme/Rainbow.kt`，用纯 Kotlin 的 HSV 转换实现 `shiftHue`（只改色相，保留饱和度、明度和透明度；灰、黑、白因为饱和度为 0 会被原样返回，保证背景和文字始终可读），再用同一个相位驱动 `rainbowColors`（`MaterialTheme` 调色板）与 `rainbowAppColors`（标题、`primaryVariant2`、发送／接收消息与引用颜色）。相位由 `rememberRainbowPhase()` 提供：开关关闭时返回 0、不启动计时器；打开时每 50ms 前进一次，16 秒走完一整圈（20 次/秒对这种慢速循环已经足够平滑，比逐帧重组便宜得多）。
  - 只影响显示：`SimpleXTheme` 把偏移后的颜色交给 `MaterialTheme` 和 `LocalAppColors`，`CurrentColors` 与已保存的 `ThemeOverrides` 一律不改，关掉开关就完全恢复用户自己挑的颜色；`SimpleXThemeOverride`（单人聊天主题预览、颜色编辑器预览）故意不参与，方便用户看到正在编辑的真实颜色。
  - 颜色调整里的 8 个色块也用同一相位着色，所以列表里的色块和界面颜色始终一致。
  - 改动文件：新增 `apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/ui/theme/Rainbow.kt`；`.../ui/theme/Theme.kt`（`SimpleXTheme` 改用 `displayedColors` / `displayedAppColors`）；`.../views/usersettings/Appearance.kt`（`CustomizeThemeColorsSection` 新增开关行、说明页脚与动画色块）；`.../model/SimpleXAPI.kt`（新增 `rainbowThemeColors` 偏好，键 `"RainbowThemeColors"`，默认关闭）；`MR/base/strings.xml` 与 `MR/zh-rCN/strings.xml`（新增 `rainbow_mode`、`rainbow_mode_footer`）。
  - 兼容性：纯客户端显示开关，未改核心、未新增数据库写入、未加入 `AppSettings` 导出字段（核心会丢弃未知字段，且这种本机视觉效果不该被带到别的设备）。
  - 文档：`spec/services/theme.md`（新增 Rainbow mode 小节与源文件表行）、`spec/state.md`（UI 偏好表新增 `rainbowThemeColors`）、`product/rules.md`（新增第 17 节 RULE-29）、`product/concepts.md`（PC45）、`spec/impact.md`（PC45 与 `ui/theme/Rainbow.kt`、`Theme.kt`、`Appearance.kt` 行）、`product/views/settings.md`（外观表新增 Rainbow mode 行）、`plans/2026-11-02-rainbow-theme-mode.md`。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/RainbowTest.kt`（13 个用例：RGB→HSV 的三原色与灰色、HSV→RGB 往返、`shiftHue` 保持饱和度／明度／透明度、色相按度数移动、360° 为一圈且可逆、无彩色不变、相位整圈回到起点、步长与周期一致、相位 0 时调色板不变、只偏移有彩色、`AppColors` 六个字段全部偏移且原对象不变、默认关闭），`./gradlew :common:desktopTest` 通过（23 个测试类、159 个用例无失败），`./gradlew :common:compileDebugKotlinAndroid` 编译通过。差异补丁见 `diff/`。

- [x] 彩虹模式增强：可调变色速度、聊天颜色可选择是否参与、消息文字也可彩虹（与聊天颜色互斥）、低性能模式（解决开启后手机端主页卡顿）
  - 实现方法：`Rainbow.kt` 把原来的固定常量拆成可配置的纯函数——`rainbowCycleMillis(speed)`（`SLOW` 32 秒、`NORMAL` 16 秒、`FAST` 8 秒）、`rainbowUpdateMillis(lowPerformance)`（50ms / 低性能 250ms）、`rainbowHueStep(cycleMillis, updateMillis)`，`nextRainbowPhase(phase, step)` 多了一个步长参数；`rememberRainbowPhase()` 读取速度与低性能开关，算出步长后只在两者变化时重启唯一的计时器（`LaunchedEffect(step, updateMillis)`），所以低性能模式不是“少画一点”，而是真的少重组 5 倍。
  - 聊天颜色可关：`rainbowAppColors(appColors, phase, chatColors)` 在 `chatColors` 为 false 时原样保留发送／接收气泡与引用颜色，只让标题、`primaryVariant2` 和界面调色板参与循环；`SimpleXTheme` 通过 `rememberRainbowChatColors()` 决定传什么给 `LocalAppColors`。
  - 消息文字彩虹：文字颜色本身没有色相可旋转（`onSurface` 在自带主题里是无彩色），所以 `rainbowTextColor(phase, dark)` 直接用相位生成颜色（深色主题饱和 0.55／明度 0.95，浅色主题 0.85／0.45，保证气泡上的对比度）；`MarkdownText` 的默认 `style` 改为 `rememberRainbowMessageTextColor() ?: MaterialTheme.colors.onSurface`，因此文本气泡、引用和消息详情都跟着变，调用点一个都不用改。
  - 互斥：`rainbowChatColorsActive(enabled, chatColors, messageText)` 在文字彩虹时强制返回 false（文字优先），设置里的两个开关也会在打开一个时自动关掉另一个，避免两个都彩虹导致看不清。
  - 设置界面：`CustomizeThemeColorsSection` 在彩虹开关下面新增「速度」下拉（`ExposedDropDownSettingRow` + `RainbowSpeed.entries`）与三个开关（聊天颜色、消息文字、低性能模式），以及两段页脚说明；这些行只在彩虹模式打开时出现。
  - 改动文件：`.../ui/theme/Rainbow.kt`（速度／低性能／文字颜色／互斥判定）、`.../ui/theme/Theme.kt`（气泡颜色开关）、`.../views/chat/item/TextItemView.kt`（`MarkdownText` 默认文字色）、`.../views/usersettings/Appearance.kt`（新增速度下拉与三个开关）、`.../model/SimpleXAPI.kt`（新增 `RainbowSpeed` 枚举与 `rainbowSpeed`、`rainbowChatColors`、`rainbowMessageText`、`rainbowLowPerformance` 四个偏好，键 `"RainbowSpeed"` / `"RainbowChatColors"` / `"RainbowMessageText"` / `"RainbowLowPerformance"`）、`MR/base/strings.xml` 与 `MR/zh-rCN/strings.xml`（新增 9 条字符串）。
  - 兼容性：仍是纯客户端显示偏好，未改核心、未新增数据库写入、未加入 `AppSettings`；`rainbowChatColors` 默认开启，所以对已经在用彩虹模式的人是纯增量，关掉才改变行为。
  - 文档：`spec/services/theme.md`（Rainbow mode 小节重写，新增速度／低性能／文字颜色／互斥的表格行与说明）、`spec/state.md`（`RainbowSpeed` 锚点与四个偏好行）、`product/rules.md`（RULE-29 新增第 6–8 条不变式并更新 Enforcement）、`product/concepts.md`（PC45 源文件）、`spec/impact.md`（`TextItemView.kt` 行加入 PC45）、`product/views/settings.md`（外观表新增四行）、`spec/client/chat-view.md`（Rainbow message text 条目）、`plans/2026-11-03-rainbow-options.md`。
  - 测试：`RainbowTest.kt` 扩到 19 个用例（新增：速度决定周期长度、低性能模式更新更慢但周期不变、快速档整圈仍回到起点、聊天颜色与文字互斥且文字优先、关掉聊天颜色时只保留界面循环、文字颜色随相位变化且在深浅主题下都保持可读、速度偏好可写入读回），`./gradlew :common:desktopTest` 通过（25 个测试类、179 个用例无失败），`./gradlew :common:compileDebugKotlinAndroid` 编译通过。差异补丁见 `diff/`。

- [x] 消息输入框发送键旁边放一个预览键，点击后打开一个界面显示该信息发送后的样子（渲染）（编辑 Markdown 消息时很有用）
  - 实现方法：新增 `views/chat/MessagePreviewView.kt`，`messagePreviewAvailable(text, inProgress)` 判断是否可以预览（有非空文本且不在发送中），`MessagePreviewButton` 是发送键左侧的 36dp 圆形眼睛图标（`ic_visibility`，次要色），点击后 `showMessagePreview(text)` 以全屏弹窗打开 `MessagePreviewView(text)`。
  - 渲染方式：弹窗里用聊天消息同一个渲染器（`MarkdownText` + `parseToMarkdown`）在 `Surface` 气泡中显示文本，所以“预览到的”就是“发送后的”格式，不会出现两套 Markdown 实现不同步的问题；底部用 `preview_message_footer` 说明这只是近似效果。
  - 只读、不发消息：预览只读取当前 `ComposeState.message.text` 的快照，不改输入框、不发消息、不写核心，关掉弹窗回到原来的草稿；语音消息（`ComposePreview.VoicePreview`）没有可渲染的文本，不显示该按钮。
  - 近似范围：@提及、链接和表情依赖具体会话（成员、链接模式、图片解析），预览里按普通 Markdown 显示，并在页脚写明，避免给出“完全一致”的错觉。
  - 改动文件：新增 `apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/chat/MessagePreviewView.kt`；`.../views/chat/SendMsgView.kt`（发送按钮所在行改为 `Row`，预览键放在发送键前面）；`MR/base/strings.xml` 与 `MR/zh-rCN/strings.xml`（新增 `preview_message`、`preview_message_footer`）。
  - 兼容性：纯客户端 UI，未改核心、未新增偏好与数据库写入、未加入 `AppSettings`；桌面端与 Android 共用同一套 Compose 代码。
  - 文档：`spec/client/compose.md`（新增第 8 节 Message Preview，源文件表两行）、`product/views/chat.md`（Compose Bar 表新增 Preview button 行）、`product/rules.md`（新增第 18 节 RULE-30）、`product/concepts.md`（PC46）、`spec/impact.md`（PC46 与 `SendMsgView.kt`、`MessagePreviewView.kt` 行）、`product/README.md`、`plans/2026-11-03-message-preview.md`。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/MessagePreviewTest.kt`（4 个用例：普通文本可预览、空白文本不可预览、发送过程中不可预览、Markdown 文本可预览），`./gradlew :common:desktopTest` 通过（24 个测试类无失败），`./gradlew :common:compileDebugKotlinAndroid` 编译通过。差异补丁见 `diff/`。

- [x] 复制聊天消息的时候带上引用（回复）的内容，格式是在正文前面加上一段 `[引用：“$MSG”——$USER_NAME]`
  - 实现方法：`model/ChatModel.kt` 新增 `dirSenderName`（把 `ciSenderName` 的名字解析抽出来，引用消息带自己的方向，所以同一个函数也能算引用的作者）、`ciQuoteLine`（用 `ci.quotedItem` 拼出 `[引用：“…”——作者]`，没有引用或引用文本为空时返回 null）和 `ciTextWithQuote`（引用行 + 正文）；`chatItemToText` 的正文改用 `ciTextWithQuote`，所以多选复制是「名字, 时间」头行、引用行、正文三行。
  - 单条消息复制：`ChatItemView` 的 Copy 菜单把 `ciTextWithQuote(...)` 传给 `copyItemToClipboard`（该 `expect` 函数新增 `text` 参数，Android / 桌面两个 `actual` 相应改为写入传入文本；桌面的“有附件时复制文件路径”分支保持不变），因此单条复制也有引用行，但不会多出名字和时间头。
  - 格式：标记文字跟随界面语言（`copy_quote_with_author` / `copy_quote` 两个字符串），中文是 `[引用：“…”——张三]`，英文是 `[Quote: “…”——Alice]`；引用文本会折叠成一行（括号里放不下换行），但不截断内容。
  - 作者名字：引用的作者按**引用消息自己的方向**解析——引用了自己发的消息就写自己的名字（群聊里用该群的昵称，否则用资料名），群成员用其显示名（本地别名优先），频道消息没有作者时只保留 `[引用：“…”]`。
  - 未改核心与 `AppSettings`，未新增偏好或数据库字段；消息信息页里“按历史版本复制”的入口故意不动（那里复制的是某个历史版本的正文，不是一条完整消息）。
  - 文档：`product/rules.md`（RULE-26 新增第 6 条）、`spec/client/chat-view.md`（复制小节）、`product/views/chat.md`（单条 Copy 与多选 Copy 两行）、`spec/impact.md`（`ChatItemView.kt` 行）、`plans/2026-11-03-copy-with-quote.md`。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/CopiedQuoteTest.kt`（10 个用例：引用行在正文前、引用行在多选复制里位于名字时间之后、引用自己的消息用自己名字、群引用用成员显示名、引用文本折叠成一行、没有引用时行为不变、引用为空文本时跳过、频道引用没有作者、多选复制整体格式、标记来自字符串资源），`./gradlew :common:desktopTest` 通过（25 个测试类无失败），`./gradlew :common:compileDebugKotlinAndroid` 编译通过。差异补丁见 `diff/`。

- [x] 应用内聊天翻译：长按任意消息气泡即可翻译并以双语对照显示，输入框发送键旁新增翻译键，设置页可选翻译服务商并配置密钥，自动翻译当前视区消息并按速率限制批量处理
  - 已实现（基于 7.0.4）：消息菜单翻译——长按/右键任意消息气泡，弹出菜单新增「翻译」项（图标 `ic_translate`），点击后自动识别源语言并翻译；译文以「原文 + 译文」双语气泡在该消息下方追加显示，属非破坏性展示，不修改原消息内容。
  - 已实现（基于 7.0.4）：发送键旁翻译键——输入框发送键左侧新增 36dp 圆形翻译键（`ic_translate`）。单击把输入框当前文本翻译为默认目标语言（默认英语）；长按弹出语言选择菜单，选中后本次翻译为该语言（仅本次有效，不改默认设置）；翻译后再点一次撤销回原文，若翻译后又编辑了文本则不可撤销、此时点击改为重新翻译（是否可撤销由 `ComposeState` 新增的 `translateOriginal`/`translateResult` 字段判断）。
  - 已实现（基于 7.0.4）：设置页——设置新增翻译设置界面（标题 `translation_settings`，即「翻译消息 / Translate messages」），可配置服务提供商 provider（Google 免费、Bing 免费、百度（需 API Key）、AI 翻译（OpenAI Responses 协议，默认 DeepSeek））、默认目标语言 targetLang、自动翻译开关 autoTranslate，以及各提供商的 API Key。
  - 已实现（基于 7.0.4）：密钥与端点——百度另存 AppID/密钥；AI 提供方默认 base URL `https://api.deepseek.com/v1`、模型 `deepseek-chat`。所有密钥先用 `Cryptor` 加密再存本机，不随备份导出。
  - 已实现（基于 7.0.4）：自动翻译与限流——autoTranslate 只翻译当前视区可见消息（由当前视区可见项集合的变化触发，带 400ms 防抖；已翻译或正在翻译的消息不重复请求）；按速率限制批量处理：请求间隔 `requestIntervalMs`（默认 600）、最大并发 `maxConcurrent`（默认 2）、单次批量上限 `batchLimit`（默认 20）；手动翻译同样受最小间隔约束，防止被服务商封禁或耗尽余额。
  - 已实现（基于 7.0.4）：纯客户端本机存储——所有配置存本机 `AppPreferences`（JSON 字符串偏好 `translationConfig`，密钥加密存 `translationSecrets` + `translationSecretsIv`），**不进入 `AppSettings` 导出**；不修改核心（Haskell）与网络协议，便于日后跟随官方版本升级。
  - 改动文件：新增 `apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/translation/`（`TranslationModels.kt`、`TranslationLang.kt`、`TranslationApi.kt`、`TranslationHttp.kt`（`expect` suspend httpGetText/httpPostJson）+ desktop/android actual、`TranslationService.kt`）；`.../model/SimpleXAPI.kt`（`AppPreferences` 的四个翻译偏好与 `SHARED_PREFS_*` 常量）、`.../views/chat/ComposeView.kt`（`ComposeState.translateOriginal`/`translateResult`）；聊天侧 UI（消息菜单项、发送键翻译键、气泡译文、自动翻译可见区）在 `.../views/chat/`（`SendMsgView.kt`、`ChatItemView.kt`、`FramedItemView.kt` 及翻译界面），设置侧在 `.../views/usersettings/SettingsView.kt` 与 `TranslationSettingsView.kt`；`MR/base/strings.xml` 与 `MR/zh-rCN/strings.xml`。
  - 文档：`product/concepts.md`（PC47）、`product/rules.md`（RULE-31）、`product/README.md`、`product/views/{chat,settings}.md`、`spec/impact.md`（PC47）、`spec/state.md`、`spec/client/{chat-view,compose,translation}.md`、`plans/2026-11-04-in-app-chat-translation.md`。

- [x] 在主页右上角添加一个销毁按钮，点击弹出二次确认弹窗，确定后调用自毁相关的销毁接口清空所有数据
  - 已实现（基于 7.1.4）：主页（聊天列表）工具栏最右侧新增红色垃圾桶按钮（图标 `ic_delete_forever`），只在聊天引擎运行且已创建资料时显示；启动中、引导页、聊天停止时不显示，因为那时没有可销毁的资料。
  - 点击后弹出破坏性确认框（标题 `destroy_all_data_question`、正文 `destroy_all_data_desc`、确认按钮 `destroy_all_data_confirm`），点「取消」不做任何事。按你后来的要求，确认框没有倒计时，也不要求输入密码，确认本身就是唯一门槛。
  - 确认后的顺序：等待初始化完成 → 停止聊天引擎 → 复用 `deleteChatAsync()`（内部调用核心 `apiDeleteStorage`，即 `Archive.hs` 的 `deleteStorage`：关闭并删除 chat/agent 数据库及其 `.bak`/`.exported`、附件、素材与核心临时目录）→ 删除应用密码与自毁密码，重置 `selfDestruct`、`selfDestructDisplayName`、`performLA`、`chatStopped` → 清空当前用户与资料列表，把 `onboardingStage` 设为 `Step1_SimpleXInfo` → 关闭所有弹窗与提示 → `reinitChatController()` 在全新空库上重新初始化，回到引导页。
  - 与自毁密码流程的区别：原有自毁流程会把自毁密码当作新的应用密码，并原地创建一个空白资料；本按钮不保留任何凭据，直接回到引导页重新创建资料、重新设置密码。
  - 失败语义：任何异常只弹出 `error_destroying_data` 提示，应用继续运行，不会留下静默的半销毁状态；核心删除是单条命令，客户端文件删除可重复执行。
  - 未修改核心（Haskell）与网络协议，未新增偏好或数据库字段，未改 `AppSettings` 跨设备导入/导出结构。
  - 改动文件：新增 `apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/helpers/DataDestruction.kt`（`canDestroyData`、`destroyDataAvailable`、`showDestroyAllDataAlert`、`destroyAllData`）；`.../views/chatlist/ChatListView.kt`（工具栏按钮）；`moko-resources/{base,zh-rCN}/strings.xml`（5 条新字符串）。
  - 文档：`spec/client/chat-list.md`（新增第 11 节）、`product/views/chat-list.md`（工具栏一行与「Destroy All Data」小节）、`product/rules.md`（第 21 节 RULE-33）、`product/concepts.md`（PC49）、`product/README.md`、`spec/impact.md`（PC49 与 `DataDestruction.kt` 行）、`spec/README.md`（概念数 49）、`plans/2026-11-17-destroy-all-data.md`。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/DestroyDataTest.kt`（4 个用例：运行中且有资料才可用、停止时不可用、未创建资料时不可用、状态加载中不可用）；这些用例全部通过，`:common:compileKotlinDesktop` 通过。全量 `desktopTest` 共 466 个用例，仅 `SelectedMessagesCopyTest.testSpecialItemInSelectionNoLongerBlocksTheOthers` 失败——它属于工作区里另一项未完成功能（复制特殊消息），与本次改动无关。差异补丁见 `diff/`。

## mod:

none

## bug fix:

- [x] 数据库密码怎么输都提示错误，且界面上没有可用的修复入口
  - 现象：桌面版启动后要求输入数据库密码，输入任何值都报「密码错误」，重装/升级 AppImage 后依旧。
  - 原因（两处叠加）：① `~/.config/simplex/settings.properties` 里 `EncryptedDBPassphrase=` 与 `InitializationVectorDBPassphrase=` 是**空字符串**而不是缺失。`mkStrPreference` 只把哨兵值 `----------------------` 当作 null，空串会原样返回；`KeyStoreItem.get()` 于是把 0 字节解码成 `""` 而不是 `null`，`useDatabaseKey()` 拿到的空串被当作有效密钥传给 `chatMigrateInit`，SQLCipher 必然解密失败并返回 `errorNotADatabase`，界面就显示成「密码错误」。② `DatabaseErrorView.saveAndRunChatOnClick()` 先把 `useKeychain` 置为 true 再调 `callRunChat()`，而 `callRunChat` 在 `useKeychain == true` 时传 `null` 给 `initChatController`，于是核心又回到「从设置里读密钥」的老路——用户刚输入的正确密码根本没被传给核心，等于所有输入都被丢弃。
  - 修复：`DatabaseErrorView.kt` 的 `saveAndRunChatOnClick()` 改为把用户输入直接作为 `useKey` 传给 `runChat(typedKey, ...)`，不再依赖「写入设置后再读回」；同时把该界面的按钮启用条件加上 `dbKey.value.isNotEmpty()`（`validKey("")` 原本返回 true，会把空串再次写进设置）。`DatabaseUtils.kt` 的 `useDatabaseKey()` 在「库存在但保存的密码为空/缺失」时打一条警告日志，让这类状态可被发现，不改变原有行为。
  - 改动文件：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/database/DatabaseErrorView.kt`、`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/helpers/DatabaseUtils.kt`。未改核心、协议与 `AppSettings`，未新增字符串与偏好。
  - 验证：`:common:compileKotlinDesktop` 通过；用 AppImage 内自带的 `libHSdirect-sqlcipher` 通过 `sqlite3_open`/`PRAGMA key`/`SELECT count(*) FROM sqlite_master` 校验过密钥判定逻辑（先用已知密码新建库自证：正确密钥可读、错误密钥返回 `file is not a database`），再用同一方法确认原库的加密密钥确实不在设置文件里。
  - 注意：本次修复解决的是「输入的正确密码到不了核心」这条链路，并让空值状态不再被当成有效密钥。若原数据库的密钥确实从未写入设置（本例即如此），修复后仍需知道该密钥才能打开；用户已确认改用新库，旧库完整保留在 `~/.local/share/simplex/old-encrypted-dbs-*` 与 `~/simplex-db-encrypted-backup-*`。
  - 文档：本条目。

- [x] 桌面模块无法编译：`Cannot access 'var desktopLaunchArgs': it is internal in file`
  - 原因：上一个条目「PC 端自定义数据目录和下载目录」把 `desktopLaunchArgs` 声明为 `internal`（`DataDir.kt`），并由桌面入口 `Main.kt` 直接赋值。`internal` 的可见性只在同一个 Gradle 模块内有效，而 `desktop` 是与 `common` 并列的独立模块，因此 `:desktop:compileKotlinJvm` 必然失败；`:common:desktopTest` 不编译 `desktop` 模块，所以这个错误此前没有被测试发现。
  - 影响面：只影响从源码构建桌面版与打分发包；已发布的构建产物不受影响。与界面字体功能无关，在本次改动之前即已存在（把全部改动 stash 掉后单独编译复现过）。
  - 修复：保留 `internal var desktopLaunchArgs`，新增公开函数 `initDesktopLaunchArgs(args)` 作为唯一的写入入口，`Main.kt` 改为调用它。变量本身仍不对外暴露，避免任何模块随意改写启动参数；函数注释写明必须在读取 `dataDir` 之前调用，与原有时序约束一致。
  - 改动文件：`apps/multiplatform/common/src/desktopMain/kotlin/chat/simplex/common/platform/DataDir.kt`（新增 `initDesktopLaunchArgs`）、`apps/multiplatform/desktop/src/jvmMain/kotlin/chat/simplex/desktop/Main.kt`（改为调用该函数）。未改核心与 `AppSettings`，未新增偏好与字符串。
  - 验证：`:desktop:compileKotlinJvm` 与 `:common:compileDebugKotlinAndroid` 均通过；`./gradlew :common:desktopTest --tests "chat.simplex.app.DataDirTest"` 通过（覆盖参数解析、指针优先级与迁移校验等 12 个用例）。
  - 文档：`spec/services/files.md`（Data folder resolution 小节补充启动参数入口与模块可见性说明）、`product/rules.md`（RULE-32 的 Enforcement 指向新函数）、`product/concepts.md`（PC48 源文件备注）。差异补丁见 `diff/0039-fix-desktop-launch-args-visibility.patch`。

- [x] 聊天输入框的预览键没有正确调整输入框边界，输入长文本时文字被埋在按钮下面
  - 原因：发送键、预览键、翻译键共处输入框右下角的一行按钮，画在文本之上，靠给文本加右侧内边距来避开。这个内边距在两端都是写死的 50dp（`PlatformTextField.desktop.kt` 的 `startEndPadding`、`PlatformTextField.android.kt` 的 `paddingEnd`），只够一个 36dp 按钮。本仓库在原版「发送键 + 50dp 预留」的基础上加了预览键（PC46）与翻译键（PC47），三个按钮同时出现时行宽约 108dp，长文本换行后的最后几行因此落在按钮下方。
  - 修复：不再猜按钮宽度，而是由 `SendMsgView` 给右下角按钮容器加 `onSizeChanged` 实测其宽度，经纯函数 `textEndPadding()`（`maxOf(50dp, 实测 + 14dp)`）换算成文本右侧留白后传给 `PlatformTextField`；50dp 是原有单按钮时的最小留白，14dp 是文字与按钮的间距，所以单个按钮的观感不变、按钮越多留白越宽。
  - `endPadding` 成为 `PlatformTextField` 的 `expect` 参数（默认 50dp），两个 actual 都改为使用调用方的值，不再各自决定宽度：桌面端保留 RTL + 空文本 + 语音按钮时的 95dp 特殊值并取 `maxOf(endPadding, 95.dp)`，不缩小既有行为；Android 的 `EditText` 内边距原先只在 `factory` 里设置一次，按钮行随输入变化后不会更新，因此在 `AndroidView` 的 update 块里同步 `setPaddingRelative`。
  - 未改核心与 `AppSettings`，未新增偏好与 MR 字符串，纯 UI 布局修正，便于日后跟随官方版本升级。
  - 改动文件：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/chat/SendMsgView.kt`（`MIN_TEXT_END_PADDING`、`ACTION_BUTTONS_TEXT_GAP`、`textEndPadding()`、`actionAreaWidth` 状态与测量）、`.../commonMain/kotlin/chat/simplex/common/platform/PlatformTextField.kt`（`endPadding` expect 参数）、`.../desktopMain/kotlin/chat/simplex/common/platform/PlatformTextField.desktop.kt`、`.../androidMain/kotlin/chat/simplex/common/platform/PlatformTextField.android.kt`。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/ComposeTextEndPaddingTest.kt`（4 个用例：单按钮保持原 50dp、按钮行越宽留白越大、窄区域回退到最小值、结果稳定）；`./gradlew :common:compileKotlinDesktop`、`:common:compileDebugKotlinAndroid` 均通过；`./gradlew :common:desktopTest` 全套通过（49 个测试类、454 个用例、0 失败）。
  - 文档：`spec/client/compose.md`（Layout 的 PlatformTextField 与 Action area、源文件表）、`spec/impact.md`（四个源文件行）、`product/views/chat.md`（Compose Bar 的 Text field 行）、`plans/2026-11-17-compose-action-buttons-inset.md`。差异补丁见 `diff/0035-compose-action-buttons-inset.patch`。

- [x] 翻译功能三处问题：中文界面仍显示英文文案、除 AI 之外的所有翻译方式都失败、设置里多出一个「自定义」服务提供商
  - 原因一（文案）：`TranslationStrings.isZh()` 只读 `appLanguage` 偏好，偏好为 `null`（默认「跟随系统」）或字面量 `"system"` 时一律判为非中文，于是中文系统的用户看到的全是英文。
  - 原因二（必应）：代码走的是 `edge.microsoft.com/translate/auth` 取令牌 + `api-edge.cognitive.microsofttranslator.com/translate` 翻译的两步流程，而这两个端点在 2026 年已下线（实测 `/translate/auth` 直连与代理均返回 404），因此必应必然失败。
  - 原因三（百度）：请求固定用 `from=auto`，完全依赖百度自己的语种识别；识别错时百度会把原文原样返回，看起来「翻译了跟没翻译一样」。另外多行文本的 `trans_result[]` 原来被直接首尾拼接、丢了换行，空结果会被当成成功但译文为空。
  - 原因四（提供商）：`TranslationProvider.CUSTOM` 是「AI（OpenAI Responses）」的重复选项（同一个 `aiResponsesBody`/`parseAiResponsesResponse`，只是多一套 base URL/模型/密钥字段），属于多余的第五项。
  - 修复方法（文案）：新增 `expect val systemLanguageCode: String`（desktop/android 均为 `Locale.getDefault().language`），`TranslationStrings.effectiveLanguage()` 在偏好为空或 `"system"` 时回退到系统语言，`isZh()` 据此判断，中文界面恢复中文。完整的 27 语言覆盖没有做：moko-resources 只支持固定的 7 类资源、无法新增 `translation.xml`，而 `MR$strings.<clinit>` 已逼近 JVM 单方法 64 KiB 上限（实测余量约 6 条字符串），新增文案必然 `Method too large`，已记入 `product/gaps.md` GAP-08 等官方拆分后再跟进。
  - 修复方法（必应）：改用免费 Edge 端点 `POST edge.microsoft.com/translate/translatetext?from=&to=<code>`，请求体为裸 JSON 字符串数组 `["text"]`，无需令牌；新增 `msLangCode()` 把中文映射成端点要求的 `zh-Hans`/`zh-Hant`，`bingAuthUrl` 与令牌流程整体删除。
  - 修复方法（百度）：新增 `detectLanguageOrNull()`（脚本识别，拉丁字母返回 `null`），百度请求在脚本明确时把 `from` 显式设为识别结果（`ja→jp`、`ko→kor` 等仍走 `baiduLangCode`），拉丁文本仍用 `auto`；`trans_result[]` 改为按行用换行符拼接，空结果返回 `ERROR` 而不是空译文。
  - 修复方法（提供商）：删除 `TranslationProvider.CUSTOM`（枚举、`isConfigured`/`translateNow` 分支、设置页三个输入框、`TranslationConfig.customBaseUrl/customModel`、`TranslationSecrets.customApiKey` 及相关文案）。配置用 `ignoreUnknownKeys` 解析，旧配置里残留的 `custom*` 字段会被忽略，不需要迁移。
  - 改动文件：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/platform/AppCommon.kt`（`expect val systemLanguageCode`）、`.../desktopMain/.../platform/AppCommon.desktop.kt` 与 `.../androidMain/.../platform/AppCommon.android.kt`（actual）、`.../translation/TranslationStrings.kt`；`.../translation/TranslationApi.kt`（`bingTranslateUrl`/`msLangCode`/`bingTranslateBody`/`baiduTranslateUrl`/`parseBaiduResponse`）、`.../translation/TranslationLang.kt`（`detectLanguageOrNull`）、`.../translation/TranslationService.kt`（必应/百度分支，删除 CUSTOM）、`.../translation/TranslationModels.kt`、`.../views/usersettings/TranslationSettingsView.kt`。
  - 测试：`apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/TranslationApiTest.kt` 22 → 28 个用例（必应新端点的 URL 与请求体、`msLangCode`、百度显式 `from` 与 `auto` 回退、`detectLanguageOrNull`、多行拼接、空结果报错），`./gradlew :common:desktopTest --tests "chat.simplex.app.TranslationApiTest"` 28/28 通过，`./gradlew :common:compileKotlinDesktop` 与 `:common:compileDebugKotlinAndroid` 均编译通过。
  - 未改核心与 `AppSettings`，未新增 MR 字符串，未新增偏好字段。
  - 文档：`spec/client/translation.md`（提供商表、必然/百度请求说明、语言检测）、`spec/state.md`（§5 翻译配置字段）、`spec/architecture.md`（`systemLanguageCode` expect 与其行号）、`product/views/settings.md`、`product/rules.md`（RULE-31 提供商列表）、`product/gaps.md`（GAP-08）、`plans/2026-11-04-translation-provider-fixes.md`。

- [x] 桌面端分发包启动即崩：`UnsatisfiedLinkError: Can't load library: .../lib/app/resources/libapp-lib.so`
  - 原因：`desktop/build.gradle.kts` 把 `appResourcesRootDir` 指到 `apps/multiplatform/build/links`，但仓库里没有任何任务为 Linux/macOS 填充这个目录（`cmakeBuildAndCopy` 只把 Windows DLL 复制进 `build/links/windows-x64`）。`libapp-lib.so` 及其依赖的 `libsimplex.so`、`libHS*.so` 只存在于 `common/src/commonMain/cpp/desktop/libs/<platform>`，于是 jpackage 打出的 `release/main/app/simplex/lib/app/resources` 是空目录，`Main.initHaskell()` 用 `compose.application.resources.dir` 拼路径 `System.load(...)` 时必然失败。Compose 只认 `appResourcesRootDir` 下的平台子目录（`linux-x64`、`linux-arm64`、`macos-x64`、`macos-arm64`、`windows-x64`、`windows-arm64`）。
  - 修复方法：新增 `stageCoreLibs` 任务（`desktop/build.gradle.kts`），按宿主 OS/架构在 `build/links/<compose 平台名>` 建立到 `cpp/desktop/libs/<源码平台名>` 的符号链接（失败则退化为复制 `*.so*`/`*.dylib`/`*.dll`；若目标已是真实目录则用 `DuplicatesStrategy.EXCLUDE` 补齐，避免破坏 Windows 已有 DLL）；源目录缺失时直接 `GradleException` 并在消息里说明后果与先构建核心的方法，避免再打出启动即崩的包；任务设 `outputs.upToDateWhen { false }`，并挂到 `prepareAppResources`、`run`、`runDistributable` 之前。
  - 改动文件：`apps/multiplatform/desktop/build.gradle.kts`（新增 `import java.nio.file.Files` 与 `stageCoreLibs` 任务，237–309 行）。
  - 验证：删掉手工软链接与旧 `release/main` 后 `./gradlew :desktop:createDistributable` 成功，`release/main/app/simplex/lib/app/resources` 出现 164 个文件（含 `libapp-lib.so` 26088 字节、`libsimplex.so` 56 MB），直接运行 `bin/simplex` 窗口正常启动并持续运行（此前同一命令在 `MainKt.initHaskell(Main.kt:56)` 抛 `UnsatisfiedLinkError`）。
  - 说明：构建产物目录 `release/`、`build/links/` 都是生成物，不入库；未改 Kotlin 源码、未改核心，也未新增偏好字段。
  - 文档：`apps/multiplatform/README.md`（桌面分发包说明）、`spec/architecture.md`（`:desktop` 模块新增 `stageCoreLibs` 与 `initHaskell` 的资源加载路径）、`plans/2026-11-04-desktop-packaging-native-libs.md`。

- [x] 翻译方向不明确：收到别人消息时也套用「翻译为」下拉，英文原文 + 目标 en 时必应原样返回，看起来像「只显示原文」
  - 原因：`translateChatItem()` 与 `autoTranslateVisible()` 的默认目标语言都是 `translationConfig.targetLang`，同一个下拉同时承担「收到的消息译成什么」和「输入框里的内容译成什么」两种语义。默认 `targetLang` 是 `"en"`，于是英文消息被翻成英文——服务商返回原文，用户看到的就是「没翻译」。真正的目标语言应该由方向决定：收到的消息跟随界面语言，输入框跟随设置。
  - 修复方法：新增纯函数 `translationLangForUiLanguage(uiLanguage)`（`TranslationLang.kt`），把界面语言码映射到翻译语言码：`zh-CN`/`zh-TW`/`zh-HK`→`zh`、`pt-BR`→`pt`、`in`→`id`、`iw`→`he`，其余带地区的码取主语言（`en-GB`→`en`、`de_DE`→`de`），界面语言没有对应翻译语言时（如 `bg`）回退 `en`；`TranslationStrings.effectiveLanguage()` 由 `private` 改为 `internal`，新增 `TranslationService.incomingTargetLang()` 组合二者。
  - 生效范围：`translateChatItem()`（右键/长按翻译）与 `autoTranslateVisible()`（自动翻译）的默认目标语言改为 `incomingTargetLang()`，因此气泡下的译文、自动翻译、右键翻译都跟随界面语言；`translateTextNow()`（输入框翻译键）仍用 `translationConfig.targetLang`，长按菜单的临时语言选择不受影响。
  - 文案：设置项 `TranslationStrings.targetLanguage`（"Translate to"/"翻译为"）改为 `composeTargetLanguage`（"Translate typed text to"/"输入框内容翻译为"），并在该行下增加说明 `incomingFollowsInterface(界面语言名)`，明确「收到的消息固定翻译成界面语言，要改请去外观 → 语言」。
  - 改动文件：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/translation/TranslationLang.kt`（`translationLangForUiLanguage` + `uiAliases`）、`.../translation/TranslationService.kt`（`incomingTargetLang()` 与两个默认值）、`.../translation/TranslationStrings.kt`（`effectiveLanguage` 可见性、`composeTargetLanguage`、`incomingFollowsInterface`）、`.../translation/TranslationModels.kt`（`targetLang` 注释）、`.../views/usersettings/TranslationSettingsView.kt`（下拉标题与脚注）。
  - 测试：`TranslationApiTest.testTranslationLangForUiLanguage`（null/空/`system`/大小写/地区后缀/下划线/`zh-*`/`pt-BR`/`in`/`iw`/无对应语言回退），`./gradlew :common:desktopTest --tests "chat.simplex.app.TranslationApiTest"` 29/29 通过，`:common:compileKotlinDesktop` 与 `:common:compileDebugKotlinAndroid` 均通过。
  - 兼容性：未改核心与 `AppSettings`，未新增偏好字段（`targetLang` 语义收窄但没有改名，旧配置照常解析），未新增 MR 字符串。
  - 文档：`spec/client/translation.md`（入口表新增「收到的消息」行、配置字段、`incomingTargetLang()`、§7 语言方向、§8/§9）、`spec/state.md`（§5 `targetLang` 说明）、`product/views/settings.md`（设置项改名与语义）、`plans/2026-11-04-translation-language-direction.md`。

- [x] 彩虹模式：聊天页面里的气泡颜色不变色，只有自定义主题页面的预览会变色
  - 原因：`SimpleXThemeOverride` 只把原始配色交给 `MaterialTheme` / `LocalAppColors`，完全没有套用彩虹相位；而聊天页面整体就包在它里面（`ChatView.kt` 用 `SimpleXThemeOverride(overrides ?: CurrentColors...)` 包住整个会话），所以设置页的色块会变色，真正进入聊天后气泡与界面色都不刷新。
  - 附带问题：`rememberRainbowPhase()` 原来每个调用点各起一个计时器；`MarkdownText` 的默认文字色也调用它，于是聊天里每条消息都会各开一个协程，既不必要又会互相不同步，也与“手机端主页卡顿”有关。
  - 修复方法：相位改为由 `SimpleXTheme` 统一提供——新增 `LocalRainbowPhase`（`compositionLocalOf { 0f }`），`SimpleXTheme` 里原来那个计时器改名为 `rememberRainbowPhaseTimer()`（内部函数，只此一处运行计时器），并把结果通过 `LocalRainbowPhase` 下发；`rememberRainbowPhase()` 变成只读该 CompositionLocal，不再起计时器。
  - `SimpleXThemeOverride` 现在同样读取相位，并用 `rainbowColors` / `rainbowAppColors` 换算出本屏的 `displayedColors` / `displayedAppColors` 后再交给 `MaterialTheme` 与 `LocalAppColors`，因此会话页的界面色与气泡会像设置页预览一样实时循环；它仍然只改“显示”，不改每聊天的主题与已保存的 `ThemeOverrides`。
  - 改动文件：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/ui/theme/Rainbow.kt`（新增 `LocalRainbowPhase`、`rememberRainbowPhaseTimer`，`rememberRainbowPhase` 改为读 CompositionLocal）、`.../ui/theme/Theme.kt`（`SimpleXTheme` 下发相位，`SimpleXThemeOverride` 套用相位）。
  - 兼容性：纯显示层修复，未改核心、未新增偏好或 `AppSettings` 字段，也不改变任何已保存颜色。
  - 文档：`spec/services/theme.md`（Rainbow mode 表格新增 `LocalRainbowPhase` / `rememberRainbowPhaseTimer`，并说明相位必须来自唯一计时器、`SimpleXThemeOverride` 也套用相位）、`product/rules.md`（RULE-29 第 2、6 条与 Enforcement 更新）、`product/concepts.md`（PC45 源文件）、`spec/impact.md`（`Theme.kt`、`Rainbow.kt` 行）、`plans/2026-11-03-fix-rainbow-in-chat.md`。
  - 测试：`./gradlew :common:desktopTest` 全部通过（25 个测试类、179 个用例无失败），`./gradlew :common:compileDebugKotlinAndroid` 编译通过。差异补丁见 `diff/`。

- [x] 群成员连接率似乎忘记排除自己了，导致永远无法达到百分之一百
  - 原因：`groupMembersConnection` 原来写的是 `(members.count { it.ready } + if (currentMembership.ready) 1 else 0) to (members.size + 1)`。而 `GroupMember.ready` 等于 `activeConn?.connStatus == ConnStatus.Ready`，当前用户自己的 `GroupInfo.membership` 里通常没有 `activeConn`（连接信息只存在于成员列表的条目上，而成员列表里并不包含自己），所以分子里的 `+1` 永远是 0、分母里的 `+1` 却永远算上，比率就永远差一个人，最多只能到 `(N-1)/N`。
  - 修复方法：把「自己」从成员列表里先过滤掉（`members.filter { it.groupMemberId != currentMembership.groupMemberId }`，这样即使某个列表里包含了自己也不会重复计数），总数仍然把自己算进去（保持与标题里的 `N members` 一致），而自己是否有连接改为：有 `activeConn` 时按严格的 `ready` 判断，没有 `activeConn` 时按 `memberActive`（成员状态是否活跃）判断——客户端能读到成员列表本身就说明自己已经连上了，所以合理的群在全员联通时会显示 `N/N (100%)`。
  - 改动文件：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/chat/group/GroupChatInfoView.kt`（`groupMembersConnection` 及注释）；测试 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/GroupMembersConnectionRateTest.kt`。
  - 未改核心与 `AppSettings`，未新增字符串；群聊列表里的圆点与群信息页共用同一个函数，因此两处结果必然一致。
  - 文档：`product/rules.md`（RULE-21 第 2 条）、`product/views/group-info.md`（Connection rate 行）、`spec/client/chat-view.md`（§8 成员列表）、`plans/2026-10-22-fix-group-rate-self.md`。
  - 测试：`GroupMembersConnectionRateTest` 扩充到 13 个用例（成员使用不同 `groupMemberId`；新增「自己只被计一次」「自己不活跃时不算已连接」「达到 100%」等），`./gradlew :common:desktopTest` 全部通过（13/13，全部 17 个测试类无失败）。差异补丁见 `diff/`。

- [x] 点的显示有时候和联系人页面里显示的连接状态不一致
  - 原因：同一个连接的状态在两个地方来自不同的数据源。圆点（主页列表、私聊标题、群成员列表）读的是 `connectionSubStatus(conn, chatModel.connectionSubStatuses)`（事件缓存，其次才是上次拉取的 `ConnectionStats.subStatus`）；而联系人页面的「服务器 → 网络状态」行读的是 `chatModel.chatSubStatus`——这个状态只在「打开某个聊天」或「收到属于当前打开聊天的订阅事件」时才会被写入，聊天关闭时还会被清空，与页面上显示的那个连接并不对应；群成员信息页又读自己临时拉取的 `cStats.subStatus`。三者来源不同，所以只要其中一处有值另一处没有（例如 `CR.ContactConnected` 只写了 `chatSubStatus` 而没写逐连接缓存），显示就会不一致。
  - 修复方法：新增统一解析器 `ChatModel.connectionStatus(conn)`（内部是纯函数 `connectionStatus(conn, liveStatuses, openChatAgentConnId, openChatStatus)`），优先级为「事件里该连接的最新状态 → 该连接上次拉取的 `ConnectionStats.subStatus` → 当前打开聊天的状态（且仅当 `conn.agentConnId == chatAgentConnId`，避免串到别的聊天）」。主页列表、私聊标题、群成员列表、联系人信息页、群成员信息页全部改为读它；后两者保留自己的 `cStats.subStatus` 仅作为解析器还未知时的兜底。
  - 改动文件：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/model/ChatModel.kt`（`ChatModel.connectionStatus` + 纯函数）、`.../views/chat/ChatView.kt`（`ChatInfoToolbarTitle`）、`.../views/chat/ChatInfoView.kt`（联系人页网络状态行）、`.../views/chat/group/GroupChatInfoView.kt`（`MemberRow`）、`.../views/chat/group/GroupMemberInfoView.kt`（成员信息页网络状态行）、`.../views/chatlist/ChatPreviewView.kt`（`chatPreviewTitle`）。
  - 未改核心、未新增字符串、未新增偏好或 `AppSettings` 字段；状态仍是会话内的内存缓存，不落盘。
  - 文档：`product/rules.md`（RULE-22 新增「全应用统一状态源」条款及条目）、`product/views/contact-info.md`、`product/views/chat.md`、`product/concepts.md`（PC38）、`spec/state.md`、`spec/client/chat-view.md`、`spec/client/chat-list.md`、`spec/impact.md`、`plans/2026-10-22-fix-status-dot-source.md`。
  - 测试：扩充 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/ConnectionSubStatusTest.kt` 到 12 个用例（新增「能取到当前打开聊天的状态」「不会把别的聊天的状态拿来用」「没有连接时忽略打开聊天的状态」「事件状态优先于打开聊天的状态」「`ConnectionStats` 优先于打开聊天的状态」），`./gradlew :common:desktopTest` 全部通过（12/12，全部 17 个测试类无失败）。差异补丁见 `diff/`。

- [x] 程序刚启动的时候连线连接状态的那个点不会显示，需要手动点进去一次才行
  - 原因：客户端的连接状态只有两个来源——① 核心的 `CEvtSubscriptionStatus` 事件（只在服务器的订阅状态**发生变化**时才发；启动时已经连上的连接没有任何变化，因此不会发事件）；② `apiContactInfo` 返回的 `ConnectionStats.subStatus`（以前只有在打开聊天 `ChatView` 或打开信息页时才会去拉）。所以刚启动时逐连接状态表是空的、也没有任何连接拉过 stats，解析器对每个连接都返回 `null`，按「没有状态就不画点」的规则所有点都不显示；打开一次聊天后才会补上那一个连接。
  - 修复方法：新增纯函数 `chatsForConnectionStatus(chats, requested, statusKnown)` 筛选出「联系人 ready && active、连接状态仍未知、本会话尚未请求过该 `agentConnId`」的私聊；在 `ChatListView` 里用一个 `LaunchedEffect`（依赖私聊 id 列表）把这些连接的 `agentConnId` 记进 `ChatModel.connectionStatusRequested`，然后在 `withBGApi` 中逐个调用 `apiContactInfo`（与打开聊天时完全相同的一次调用，保证数值同源），结果用 `ChatsContext.updateContactConnectionStats` 写入模型，解析器即可通过 `Connection.connectionStats.subStatus` 读到。请求异常会被 try/catch 记录并吞掉（例如联系人已被删除），该连接本会话不再重试，点保持隐藏。
  - 改动文件：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/model/ChatModel.kt`（`connectionStatusRequested`、`chatsForConnectionStatus`）、`.../views/chatlist/ChatListView.kt`（后台预取）。
  - 未改核心、未新增字符串/偏好/`AppSettings` 字段，仍是会话内内存状态，不落盘；订阅事件到来时仍会覆盖这些值。
  - 范围说明：只对私聊连接做预取（每个联系人本会话最多一次）。群成员的圆点仍需等订阅事件或打开该成员信息页，因为按成员逐个请求在大群里会是一次打开就几十上百次调用；如果之后需要，可在这个基础上再加按群成员的懒加载。
  - 文档：`product/rules.md`（RULE-22 新增第 5 条「状态本会话只请求一次且在后台」）、`product/views/chat-list.md`、`product/concepts.md`（PC38）、`spec/client/chat-list.md`（Connection Status Dot）、`spec/state.md`（`connectionStatusRequested`）、`spec/impact.md`、`plans/2026-10-22-fix-status-dot-startup.md`。
  - 测试：新增 `apps/multiplatform/common/src/commonTest/kotlin/chat/simplex/app/ConnectionStatusPrefetchTest.kt`（9 个用例：需要预取的私聊／状态已知／已请求过／无连接／未 ready／未 active／群聊／混合场景只返回待请求的／每个连接都参与判断），`./gradlew :common:desktopTest` 全部通过（9/9，全部 18 个测试类共 107 个用例无失败）。差异补丁见 `diff/`。

- [ ] 好像有性能问题，在主页滚动列表会很卡

- [x] 升级到官方 7.1.2（在保留全部特色功能的前提下变基）
  - **已完成（2026-11-09，基于 7.1.2）**：把原先基于 7.0.4 的 34 个提交整体变基到官方 `v7.1.2`，逐个提交解决冲突，最终 34 个提交全部落在 7.1.2 之上，特色功能一项没丢。
  - 上游 7.1.x 的主要变化与对应处理：① 界面字符串资源目录由 `common/src/commonMain/resources/MR/` 迁到 `common/src/commonMain/moko-resources/`（moko-resources 0.27.1），文档里的旧路径已同步；② 0.27 的 `MR.strings` / `MR.images` 条目改成扩展属性，`import chat.simplex.res.MR` 不再暴露它们，本仓库新增或改动的 4 个文件改用 `import chat.simplex.res.*`（`MessagePreviewView.kt`、`SubscriptionStatusDot.kt`、`TranslationSettingsView.kt`、`CopiedQuoteTest.kt`）；③ 官方新增「终端聊天布局」概念占用 PC32，本仓库原有 PC32–PC46 顺延为 PC33–PC47，`PC1 through PC…` 的范围写法统一为 `PC1 through PC47`（`product/concepts.md`、`spec/impact.md`、`spec/README.md`、`spec/client/*.md` 同步）；④ 官方把消息元信息布局重构成 `ItemWithMeta(meta = …)`、成员列表搜索改成 `showMemberSearch`、`ComposeState` 新增 `sendIncognito`，本仓库的译文行、成员列表折叠、翻译输入状态都按新结构重新接入。
  - 已知限制：`product/gaps.md` 的 GAP-11（翻译文案不走 MR 资源）原本是 moko 0.23 的单方法 64KB 上限所迫，0.27 已把字符串拆成多个分组类，该限制不再成立；现有 `TranslationStrings` 只是历史实现，后续可选迁移到 MR。
  - 测试：`./gradlew :common:desktopTest` 全部通过（436 个用例、0 失败），`:common:compileKotlinDesktop` 与 `:common:compileDebugKotlinAndroid` 均编译通过。
  - 差异补丁：`diff/0000-todo-list.patch` 负责创建 `TODO.md`，`diff/0001`–`diff/0028` 仍是每项功能一个补丁，本条目见 `diff/0029-upgrade-to-7.1.2.patch`，全部按 7.1.2 基线重新生成。除 0000 以外的每个补丁按「上一个补丁对应的提交 → 本提交」生成（`git diff <上一补丁提交> <本提交> -- . ':(exclude)diff'`），因此夹在功能提交之间的纯 TODO 记录提交会并入紧随其后的那个补丁，保证从纯净 `v7.1.2` 顺序 `git apply` 能完整复现：已验证 30 个补丁按序全部应用成功，除 `diff/` 目录自身外，文件树与 `Jim` 完全一致。

- [x] 桌面核心库按版本安装，并修复打包应用启动即崩溃
  - **已完成（2026-11-09）**：`common/src/commonMain/cpp/desktop/libs/` 是不入库的预编译目录，之前留着 7.0.4 时期的 `libHSsimplexmq-7.0.0.6`，7.1.2 客户端解析 `usersList` 会失败。新增 `scripts/desktop/fetch-core-libs.sh`：按 `gradle.properties` 的 `desktop.version_name` 从官方桌面发行包提取同版本核心库（当前 `libHSsimplexmq-7.1.0.17`，169 个文件）并保留本地 `libapp-lib.so`。
  - 装上 7.1.2 核心后应用在首帧崩溃：`SIGSEGV ... libHSzstd ... ZSTD_freeDDict+0x11`。原因是 GHC RTS 以 `RTLD_GLOBAL` 打开核心库，`libHSzstd` 导出了 268 个 `ZSTD_`/`ZDICT_` 符号，Mesa 的 `libgallium` 调用被解析到这份实现上（`libskiko` 本身不依赖 zstd）。`LD_PRELOAD` 真正的 `libzstd.so.1` 即可解决。
  - 因为 jpackage 的 `bin/simplex` 是原生启动器、`simplex.cfg` 只能带 JVM 参数，改为在 `createDistributable` 后处理里把 `libzstd.so.1` 复制进 `lib/app` 并在应用根目录生成 `simplex` 包装脚本（`LD_PRELOAD` 后 exec `bin/simplex`）。启动入口用 `release/main/app/simplex/simplex`。
  - 文档：`README.md`、`spec/architecture.md`、`plans/2026-11-09-desktop-core-libs-and-zstd-preload.md`；本条目见 `diff/0030-desktop-core-libs-and-zstd-preload.patch`。

- [x] 安卓核心库按版本安装，修复 7.1.2 链接失败
  - **已完成（2026-11-10）**：`:android:buildCMakeRelWithDebInfo[arm64-v8a]` 与 `[armeabi-v7a]` 在链接 `libapp-lib.so` 时失败，报 `undefined symbol: chat_parse_badge_code`、`chat_resize_image_uri`、`chat_resize_image`、`chat_resize_image_fd_uri`、`chat_resize_image_fd`。原因是 `common/src/commonMain/cpp/android/libs/` 为不入库的预编译目录，里面仍是 7.0.4 时期的核心（`simplex-chat-7.0.0.12`），而 7.1.2 的 `simplex-api.c` 已引用这些新增的 `chat_*` 导出；Haskell 侧 `src/Simplex/Chat/Mobile.hs` 在 7.1.2 已导出它们，`v7.1.2..HEAD` 对 `src/` 与 cabal 无改动，因此替换官方 7.1.2 原生库即可，无需改核心。
  - 新增 `scripts/android/fetch-core-libs.sh`：按 `gradle.properties` 的 `android.version_name` 从官方 Android 发行包（`simplex-aarch64.apk` / `simplex-armv7a.apk`）提取 `libsimplex.so` 与 `libsupport.so` 到 `libs/<abi>/`，下载缓存在 `apps/multiplatform/build/dl/core-<version>-android/`；当前安装的是 `simplex-chat-7.1.2.0`。
  - 验证：脚本运行后两个 ABI 均报告 `simplex-chat-7.1.2.0`，复制出的库与成功构建所用文件 SHA-256 一致；`./gradlew :android:assembleFossDebug` 通过（`BUILD SUCCESSFUL in 4m 38s`，产出 `android-foss-arm64-v8a-debug.apk` 与 `android-foss-armeabi-v7a-debug.apk`，APK 内 `libsimplex.so` 为 7.1.2 大小）。
  - 文档：`apps/multiplatform/README.md` 的构建命令新增说明；本条目见 `diff/0031-android-core-libs-per-version.patch`。

- [x] 修复译文行在经典气泡与 7.1.2 扁平聊天布局中重叠、时间戳错位
  - **已完成（2026-11-10，基于 7.1.2）**：7.1.2 把消息元信息重构成 `ItemWithMeta(meta = …)` 后，译文行被留在 `Box(BottomEnd)` 内、成了正文 `Column` 的兄弟节点，于是译文与最后一行文字重叠，时间/表情也被 `TerminalMetaLayout`/`bubbleMeta()` 对齐到译文上；同时译文仍用固定的 `lineHeight = 22.sp`，在 7.1.2 随字号缩放的 `chatTextStyle` 下多行译文行高不足而叠字，扁平布局也从未按 `CHAT_ITEM_TEXT_PADDING` 对齐。
  - 修复：`FramedItemView` 把 `ItemWithMeta` 与译文行放进同一个外层 `Column`，译文始终位于整行（原文 + 时间/表情）下方。经典气泡因此重新包住译文，时间回到原文最后一行；扁平布局由 `TerminalMetaLayout` 只测量原文，时间/表情留在原文行，译文在下方按文本边距对齐。译文样式改为 `chatTextStyle(body1.fontSize, secondary)` 合并，并保留气泡尾巴的缩进；未改翻译服务、偏好、核心与协议。
  - 改动文件：`apps/multiplatform/common/src/commonMain/kotlin/chat/simplex/common/views/chat/item/FramedItemView.kt`（`FramedItemView` 的布局、`Content` 抽取、`TranslationUnderBubble` 的样式与内边距）。
  - 文档：`spec/client/chat-view.md`、`spec/client/translation.md`、`spec/impact.md`、`product/views/chat.md`、`product/README.md`、`product/concepts.md`、`product/rules.md`（RULE-31 第 4 条）、`plans/2026-11-10-translation-chat-layout-fix.md`。
  - 测试：`./gradlew :common:compileKotlinDesktop` 通过；`./gradlew :common:desktopTest` 全套通过（含 BubbleLayoutTest、PriorityLayoutTest、TerminalMetaLayoutTest、TerminalMarkdownGapsTest、TerminalMetaCopyTest、TerminalChatItemRowTest）；另用一次性渲染探针在经典/扁平预览中确认时间戳留在原文行、译文在下一行且不重叠（探针已删除；桌面测试环境缺 Linux 核心库，DONE 状态无法在测试中渲染）。
  - 差异补丁：`diff/0032-translation-chat-layout.patch`。

- [x] 升级到官方 7.1.4（在保留全部特色功能的前提下变基）
  - **已完成（2026-11-16，基于 7.1.4）**：把基于 7.1.2 的 38 个提交整体变基到官方最新正式版 `v7.1.4`（2026-11-14 发布，android 397 / desktop 175），逐提交重放，38 个提交全部保留。仅 2 处冲突，都在 `moko-resources/base/strings.xml` 末尾：本仓库「发送/换行键」与「收藏置顶」的新增文案恰好与官方新增的 `v7_1_4_security_audit*` 相邻，按「两边都保留」解决；其余 220 个官方改动文件由 Git 自动合并，特色功能涉及的 153 个文件一个没少。
  - 上游 7.1.3/7.1.4 的主要变化与对应处理：① 核心升到 `7.1.3.0`/`7.1.4.0`，`cabal.project` 的 simplexmq pin 由 `c1830fb2` 升到 `fdbcb24d`；本仓库不改核心与协议，直接跟随。② 客户端内部 API 有调整：`ContactUserPreferences.toPreferences()` 被移除、`allowFeatureToContact` 改用 `contact.userPreferences`，`peerTypeIcon()` 增加 `person` 参数，`addPresetChatTags` 移入 `addChat`；本仓库的译文行、成员列表折叠、连接状态圆点都没有引用被移除的接口，无需改动。③ 官方新增的 `CONN DUPLICATE` 连接错误提示、服务器测试失败详情、v7.1.4 安全审计「What's new」等全部保留。
  - 版本与原生核心：`gradle.properties` 的 android `7.1.4`/`397`、desktop `7.1.4`/`175` 随上游生效；`scripts/desktop/fetch-core-libs.sh` 与 `scripts/android/fetch-core-libs.sh` 按新版本重抓，桌面装入 168 个库（`libHSsimplexmq-7.1.0.18`），安卓 arm64-v8a 与 armeabi-v7a 均为 `simplex-chat-7.1.4.0`。
  - 验证：`./gradlew :common:compileKotlinDesktop`、`:common:compileDebugKotlinAndroid` 通过；`:common:desktopTest` 全套 47 个测试类、438 个用例、0 失败；`:android:assembleFossDebug` 通过（1m26s），产出 `android-foss-arm64-v8a-debug.apk` 与 `android-foss-armeabi-v7a-debug.apk`，两者内嵌的 `libsimplex.so` 均为 `simplex-chat-7.1.4.0`。
  - 差异补丁：`diff/0000`–`diff/0033` 已按 v7.1.4 基线重新生成（0000 仍负责创建 `TODO.md`，0001–0032 对应各功能提交，本条目为 `diff/0033-upgrade-to-7.1.4.patch`），生成与校验方式同 7.1.2 升级记录：从纯净 `v7.1.4` 顺序 `git apply` 全部补丁后，除 `diff/` 自身外文件树与本分支一致。

- [x] 升级到官方 7.1.6（在保留全部特色功能的前提下变基）
  - **已完成（2026-12-02，基于 7.1.6）**：把基于 7.1.4 的 52 个提交整体变基到官方最新正式版 `v7.1.6`（android 401 / desktop 177 / ios 374），逐提交重放，52 个提交全部保留。冲突 8 处：`moko-resources/base/strings.xml` 3 次（本分支新增的发送/换行键、收藏置顶、存储、时间制式文案与官方 `v7_1_4_security_audit*` 相邻，按「采用官方原文 + 追加本分支新键」解决）；`ChatInfoImage.kt`、`ChatInfoView.kt`、`GroupChatInfoView.kt`、`GroupMemberInfoView.kt` 4 个头像文件（上游 7.1.6 给头像加了 `size` + `centeredIn` 布局，本分支加了 `onClick`，两边参数并存）；`ChatView.kt` 2 次与 `ChatItemView.kt`（上游 `ed9e9fe95` 移除了 `developerTools` 参数并把完整性错误改为列表层 `hiddenInChat` 隐藏，本分支的 `selectionAnchor`、`SpecialItemDropdownMenu` 保留，`developerTools` 随上游丢弃）；`spec/client/chat-view.md` 3 处（以上游新版为底，重新附加译文行说明）。
  - 上游 7.1.5/7.1.6 的主要变化与对应处理：① 核心升到 `7.1.5.0`/`7.1.6.0`，本仓库不改核心与协议，直接跟随。② skiko 由 `0.9.4.2` 升到 `0.9.24`（`build.gradle.kts` 的 `resolutionStrategy`），这是本机 `:common:desktopTest` 渲染类测试在沙箱内失败的原因（`~/.skiko` 只读，新版无法解压 native 库），不是变基回归。③ 官方新增的扁平布局、头像点击区域、隐藏完整性错误、VLC 媒体本地播放、全屏图片缩放平移、`.simplex` 名称等全部保留。
  - 版本与原生核心：`gradle.properties` 的 android `7.1.6`/`401`、desktop `7.1.6`/`177` 随上游生效；`scripts/desktop/fetch-core-libs.sh` 与 `scripts/android/fetch-core-libs.sh` 需按新版本重抓（脚本按 `gradle.properties` 自动取版本，本次未重新下载原生库，仅代码变基）。
  - 验证：`./gradlew :common:compileKotlinDesktop`（4m37s）与 `:common:compileDebugKotlinAndroid`（3m22s）通过；`:common:desktopTest` 506 个用例中 2 个失败，均非回归——`TerminalChatItemRowTest.textWithoutAvatarTakesNoGap` 在纯净 `v7.1.6` 上同样失败（上游自身问题，expected 22 but was 25），`FallbackFontTest.textIsLaidOutWhenTheOnlyFallbackFontIsBitmap` 是 fork 子 JVM 未继承 `skiko.library.path`（沙箱 `~/.skiko` 只读）导致的环境问题；其余 504 个通过。功能文件集 341 个与旧基线完全一致，无冲突标记残留。
  - 差异补丁：`diff/` 已按 v7.1.6 基线重新生成（`bash diff/regen.sh --features`），23 个功能补丁全部能干净 `git apply` 到纯净 `v7.1.6`，`all-features.patch` 应用后与 `Jim` 分支零差异（文件模式也一致），无符号链接/子模块/本机绝对路径污染。`diff/regen.sh` 与 `diff/compile-check.sh` 的默认基线已改为 `v7.1.6`。

- [x] 升级到官方 7.1.7（在保留全部特色功能的前提下变基）
  - **已完成（2026-12-07，基于 7.1.7）**：把基于 7.1.6 的 53 个提交整体变基到官方最新正式版 `v7.1.7`（android 403 / desktop 178 / ios 376），逐提交重放，53 个提交全部保留，零内容冲突。上游 7.1.7 只有 4 个提交、13 个文件，且与本分支改动仅 `moko-resources/base/strings.xml`（官方新增 `names_registered_at` 文案）与 `scripts/flatpak/chat.simplex.simplex.metainfo.xml`（官方新增 7.1.7 release 条目）两处路径重叠；两处均在不同区段，双方新增并存，无冲突标记。
  - 上游 7.1.7 的主要变化与对应处理：① 核心升到 `7.1.7.0`，`cabal.project` 的 simplexmq pin 随上游更新，本仓库不改核心与协议，直接跟随。② iOS 的 `UserAddressView.swift` 随上游移除名称开卖的倒计时与注册入口，`projest.pbxproj` 版本号升到 376；本分支不涉及这些界面，直接跟随。③ Android 的 `Cryptor.android.kt` 改用 `ProviderException`、`SetSimplexNameView.kt` 移除开卖倒计时并加入两个 `@Preview`、`SnapshotTest.kt` 新增两个预览场景与 4 张快照 PNG，全部随上游保留。④ 本分支的 22 个特色功能分支全部在 `v7.1.7` 上重建，功能文件集与旧基线逐一完全一致（SAME）。
  - 版本与原生核心：`gradle.properties` 的 android `7.1.7`/`403`、desktop `7.1.7`/`178` 随上游生效；原生核心库按脚本的 `gradle.properties` 自动取版本抓取。
  - 验证：变基后代码树与旧 Fork 的差异恰好是上游 13 个文件（79 插入 / 112 删除），无冲突标记、无未跟踪构建物；22 个 `feat/*` 分支的文件集与旧基线逐一相同。
  - 差异补丁：`diff/` 已按 v7.1.7 基线重新生成（`bash diff/regen.sh --features`），22 个功能补丁全部能干净 `git apply` 到纯净 `v7.1.7`，`all-features.patch` 应用后与 `Jim` 分支零差异（文件模式也一致），无符号链接/子模块/本机绝对路径污染。`diff/regen.sh` 与 `diff/compile-check.sh` 的默认基线已改为 `v7.1.7`。

- [x] 升级到官方 7.1.9（在保留全部特色功能的前提下变基）
  - **已完成（2026-12-16，基于 7.1.9）**：把基于 7.1.7 的 55 个提交整体变基到官方最新正式版 `v7.1.9`（android 407 / desktop 180 / ios 377），逐提交重放，55 个提交全部保留，零内容冲突。上游 `v7.1.7→v7.1.9` 共 5 个提交、98 个文件（新增 7.1.8 与 7.1.9 两个正式版）；与本分支改动重叠 40 个路径，但双方改动位于不同区段，Git 自动合并，无冲突标记。
  - 上游 7.1.8/7.1.9 的主要变化与对应处理：① 官方 7.1.8（android 405 / desktop 179 / ios 377）与 7.1.9（android 407 / desktop 180）的版本号与 `gradle.properties` 随上游生效。② 桌面端修复「Linux 下无 family 的 Web 字体导致挂起」（`Fontconfig.kt`、`Main.kt`、`FallbackFontTest.kt`、新增 `plans/2026-12-12-linux-font-without-family-hang.md`），本分支的 `initDesktopLaunchArgs` 调用与上游新增的 `rejectWebFonts(dataDir)` 并存。③ Play 构建隐藏「Buy in browser」与投资徽章（`BadgeStore.kt`、`BadgesChooseBadgeView.kt`）随上游保留。④ What's new 的「SimpleX 公共名称注册开放时间」逻辑与 29 种语言的本地化更新全部保留；本分支对 iOS 文件的 GitHub 链接批量替换保持不变。⑤ 重叠的 `moko-resources/base/strings.xml`、`zh-rCN/strings.xml` 采用「官方原文 + 保留本分支新增键」，`scripts/flatpak/chat.simplex.simplex.metainfo.xml` 同时保留官方 7.1.8/7.1.9 release 条目与本分支的仓库链接替换。
  - 版本与原生核心：`gradle.properties` 的 android `7.1.9`/`407`、desktop `7.1.9`/`180` 随上游生效；原生核心库按脚本的 `gradle.properties` 自动取版本抓取（本次仅代码变基，未重新下载原生库）。
  - 分支与验证：23 个 `feat/*` 分支全部在 `v7.1.9` 上重建（各分支文件集与 7.1.7 备份逐一完全一致），`Jim` 相对 7.1.7 备份的差异恰好是上游 98 个文件。`./gradlew :common:compileKotlinDesktop` 与 `:common:compileDebugKotlinAndroid` 分别单独编译通过（同时并行跑两者会因 2G Gradle 堆内存不足失败，属沙箱环境）；`:common:desktopTest` 508 个用例中 5 个失败，均非本次升级回归——`FallbackFontTest` 3 个是 fork 子 JVM 不继承 `skiko.library.path` 的环境限制，`TerminalChatItemRowTest.textWithoutAvatarTakesNoGap` 在纯净 `v7.1.9` 上同样失败（上游自身问题），`TerminalMetaCopyTest.ruleOnlyMessageAsWideAsCopy`（rule 96px vs copy 99px）在旧 7.1.7 Fork 上同样失败、纯净 `v7.1.9` 通过，是 Fork 既有行为与上游新测试的既有偏差；23 个功能补丁逐个 apply 到纯净 `v7.1.9` 并 `:common:compileKotlinDesktop`，全部 COMPILE-OK。
  - 差异补丁：`diff/` 已按 v7.1.9 基线重新生成（`bash diff/regen.sh --features`），23 个功能补丁全部能干净 `git apply` 到纯净 `v7.1.9`，`all-features.patch`（代码域）与 `project-bookkeeping.patch`（文档域）分别应用后与 `Jim` 分支零差异（文件模式也一致），无符号链接/子模块/本机绝对路径污染。`diff/regen.sh` 与 `diff/compile-check.sh` 的默认基线已改为 `v7.1.9`。

- [x] 升级到官方 7.1.10（在保留全部特色功能的前提下变基）
  - **已完成（2026-12-19，基于 7.1.10）**：把基于 7.1.9 的 56 个提交整体变基到官方最新正式版 `v7.1.10`（android 409 / desktop 181 / ios 379），逐提交重放，56 个提交全部保留，零内容冲突。上游 `v7.1.9→v7.1.10` 共 6 个提交、14 个文件；与本分支改动重叠 3 个路径（`simplex-chat.cabal` 的版本号与 homepage、`tests/ChatTests/Groups.hs` 的安装链接、`scripts/flatpak/chat.simplex.simplex.metainfo.xml` 新增的 7.1.10 release 条目），双方改动位于不同区段，Git 自动合并，无冲突标记。
  - 上游 7.1.10 的主要变化与对应处理：① 核心升到 `7.1.7.0`（`simplex-chat.cabal`），并修复群组/频道的消息投递与批处理问题（`src/Simplex/*`、`tests/ChatTests/Groups.hs`、`tests/MessageBatching.hs`），本仓库不改核心与协议，直接跟随。② iOS 分享扩展在锁定提示下关闭而非崩溃（`ShareModel.swift`），`project.pbxproj` 版本号升到 379，直接跟随。③ 版本号 `gradle.properties` 升到 android `7.1.10`/`409`、desktop `7.1.10`/`181`；flatpak metainfo 新增 7.1.10 release 条目并保留本分支的仓库链接替换。
  - 版本与原生核心：`gradle.properties` 的 android `7.1.10`/`409`、desktop `7.1.10`/`181` 随上游生效；原生核心库按脚本的 `gradle.properties` 自动取版本抓取（本次仅代码变基，未重新下载原生库）。
  - 分支与验证：23 个 `feat/*` 分支全部在 `v7.1.10` 上重建（各分支文件集与 7.1.9 备份逐一完全一致），`Jim` 相对 7.1.9 备份的差异恰好是上游 14 个文件。
  - 差异补丁：`diff/` 已按 v7.1.10 基线重新生成（`bash diff/regen.sh --features`），23 个功能补丁全部能干净 `git apply` 到纯净 `v7.1.10`，`all-features.patch`（代码域）与 `project-bookkeeping.patch`（文档域）分别应用后与 `Jim` 分支零差异（文件模式也一致），无符号链接/子模块/本机绝对路径污染。`diff/regen.sh` 与 `diff/compile-check.sh` 的默认基线已改为 `v7.1.10`。

## del:

none
