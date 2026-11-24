| 中文 | [EN](/docs/rfcs/2025-11-24-member-relations-vector.md) |

# 成员关系向量（member relations vectors）

## 问题

维护成员介绍记录需要 N^2 的空间。

## 方案

迁移到成员关系的字节向量，每个成员的关系按成员索引编码。

需要：

1. 每个群组成员的索引（已完成）。
2. 操作字节向量的原语（已完成）。
3. 重做转发逻辑以使用关系向量。
4. 重做介绍逻辑以使用关系向量（避免重复介绍）。
5. 从介绍记录迁移到向量。

迁移分 2 个阶段：

1. 在线迁移，以适应大量介绍数据；admin 客户端根据成员是否存在关系向量来选择操作模式。
2. 离线迁移剩余的介绍记录。去掉基于介绍记录的操作模式。

### 转发

当新被邀请者连接（CON）-> host 进行介绍：

1. 对该被邀请者：把相应成员的关系设为 'MRIntroduced'。_**（获取成员锁）**_
2. 对已有成员：
    - 成员有向量：把与被邀请成员的关系设为 'MRIntroducedTo' - N 次更新。_**（获取成员锁/获取群组锁？）**_
    - 无向量：创建介绍记录（基于介绍记录的过渡模式）。

当成员报告 XGrpMemCon（"已与另一成员连接"）时，对报告成员和被引用成员都：

1. 成员有向量：把关系设为 'MRConnected'。_**（获取成员锁）**_
2. 无向量：更新介绍记录状态（过渡模式）。

当成员发送消息 -> host 转发：

1. 成员有向量：基于发送者的关系向量获取接收者（'MRIntroduced' + 'MRIntroducedTo' 的成员）。
2. 无向量：基于介绍记录获取接收者（过渡模式），并设置发送者的向量。_**（获取成员锁）**_
    - 编译出待标记为已介绍的接收者列表；区分 'MRIntroduced'/'MRIntroducedTo'？（把 introduced 拆成两种关系的复杂性）。
    - 另外获取已连接（Connected）成员，目前它们被过滤掉、视为无需转发。（必须一次性完成向量的完整计算，因为该成员之后会在后台更新中被跳过）

#### 避免重复转发

N 次更新的做法让我们可以避免重复转发：

- Admin 只基于嵌入关系向量中的介绍来转发：'MRIntroduced'、'MRIntroducedTo'。

- Admin 不向 'MRNew' 成员转发。

下图说明在多 admin 场景中，只有"较晚"被邀请者（Bob）的 host 才会在他与其他 admin 的被邀请者之间转发消息。

```mermaid
sequenceDiagram
    participant A as Alice
    participant B as Bob
    participant C as Cath

note over A, C: Alice invites and introduces Cath
A <<->> C: invite, CON
A ->> B: announce Cath
A ->> C: introduce Bob
note over A, C: Bob invites and introduces Dan
create participant D as Dan
B <<->> D: invite, CON
B ->> A: announce Dan
B ->> C: announce Dan
B ->> D: introduce Alice, Cath
note over A, B: Vectors (only Dan/Cath relation interests us<br>- we want to avoid duplicate forwards)
note left of A: Alice vectors<br>For Cath: Dan - MRNew<br>For Dan: Cath - MRNew
note right of B: Bob vectors<br>For Cath: Dan - MRIntroduced<br>For Dan: Cath - MRIntroducedTo
note over A, B: Only Bob forwards between Cath and Dan
C <<->> D: connect
C ->> B: x.grp.mem.con (connected to Dan)
D ->> B: or: x.grp.mem.con (connected to Cath)<br>(x.grp.mem.con from either is enough)
note right of B: Bob vectors<br>For Cath: Dan - MRConnected<br>For Dan: Cath - MRConnected
note over A, B: Bob stops forwarding between Cath and Dan
```

### 避免重复介绍

场景 1. 待定成员被接受入群 -> 避免向 moderator 及以上重复介绍。

场景 2. 两个被邀请者同时连接到 host -> 避免介绍竞态。

两者都可以通过排除已介绍的成员来解决：
- 成员（新被邀请者）有向量：从待介绍成员列表中过滤掉 'MRIntroduced'、'MRIntroducedTo' 成员。
- 无向量：基于介绍记录过滤（过渡模式；`introduceToRemaining` + 恢复 `checkInverseIntro` 逻辑）。

### 在线迁移（阶段 1）

后台进程基于介绍记录设置成员向量。

遍历关系向量为 NULL 的成员。确定关系的逻辑与转发时设置发送者向量相同。后者是一种优化 -> 热路径迁移更快。_**（获取成员锁）**_

待定（TBC）：完成后报告——供目录服务使用。或者我们可以跟踪关系向量为 NULL 的剩余成员记录。

### 离线迁移（阶段 2）

待定（TBC）：基于剩余介绍记录设置关系向量的 SQL。

### 其他考量

#### 1. 介绍竞态——遗漏的介绍

我们可能已识别出一个竞态：某些成员对可能永远不会相互介绍。当 2 个 host 并发地根据各自本地的成员列表邀请（公告）并介绍各自的被邀请者时，就可能发生。

考虑这样的时间线：

  1. Admin 1 邀请 Invitee 1。

     Invitee 1 连接 Admin 1（CON）。

     Admin 1 公告（x.grp.mem.new）Invitee 1，并把他介绍给已知成员（Admin 1 尚未见到 Invitee 2）。

  2. Admin 2 邀请 Invitee 2。

     Invitee 2 连接 Admin 2（CON）。

     _考虑以下场景：Admin 2 尚未收到 Admin 1 关于 Invitee 1 的 x.grp.mem.new。_ Admin 2 公告（x.grp.mem.new）Invitee 2，并把他介绍给已知成员（Admin 2 尚未见到 Invitee 1）。

  3. 两个 admin（延迟）收到对方的 x.grp.mem.new -> 两个 admin 此前都已完成介绍，并认为对方 admin 会把"新"成员介绍给自己的"较早"被邀请者。

这是现状，本工作不会改善它。

我们将回退一项变更——让 admin 纯粹基于成员索引决定介绍列表，这可能会让此类竞态更易发生。取而代之，它们将按如下方式确定介绍列表：所有当前成员减去已介绍的成员（见"避免重复介绍"一节）。

#### 2. 重复的 x.grp.mem.con 通知

作为对被介绍成员 N 次更新的替代，我们考虑过多 admin 场景中的冗余转发，以及修改用户客户端（两阶段发布），使 x.grp.mem.con 通知同时发送给自身 host 和已连接成员的 host。

这并不对称："较晚"的被邀请者不知道哪个成员是"较早"被邀请者的 host。
