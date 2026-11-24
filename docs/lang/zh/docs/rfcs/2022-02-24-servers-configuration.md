| 中文 | [EN](/docs/rfcs/2022-02-24-servers-configuration.md) |

# 服务器配置

- agent 侧：
  - Agent.Env.SQLite - 把 smpServers 从 AgentConfig 移到 Env，改为 TVar；在 AgentConfig 中保留 "initialSmpServers"？
  - Agent - getSMPServer 从 Env 读取服务器并随机选择一个
  - Agent - 新函数式 API - "useServers"
  - ~~Agent.Protocol - 新增 ACommand？~~
- chat 核心：
  - db：
    - 新表 `smp_servers`，每行一个服务器，列与 agent 相同。保留 rowid 以备将来
      - getServers 方法
      - 更新 - 清空并重写
  - ChatCommand GetServers - 新增 ChatResponse，包含用户 SMPServer 列表，使用默认值时可能为空
  - ChatCommand SetServers - ChatResponse Ok（恢复默认服务器即传空服务器列表）
  - agent 配置通过 getServers 填充，若为空则使用默认值
- 移动端 chat：
  - 初始化时（getServers，或为空时用默认值）为 mobileChatOpts 填充初始服务器
  - 在 UI 中：
    - 在设置中展示视图
    - 打开视图时调用 GetServers 填充
    - Confirm 按钮、Restore 按钮 - 破坏性操作 - 清除用户服务器并使用默认值
    - 校验
      - 提交时校验，错误信息包含服务器的字符串
      - ~~待定：实时校验~~
      - ~~最快做法是提交时校验而不给出详细错误？~~
      - ~~也许更快——或者改为每个服务器 3 个输入字段 - fingerprint、host、port - 再构建服务器字符串（仍需校验以避免硬崩溃？）~~
- 终端 chat：
  - 若给出 -s 选项，使用这些服务器，且填充 agentConfig 时不使用 getServers
  - 若未提供 -s 选项 - 与移动端相同 - getServers，或为空时用默认值
