| 中文 | [EN](/docs/rfcs/2025-08-09-chat-widgets.md) |

# 聊天小部件（widgets）与活动

## 问题

短期问题是决定并在应用 UI 中实现对 bot 的支持。刚发布的 v6.4.3 已支持 bot 命令，但 Telegram bot 最常用的 UI 方式是内联按钮（inline buttons）。

它们实际上是简单的小部件：由多行按钮构成。虽然 Telegram 目前为 bot 提供了 web 应用，但无论对我们还是对 bot 拥有者，开发都复杂得多，而且其安全模型有很多问题。

内联按钮的"优点"：
- 对 bot 拥有者而言开发极其简单——它们只是一个带配置的二维按钮数组，按钮可以向 bot 发送可见或不可见消息，bot 可以随意更新按钮。
- 能实现相当高级的界面，带多层导航。
- 在应用中实现相对简单。

内联按钮的"缺点"：
- 视觉设计很差。
- 与完整的内联小部件相比非常受限。

更长期的问题是用户与 bot 之间、以及用户之间更高级的"活动"，可以包括：
- 投票，
- "doodles"（见 doodle.com），
- 更高级的 bot UI，
- 小游戏，
- 等等。

## 方案

"内联聊天小部件"这一通用 UX 模式可能同时解决上述两类问题。

内联聊天小部件的可能用例示例见 https://webxdc.org/apps/

web 应用/webxdc 的问题。
- JavaScript/Web 的二进制体积大，除非应用本身就是浏览器（这并非不可能），否则很难正当化，
- JavaScript 的安全模型复杂，
- 小部件体积很可能大于我们通常的消息大小（压缩后约 15kb），因此必须作为文件或以多条消息发送。

无论用什么技术实现小部件，都可能有两类小部件：
- Bot UI。这类小部件未必需要是"活动"（见下），因为与 bot 的聊天中滚动不多，但它们同样可以受益于被标记为"活跃"的方式。
- 用户发送的小部件。这种情况下小部件一旦发出便不可替换，但可以对事件作出反应，无论事件来自发送者还是接收者。此时小部件必须与"聊天活动"关联，这样在小部件活跃期间可以从会话的任意位置轻松发现和访问它，而不必滚动到它被启动的位置；并在其完成时向聊天中发布一条附加消息。

本 RFC 既描述小部件的安全与执行模型，也描述一种可能的实现方式。

## 小部件安全与执行模型

小部件是由不受信任（或信任受限）的参与方发送到用户设备上的代码，因此不应被当作可信代码。

与其定义禁止小部件代码做什么，我们更应定义它能做什么、它的执行模型和生命周期。

在任何时刻，小部件拥有：
- 代码——固定的，不可更改。这对内联按钮 UI 似乎是限制，但若 bot 愿意，可以把按钮定义放进状态来绕过。
- 状态——可变的，可按下述方式更改。状态可以是除可执行代码之外的任何内容，可以按小部件代码允许的方式被事件更改——包括完全替换状态（这将允许完全替换内联按钮）。

小部件可以对用户和消息作出反应，如图所示。

![Widget events](/docs/rfcs/diagrams/2025-08-09-widget-state-machine.svg)

WL 代表"Widget Library"，详见下文。

对小部件事件/处理应施加以下限制：
- 只有用户事件（动作）可以触发发送消息，以防止同一小部件在聊天中的不同实例之间无限"对话"。
- 来自每个远端会话对方的消息中，只能有一条可以"发给小部件"以更新其状态。"发给小部件"指该事件消息通过共享消息 ID（聊天中所有对方都有）引用小部件所在的消息。若小部件已处理过一次状态更新，则在该用户动作被处理之前，它会忽略来自该对方的其他状态更新。
- 一旦用户对小部件执行了某些动作，此前发送过事件的相同参与者就可以继续发送事件。

该执行模型防止了小部件状态更新被多次请求的滥用。同时它允许所有必要的交互，包括 bot 对用户动作的 UI 更新、投票（每个用户只能发送一次投票事件）、以及必须轮流"走子"的双人或多人游戏——每个客户端都知道在收到所有方的走子之前不应发送任何事件，而其他各方也不会发送。

