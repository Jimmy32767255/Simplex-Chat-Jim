| 中文 | [EN](/docs/rfcs/2024-06-17-agent-stats-persistence.md) |

# agent 统计的持久化

## 问题

agent 中跟踪的状态/统计数据在应用重启后丢失，这给排查用户问题带来困难。

## 解决方案

在会话之间持久化统计数据。

应用的终端信号因平台而异 / 可能缺失（?）-> 因此周期性地持久化统计数据。

统计数据以 `<userId, server>` 为键，所以我们不想把它们存入明文文件以免本地泄露所使用的服务器 -> 持久化到加密数据库中。

还有几个相互独立的设计决策需要做出：
- 持久化到 chat 数据库还是 agent 数据库
  - 放 chat 的优点：
    - 数据库争用可能比 agent 少
  - 放 agent 的优点：
    - 没有不必要的来回，尤其当 agent 需要从过去的会话开始累计、并必须用过去的统计数据进行参数化时（见下文）
- agent 是从过去会话的统计继续累计，还是分开保存过去的数据、当前会话从零开始累计
  - 从过去会话累计的优点：
    - 统计更易维护——例如删除用户必须移除对应的键，如果过去的统计不保存在内存中，这会更麻烦
    - UI 更简单——只有总体统计，无需区分过去/当前会话（后端准备展示数据的逻辑也更少）
  - 从零累计的优点：
    - 启动逻辑更简单——无需从 agent 数据库恢复统计 / 从 chat 数据库传入初始统计
    - UI 中可以区分过去会话与当前会话的统计

### 选项 1 —— 持久化在 chat 数据库，agent 只跟踪当前会话

- chat 把统计存入如下表：

```sql
CREATE TABLE agent_stats(
  agent_stats_id INTEGER PRIMARY KEY, -- dummy id, there will only be one record
  past_stats TEXT, -- accumulated from previous sessions
  session_stats TEXT, -- current session
  past_started_at TEXT NOT NULL DEFAULT(datetime('now')), -- starting point of tracking stats, reset on stats reset
  session_started_at TEXT NOT NULL DEFAULT(datetime('now')), -- starting point of current session
  session_updated_at TEXT NOT NULL DEFAULT(datetime('now')) -- last update of current session stats (periodic, frequent updates)
);
```

- chat 周期性调用 getAgentServersStats api 并更新 `session_stats`。
  - 间隔是多少？应该比较短以免丢失太多数据，5-30 秒？
- 启动时，`session_stats` 累加进 `past_stats` 并清空。
- 删除用户时，agent 更新内存中的当前会话统计（移除对应的键），chat 也必须对数据库中两个统计字段做同样的处理。
  - 还有其他需要以类似方式操作统计的场景吗？

### 选项 2 —— 持久化在 chat 数据库，agent 从过去会话继续累计

- 该表只用于持久化总体统计：

```sql
CREATE TABLE agent_stats(
  agent_stats_id INTEGER PRIMARY KEY, -- dummy id, there will only be one record
  agent_stats TEXT, -- overall stats - past and session
  started_tracking_at TEXT NOT NULL DEFAULT(datetime('now')), -- starting point of tracking stats, reset on stats reset
  updated_at TEXT NOT NULL DEFAULT(datetime('now'))
);
```

- chat 用初始统计对 agent 客户端的创建进行参数化。

### 选项 3 —— 持久化在 agent 数据库，agent 区分过去统计与会话统计

- agent 数据库中的表与选项 1 类似。
- agent 负责会话内的周期性更新，以及在启动时把会话统计累加进“过去”并重置会话统计。
- agent 仅在被请求时把统计传给 chat。
- 删除用户时，agent 完全负责维护内存中的会话统计，以及更新数据库记录。

### 选项 4 —— 持久化在 agent 数据库，agent 从过去会话继续累计

- agent 数据库中的表与选项 2 类似。
- 启动时，agent 自行把初始统计恢复进内存。
- 由于所有统计都在内存中，删除用户时只需更新内存，无需更新数据库。
  - 存在一种竞态：agent 在内存中更新了统计（移除用户键）之后、周期性更新覆写数据库统计之前崩溃，因此也许最好立即覆写、而不等待周期性更新。
  - 不过至少不需要额外的逻辑去更新过去的统计。

### 其他考虑

为什么及时从过去统计中移除用户键很重要？
- 已删除用户的统计不再保存：
  - 出于隐私考虑很重要，也可以避免显示“全部”统计时造成困惑（例如，用户对各用户统计求和得到的总数会比总体统计小）。
  - 避免意外与新用户混淆。
    - 不过 agent 中有 AUTOINCREMENT 的 user_id，所以大概不会成为问题。
- 另一方面，也许我们并不想在删除用户时“遗忘”统计，以便统计更准确地反映网络状况？