这带来了几个问题：
- 应由哪一层强制执行此执行模型。不能是小部件"代码"，因为那正是我们要防御的对象。可以是核心，也可以是小部件库，或两者。在小部件库中强制执行可能最有意义。
- 对直接会话，双方都可参与并发送"发给小部件"的消息事件。虽然每一方都有自己的小部件实例和状态，但在处理完事件后会达成一致状态（不一定相同，因为可以被编程为不同——游戏就是如此）。对群组，则可能需要两个选项：1. 任何参与方都可以参与（如 doodle 或投票）。2. 只有预定义的参与方（按群组成员 ID）可以参与。此模型适用于商业聊天：bot、客户和多个企业客服都可参与，但只有客户和 bot 与 UI 小部件交互。3. 最多允许一定数量的参与方参与，但事先不定是谁。此模型适用于可由一定数量成员加入的多人游戏，事先不定具体是谁。一旦加入，即被固定，必须轮流发送事件。
- 执行模型的另一个问题是访问客户端数据。一方面可用于改善用户体验；另一方面必须确保从客户端设备获得的数据可以参与视图计算，但不能参与发送消息的计算。曾有过数据污染（data tainting）的设想（把来自客户端设备的每一份数据都"污染"，任何涉及被污染数据的计算结果也被污染，被污染的消息不能发送），但若走这条路，必须在小部件代码之外强制执行，使 bot 代码无法移除"污染"。这类客户端数据可以是深色或浅色配色方案、用于本地化 UI 的应用与系统语言、时区、屏幕尺寸。让用户授权访问这些数据是个坏主意，因为即使授权，它仍可被用于对用户做指纹识别。

## 建议的实现模型

### 小部件编程语言

用 JavaScript 或任何传统语言都有问题：它们都是通用语言，无法被充分约束以确保遵守执行模型。数据污染的设想尤其难以实现。有一种语言可以做到所需的事：代码本身就是可分析、可清理、可在执行上受限的数据，且不受信任的代码无法"洗白"被污染的数据——Lisp。Lisp 的一个变体尤为突出——PicoLisp，因其简单、成熟且拥有非常高级的库。

虽然 [PicoLisp](https://picolisp.com/) 目前只能作为独立进程运行，但改为作为库执行是可行的。尽管它不是多线程的，这也并非必需：小部件执行可以排队，且 Lisp 执行环境将是无状态的——它接收小部件状态、参与状态（谁可参与、谁已发送事件——未在图中体现）和事件，计算出新状态、视图和可选的待发送消息，然后停止。此外，PicoLisp 可以被"加固"以防止崩溃、防止访问文件和传感器等——甚至在库代码中如此，而不仅在小部件代码中。

为达到所需的安全性，可能需要由 Lisp 库解释小部件代码，而该库又被 PicoLisp 解释；但也可能存在更高效的安全代码执行方法——例如可以分析表达式的一部分，然后决定是否在某些函数边界继续执行（例如那些可被递归调用的函数，以防小部件代码无限递归）。

这个"框架"/小部件库的设计还不够清晰，需要一些自底向上的探索。

### 小部件 UI 渲染

PicoLisp 有在 canvas、HTML 和 SVG 上渲染的库。

我们考虑过用 UI 库渲染 UI 原语而不让它们成为小部件代码的一部分。一个选项是 [Nuklear](https://immediate-mode-ui.github.io/Nuklear/)——自包含的 C 库，以平台无关的方式渲染带事件处理器的 UI 元素，无需任何特定平台适配器。它可以返回自己的命令或 OpenGL 指令，然后转换为位图。

更简单的选项——尤其为了尽快到达 MVP——似乎是把按钮和 UX 元素临时渲染为 SVG 或位图——待定（TBC）。

### 内联按钮小部件定义的可能示例

小部件函数定义：

```lisp
( de Activity (widget state) () # library code implementing activity from its definition
  # where
  # - widget a function without parameters evaluating to (render receive version), where:
  #   - render: function defined as '((state0) (...)), and evaluating to view medium,
  #             whatever we choose to use - e.g., SVG or bitmap, and any activity attributes
  #             (e.g., name, icon, enabled status, duration, etc.), e.g. as (view activity'),
  #             or maybe be as a single object value.
  #             Any user event/gesture handlers would be defined as part of this function,
  #             as they should be local to UI definition, and probably the event handlers
  #             would be required to return (state1 view message),
  #             where message can be NIL or it will be sent as visible message or invisible event.
  #   - receive: function defined as '((sender message state0) (...)) that will be
  #              invoked when message to widget is received, and evaluate to (state1 view)
  #   - ver: minimal library version that the activity requires to work
  #          (library would expose supported version range).
  # - state: the initial widget state, can be updated by event handlers and receive function
  # We don't explicitly include participants as parameter, they can be included in state.
)
```

内联按钮小部件：

```lisp
( Activity
    # ButtonGrid is a pre-defined widget function that returns:
    # - render: converts buttons state to view
    # - receive: simply replaces state with the message content, e.g. `((_sender message _state) message)`
    # - version: (version 1)
    # Bundling these things together results in better UX for widget developers, allowing us
    # (and widget developers) to supply a single pre-defined symbol that combines
    # rendering, message handling and required library version

    ButtonGrid

    # widget state is buttons, so they can be updated by bot in response to user actions
    ( ( ("Reply" (reply "message")) # visible reply message (replying to widget)
        ("Menu" (event ":menu")) # invisible message
        ("Help" (send "/help")) # visible message
      ) # a row of 3 buttons
      ( ("Site" (link "https://example.com))
        ("Call" (link "+447777777777"))
        ("Email" (link "info@example.com"))
        ("Connect" (link "https://smp5.simplex.im/a#abcd))
        ("Copy" (copy "text to copy))
      ) # a row of 5 buttons
    )
)
```

投票小部件：

```lisp
( Activity
    # Poll is a predefined widget function.
    # Note that the question and the poll options are part of the widget function,
    # so they cannot be changed via events.
    # Its receive function updates counts.
    ( Poll
        "Do you agree?" # could be NIL, to put question in widget's message text
        "Yes"
        "No"
    )

    # initial widget state is poll counts, questions could not be changed
    (0 0)
    # but we probably can just default missing counts to 0s,
    # so the initial state would be just () or NIL
    # Or we could even use variable arguments to allow omitting empty list as the initial state.
)
```

如果我们能证明这些函数（ButtonGrid、Poll）可以用 PicoLisp 通过该库实现、无需任何特殊技巧，既能作为示例使用，又能作为预定义功能提供，这就足以确认该框架做到了我们需要它做的事，并可用于更高级的场景。

另外，如上例所示，使用预定义函数的小部件可以非常简洁，因此它们不仅可以附加到文本消息，还可附加到图片、视频和链接预览。

甚至 `Activity` 本身也不必是小部件消息的一部分：我们可以把小部件代码当作传给 activity 的参数列表，于是投票可以简单如：

```lisp
((Poll "Do you agree?" "Yes" "No")) # the second absent parameter is interpreted as empty initial state
```

按钮矩阵则为：

```lisp
( ButtonGrid
  ( ( ("Reply" (reply "message"))
      ("Menu" (event ":menu"))
      ("Help" (send "/help"))
    )
    ( ("Site" (link "https://example.com))
      ("Call" (link "+447777777777"))
      ("Email" (link "info@example.com"))
      ("Connect" (link "https://smp5.simplex.im/a#abcd))
      ("Copy" (copy "text to copy))
    )
  )
)
```

其中按钮定义（第二个参数）就是初始状态，因此 bot 的消息可以完全替换它们。

这在某种意义上与 PicoLisp 自身的设计相似——三个核心类型都派生自单一根类型 cell；这里我们把两个不同的 UX 问题——bot UI 和用户活动（如投票）——通过同一个底层抽象来实现。
