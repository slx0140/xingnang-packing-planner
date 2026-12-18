# 行囊清单 —— 旅行行李规划与打包系统

> **基本信息与开发模式申报**
>
> | 项目 | 内容 |
> | --- | --- |
> | 姓名 | 【待填写】 |
> | 学号 | 【待填写】 |
> | 作品名称 | 行囊清单——旅行行李规划与打包系统 |
> | 申报轨道 | 轨道 B（AI 辅助开发） |
> | Git 仓库地址 | 【待填写：推送后在此填入公开仓库链接】 |
>
> 本文档为提交材料中的“代码说明文档”（README 形式），依次包含：基本信息与开发模式申报、系统概述与创意亮点、技术架构与目录结构、核心代码与设计说明、环境配置与运行指南、功能截图六部分；更细的接口、数据库与测试记录见文末 `docs/` 目录。

面向个人旅行者的行李规划工具：出发前按规则生成清单、边装边勾选并实时看重量、旅行结束后复盘哪些东西白带了，下一次同类行程自动少推荐这些“用不上”的物品。

系统不是聊天窗口，也不是宣传型首页。打开后就三件事：**这次带什么、装到哪了、上次哪些没用上**。

- 技术栈：Spring Boot 2.7.18（Java 8）+ MyBatis（XML Mapper）+ MySQL 8.0 + JWT；Vue 3 + Pinia + Vite 6 + vue-router 4 + axios，纯手写 CSS 与 lucide 矢量图标
- 交付内容：完整前后端源码、可初始化数据库的 SQL 脚本（含演示数据）、一键构建脚本、接口文档、数据库设计说明、结课报告、测试报告

## 界面预览

| 工作台 | 清单工作台 |
| --- | --- |
| ![工作台](docs/screenshots/02-dashboard.png) | ![清单工作台](docs/screenshots/05-workspace.png) |
| **清单生成预览** | **复盘** |
| ![清单生成预览](docs/screenshots/06-generate-preview.png) | ![复盘](docs/screenshots/09-review.png) |
| **我的必带物品** | **生成预览合并个人必带** |
| ![我的必带物品](docs/screenshots/26-user-items-list.png) | ![生成预览合并个人必带](docs/screenshots/29-preview-user-default.png) |
| **清单预览页（可增删预览项）** | **工作台分类重量、超重定位与倒计时** |
| ![清单预览页](docs/screenshots/32-trip-preview.png) | ![分类重量](docs/screenshots/36-workspace-category-weight.png) |
| **复制为新旅行：确认新日期** | **打包模式（仅显示未打包）** |
| ![复制旅行确认日期](docs/screenshots/37-copy-confirm-date.png) | ![打包模式](docs/screenshots/38-packing-mode.png) |

> 截图均为项目真实运行画面（另有“已全部打包”空状态 `39-all-packed.png`、停用必带后的预览 `40-preview-disabled-default.png`、模板套用后的工作台 `41-template-applied.png`、我的旅行空状态 `42-trips-empty.png` 等）；全部 42 张截图的逐张说明见文末「八、验收截图说明」，文件位于 [`docs/screenshots/`](docs/screenshots/)。

---

## 一、快速开始

### 1. 环境要求

| 组件 | 版本（开发环境实测） |
| --- | --- |
| JDK | 1.8.0_514（Java 8） |
| Maven | 3.9.16 |
| MySQL | 8.0.46 |
| Node.js / npm | 22.23.4 / 10.9.9 |

### 2. 初始化数据库

确认本机 MySQL 已启动。脚本与后端默认连接 `127.0.0.1:3306`、`root / 123456`（本地演示默认值，可用环境变量覆盖，见下文“配置项与环境变量”）。

```bash
mysql -h127.0.0.1 -P3306 -uroot -p123456 --default-character-set=utf8mb4 < sql/init.sql
```

脚本会重建 `xingnang` 库与 8 张表，并写入演示数据（2 个账号、10 个分类、49 件公共物品、3 段演示旅行、2 个模板、4 条「我的必带物品」演示记录），末尾输出各表条数用于自检。

> 重复执行脚本即可把数据恢复为初始演示状态。
>
> 如果库里已有自己的旅行数据、不想重建，可依次执行增量脚本升级表结构（保留现有数据）：
>
> ```bash
> mysql -h127.0.0.1 -P3306 -uroot -p123456 --default-character-set=utf8mb4 < sql/upgrade-v2-stage1.sql
> mysql -h127.0.0.1 -P3306 -uroot -p123456 --default-character-set=utf8mb4 < sql/upgrade-v2-stage2.sql
> mysql -h127.0.0.1 -P3306 -uroot -p123456 --default-character-set=utf8mb4 < sql/upgrade-v2-stage4.sql
> ```
>
> 阶段 1 给 `user` 表补 `email / phone`，阶段 2 新建 `user_item` 表（「我的必带物品」），阶段 4 把 `trip.start_date / end_date` 改为允许为空以承接“复制旅行”产生的日期待确认副本；三步均保留旧数据、可重复执行。阶段 3 未改动表结构。

### 3. 构建并启动后端

仓库不含构建产物（`backend/target`、`frontend/dist`、`backend/src/main/resources/static` 均已忽略），克隆后先执行一次构建：

```bash
# 一键构建：前端打包 -> 复制到 backend/src/main/resources/static -> 打包后端 jar
bash scripts/build.sh
# Windows PowerShell： .\scripts\build.ps1
```

然后启动：

```bash
java -jar backend/target/xingnang-backend-1.0.0.jar
# 或：cd backend && mvn spring-boot:run（同样需要先完成上一步，否则没有前端页面）
```

启动后监听 `http://127.0.0.1:8080`，**直接访问 http://127.0.0.1:8080 即可使用完整系统**（`SpaController` 会把 `/login`、`/dashboard`、`/trips/{id}` 等前端路由转发到 `index.html`）。

### 4. 前端热更新开发（可选）

```bash
cd frontend
npm install            # 如网络较慢可加 --registry=https://registry.npmmirror.com
npm run dev            # http://localhost:5173 ，/api 由 Vite 代理到 127.0.0.1:8080（需后端已启动）
```

修改前端后重新构建并同步到后端，执行 `bash scripts/build.sh`（或 `.\scripts\build.ps1`）即可，等价于：

```bash
cd frontend && npm run build
cp -r dist/. ../backend/src/main/resources/static/
cd ../backend && mvn -q -DskipTests package
```

### 5. 演示账号

| 角色 | 用户名 | 密码 | 说明 |
| --- | --- | --- | --- |
| 普通用户 | `demo` | `123456` | 林晓。已有 3 段演示旅行：「三亚看海 5 日」打包中、「西安 4 日城市漫游」规划中（空清单，用来演示生成预览）、「成都 4 日慢慢逛」已完成（已标 2 件未使用物品，用来演示复盘与降权）；个人中心预置 4 条「我的必带物品」（身份证、充电宝默认带入；蒸汽眼罩启用但不自动带入；常用药（个人）已停用） |
| 管理员 | `admin` | `123456` | 周屿。没有个人旅行，可维护公共物品库和公共模板；**不能查看或修改其他用户的旅行与必带物品** |

登录页提供“点击即可填入”的演示账号卡片。也可以从登录页进入**注册页**创建自己的账号（用户名 3-20 位且唯一、密码 6-20 位、BCrypt 存储），注册成功自动登录，默认普通用户角色；登录后可进入「个人中心」修改姓名、邮箱、手机号与登录密码，并在「必带物品」标签维护每次出行都要带的个人物品。

### 6. 配置项与环境变量

`backend/src/main/resources/application.yml` 中的连接信息与密钥均支持环境变量覆盖（未设置时使用本地演示默认值，便于直接运行）：

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `SERVER_PORT` | `8080` | 后端监听端口 |
| `DB_URL` | `jdbc:mysql://127.0.0.1:3306/xingnang?...` | 数据库连接串（库名可改） |
| `DB_USERNAME` | `root` | 数据库用户名 |
| `DB_PASSWORD` | `123456` | 数据库密码 |
| `APP_JWT_SECRET` | 演示用默认密钥 | JWT 签名密钥，**正式部署务必改成自己的长随机串** |
| `APP_WEATHER_ENABLED` | `true` | 是否启用 Open-Meteo 实时天气；设为 `false` 时直接走季节规则降级 |

```bash
# 示例：使用自己的数据库密码启动
DB_PASSWORD=your_password APP_JWT_SECRET=your_long_random_secret \
  java -jar backend/target/xingnang-backend-1.0.0.jar
```

> 数据库初始化脚本 `sql/init.sql` 里的演示密码（`123456`）与 BCrypt 哈希仅用于本地演示，请勿复用到真实环境。

---

## 二、推荐演示路线（约 6 分钟）

1. **登录 `demo`** → 工作台：三亚旅行卡片（距出发 5 天、打包 11/24、6.03kg / 8kg、3 件必需品未打包）、需要留意提醒、最近模板。
2. **打开「三亚看海 5 日」** → 清单工作台：左侧按分类 / 打包状态 / 必需品筛选，右侧勾选打包、调数量、改备注、删物品；顶部进度、重量、必需品未打包名单全部来自后端聚合接口。
3. **进入「个人中心」→「必带物品」**：列表式工作区展示名称、分类、默认数量、单件重量、默认带入标签、启用开关与编辑 / 删除；顶部“已启用必带 X 件，默认总重 Y kg”来自后端 SQL 汇总，不随筛选变化。添加已有物品时提示“已存在，是否编辑数量？”，点“编辑数量”直接转为编辑原记录；停用只改状态、保留记录；删除前二次确认。
4. **点「生成清单」** → 弹出“清单生成预览”：先展示是否取到实时天气（取不到会明确写“未获取到天气，已按季节规则生成”），再列规则依据、被复盘降权的物品和原因；**启用且默认带入的个人必带物品会并入预览**（个人设置优先，同名同分类替代公共规则，来源标“个人必带”），此时不满意的可以取消勾选或改数量，点“确认加入清单”才真正写入。
5. **新建旅行 → 清单预览页**：填写目的地、出发 / 返程日期（结束日期不能早于开始日期）并提交后进入独立的清单预览页 `/trips/{id}/preview`——可勾选 / 取消、调数量、逐项“移除”、点「添加物品」增加自定义预览项或「恢复默认建议」；空预览或一项都没勾选时点确认不会保存并明确提示；确认后批量写入（`packed=0, used_flag=0`，保留 `USER_DEFAULT / RULE / TEMPLATE / MANUAL` 来源）并跳到清单工作台。
6. **打开「西安 4 日城市漫游」→「生成清单」**：冬季城市观光，天气可用时按温度追加保暖衣物；因为上次「成都 4 日慢慢逛」中“相机”“晴雨伞”被标为未使用，这次它们被标注“已降权”并默认不勾选，原因里写明“过去 1 次同类行程中 1 次未使用，已降低推荐权重”。
7. **清单工作台看汇总**：总件数、已打包数、进度、总重、预算、超重值与未打包必需品全部来自后端 `GET /api/trips/{id}/summary`（按 `weight × quantity` 汇总）；头卡三项指标下方固定展示“分类重量”汇总条（如“衣物 3.2kg 71.1% 最重 · 电子设备 1.1kg 24.4%”），超重时总重卡片直接提示“已超出预算 X，最重分类：…（占 Z%），建议从最重分类开始减”；右上角倒计时由后端 `daysUntilStart` 实时给出（“距出发还有 N 天 / 行程进行中 · 第 X 天 / 日期待确认”）。
8. **添加物品**：从公共物品库选择已有物品，重复添加时提示“已存在，是否合并数量”；切到“自定义物品”时必须填写单件重量，否则不能提交。
9. **切换「打包模式」**（清单卡片标题右侧开关）：打开后前端请求 `GET /api/trips/{id}/items?packed=0`，列表只剩未打包物品；每勾选一件，该项从列表消失，进度、“还有 N 件未打包”与剩余件数同步更新；全部打包后显示“已全部打包”与“退出打包模式”，关闭开关恢复完整清单。
10. **底部「保存为模板」** → 在模板页可查看明细、编辑名称、删除（二次确认；删除模板只删模板与明细，已生成的旅行清单不受影响）；新建旅行页可直接选模板并“保存并套用模板”，或在已有旅行工作台点「套用模板」——套用项 `source=TEMPLATE、packed=0、used_flag=0`，可继续改数量 / 备注 / 打包。
11. **「复制为新旅行」**：在清单工作台顶部、旅行列表卡片或模板与历史页的行程卡片点击即可复制。新旅行保留目的地、交通、活动、预算与全部清单项（`packed=0、used_flag=0`），**日期先置空**并跳转 `/trips/{id}/edit?copy=1` 确认；未补日期前不能生成清单或获取天气（400 明确提示），补齐出发 / 返程日期保存后即可正常使用，可选“出发倒计时”随新日期更新。
12. **「结束旅行，去复盘」** → 清单锁定，进入复盘页逐项点“未使用”（即时保存）；点“重新开启打包”可恢复编辑并保留复盘标记。
13. **退出后登录 `admin`** → 物品库可新增 / 编辑 / 删除公共物品（被清单或模板引用的物品不允许删除）；模板与历史里可把模板设为公共；直接访问 `/trips/1` 会被拒绝并提示“无权访问该旅行”。

---

## 三、功能清单

| 模块 | 已实现能力 |
| --- | --- |
| 登录与鉴权 | 账号密码登录、BCrypt 校验、JWT（HS256，载荷含用户 id 与 role）无状态鉴权、拦截器校验（放行 `/api/auth/**`）、401 自动跳登录并带 `redirect`、侧栏退出登录 |
| 注册与个人中心 | 注册（用户名唯一、两次密码一致校验、手机号/邮箱格式校验）、注册后自动登录；个人中心左侧三标签（基本信息 / 修改密码 / 必带物品）+ 右侧内容：查看与修改姓名 / 邮箱 / 手机号、修改密码（校验原密码，新密码重新 BCrypt 加密）；登录态用 Pinia 管理并持久化，刷新后保持 |
| 我的必带物品 | 个人维护常用 / 必带物品：名称、分类、默认数量（1~99）、单件重量（0.01~20kg）、是否默认带入、是否启用、备注；同一用户同名称同分类查重（409 提示“已存在，是否编辑数量”，`data` 带回已有记录，页面一键转为编辑数量）；启用且“默认带入”的物品在生成新清单预览时自动并入并优先于公共规则；停用保留记录但新旅行不再自动带入（同名同分类的公共规则也不带回），历史清单不受影响；顶部汇总“已启用必带 X 件，默认总重 Y kg”由 SQL 全量统计，不随筛选变化；按分类 / 启用状态筛选；所有接口 userId 只取 JWT，越权改删返回 403 |
| 工作台 | 规划中 / 打包中 / 已完成计数、进行中旅行（打包优先）、接下来出发、未打包必需品提醒、最近模板 —— 全部来自 `GET /api/dashboard` |
| 旅行管理 | 列表（状态 Tab、关键词搜索、分页、按打包优先排序，日期待确认的副本排后）、新建、编辑、删除、**一键复制为新旅行**（保留目的地 / 交通 / 活动 / 预算与清单快照，`packed=0、used_flag=0`，日期置空待确认；未补日期前生成 / 天气返回 400，补齐后恢复）；表单校验（名称、目的地必填、出发 / 返程日期必填、结束日期不早于开始日期、天数 ≤ 30、活动 1~6 个、预算 0.5~50kg）；新建提交后进入清单预览页；副本进入 `/trips/{id}/edit?copy=1` 日期确认流程 |
| 清单生成（规则） | 先合并当前用户“启用且默认带入”的个人必带物品（个人设置优先，同名称同分类替代公共规则），再按天数、季节（出发至返程覆盖的月份推导）、交通方式、活动标签匹配公共物品库；必需品始终纳入；输出的是**预览**（含 `name / category / quantity / weight / source / note / essential` 等字段），确认后才批量写入；空列表保存返回明确错误 |
| 清单预览页 | 独立页面 `/trips/{id}/preview`：按分类分组展示预览项，可勾选 / 取消、调数量、移除预览项、添加自定义预览项（名称 / 分类 / 数量 / 单件重量 / 备注，重复添加会提示）、恢复默认建议；实时显示已选件数与预计新增重量；空预览或未勾选任何项时点确认不保存并给出明确提示；确认后批量保存并跳转清单工作台 |
| 天气驱动 | 可选调用 Open-Meteo 免费接口（无需 Key）：按温度加保暖外套 / 保暖内衣，按降雨加雨伞（登山为雨衣），按高温加遮阳帽 / 防晒霜，并抑制明显不合时宜的冬季保暖推荐；天气追加项也按名称 + 分类去重；无网络、超出预报期、目的地无法解析时自动降级为季节规则，页面明确提示，不编造天气 |
| 复盘降权 | 旅行完成并标记未使用后，下次同活动标签（有交集）的行程生成时，对非必需品按未使用比例降低推荐权重、默认不勾选、排序靠后并写明原因；证件、药品等必需品永不降权 |
| 清单工作台 | 增删改物品、数量步进 / 输入、单件重量修改、备注行内编辑、勾选打包、按分类 / 未打包 / 已打包 / 必需品 / 关键词筛选、来源统计（规则 / 手动 / 模板套用 / 个人必带）、实时打包进度、总重与预算、超重提醒、出发倒计时（后端 `daysUntilStart`）、未打包必需品名单、重量按“单件 × 数量”展示；**打包模式开关**：开启后只请求并显示未打包项（`GET /items?packed=0`），勾选后列表递减、进度与剩余件数同步，全部打包显示“已全部打包”并可直接退出；头卡“分类重量”汇总条展示各分类重量 / 占比 / 最重标记，超重时提示超重值与最重分类 |
| 物品库 | 全部用户可浏览、搜索、按分类 / 类型 / 季节 / 活动筛选、分页；管理员可新增、编辑、删除（含标签规范化与引用保护）；普通用户只读 |
| 模板与历史 | 从清单保存模板（`trip_item → template/template_item`，归属当前用户，可设公共仅管理员有效）、套用模板到旅行（校验模板归属与旅行可编辑，写入 `source=TEMPLATE、packed=0、used_flag=0`，自动合并已有物品，套用后可继续编辑）、查看模板明细、编辑名称 / 公共属性、删除二次确认（删除模板只删模板与明细，**已生成的旅行清单不变**）；历史行程列表可跳转复盘或工作台，也可一键“复制为新旅行” |
| 体验细节 | 全局 Toast、确认弹窗、骨架屏 / 按钮 Loading、空状态、表单校验、403 / 404 / 409 友好提示、窄屏自适应（≤ 980px 抽屉侧栏） |

---

## 四、目录结构

```
.
├── README.md                     ← 本文件
├── .gitignore / .gitattributes / .editorconfig
├── scripts/
│   ├── build.sh                  ← 一键构建（Git Bash / WSL / macOS / Linux）
│   └── build.ps1                 ← 一键构建（Windows PowerShell）
├── sql/
│   ├── init.sql                  ← 建库建表 + 索引 + 外键 + 演示数据 + 条数自检（全新库）
│   ├── upgrade-v2-stage1.sql     ← 阶段 1 增量迁移：user 表补 email / phone（保留旧数据）
│   ├── upgrade-v2-stage2.sql     ← 阶段 2 增量迁移：新建 user_item 表（保留旧数据）
│   └── upgrade-v2-stage4.sql     ← 阶段 4 增量迁移：trip.start_date / end_date 改为允许为空（保留旧数据）
├── backend/
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/xingnang/
│       │   ├── common/           ← Result、PageResult、LoginUser、UserContext(ThreadLocal)
│       │   ├── config/           ← WebMvcConfig(拦截器 + CORS)、PasswordConfig(BCrypt)
│       │   ├── controller/       ← Auth / Me / UserItem / Trip / TripItem / Item / Category / Template / Dashboard / Spa
│       │   ├── dto/              ← 入参对象（Validation 注解）
│       │   ├── entity/           ← 8 张表对应实体
│       │   ├── exception/        ← BizException、GlobalExceptionHandler
│       │   ├── interceptor/      ← JwtInterceptor
│       │   ├── mapper/           ← MyBatis Mapper 接口
│       │   ├── service/          ← Auth（注册/登录/资料/改密）/ UserItem / Trip / TripItem / Item / Template / RuleEngine / Weather / TripGuard
│       │   ├── util/             ← JwtUtil、TagUtil、WeightUtil
│       │   └── vo/               ← 出参对象（TripVO、GeneratePreviewVO 等）
│       └── resources/
│           ├── application.yml   ← 端口、数据库、JWT、天气（均支持环境变量覆盖）
│           ├── mapper/*.xml      ← MyBatis XML
│           └── static/           ← 前端构建产物（由构建脚本生成，不提交仓库）
├── frontend/
│   ├── package.json / package-lock.json / vite.config.js / index.html
│   ├── public/favicon.svg
│   └── src/
│       ├── api/                  ← axios 实例与各模块接口
│       ├── assets/main.css       ← 设计令牌与全局样式
│       ├── components/           ← 布局、弹窗、各业务 Modal（含 UserItemsPanel、UserItemFormModal）
│       ├── router/               ← 路由与守卫
│       ├── store/                ← auth（Pinia，持久化登录态）/ toast / confirm
│       ├── utils/format.js       ← 常量与日期、重量、状态格式化
│       ├── views/                ← 12 个页面（含注册页、个人中心、清单预览页）
│       ├── App.vue / main.js
├── docs/
│   ├── 01-接口文档.md
│   ├── 02-数据库设计.md
│   ├── 03-结课报告.md
│   ├── 04-测试报告.md
│   └── screenshots/              ← 真实运行截图
└── .workbuddy/                   ← 本地助手工作记录（已忽略，不提交）
```

---

## 五、关键设计说明（答辩速查）

- **权限校验在业务层统一收口**：所有涉及旅行的接口先经过 `TripGuard.requireTrip(tripId, currentUserId)` 校验归属（不存在 404、非本人 403），清单项再经 `requireItem` 反查所属旅行；**管理员也不能看别人的旅行**。这是答辩最常抽的点，`docs/04-测试报告.md` 中有对应实测记录。
- **总重量口径**：`trip_item.weight` 存的是**单件重量**，总重 = `SUM(weight * quantity)`，由 `GET /api/trips/{id}/summary` 聚合返回，前端不做统计口径的二次计算（仅预览弹窗里对“本次新增后的预计总重”做加法展示）。自定义物品强制填写重量。
- **生成的是预览不是结果**：`POST /api/trips/{id}/generate-items` 不写库，返回 `GeneratePreviewVO`（含每项建议、原因、是否降权、是否清单中已有、合计与预计超重）；用户确认后由 `POST /api/trips/{id}/items/batch` 一次性写入并自动合并已有项。
- **状态机**：创建为 `PLANNING` → 首次勾选打包自动变为 `PACKING` → 点击结束变为 `COMPLETED` 并把 `used_flag` 重置为 1（默认都用了）→ `COMPLETED` 状态清单锁定，可“重新开启打包”回到 `PACKING`（保留已标记的复盘结果）。
- **复盘降权口径**：统计当前用户**已完成**行程中与本次活动标签有交集的记录，按 `item_id`（自定义物品按 `名称 + 分类`）汇总未使用次数，`未使用占比 ≥ 0.5` 才降权，权重 `clamp(1 − 0.5 × 未使用占比 − 0.1 × (未使用次数 − 1), 0.2, 0.9)`；必需品不参与。重新开启打包中的行程暂不计入历史，再次结束会重置复盘标记。
- **界面“去 AI 味”**：浅灰底 + 深青单主色、无渐变光晕与毛玻璃、无英文眉标与胶囊、无 Emoji 与宣传式首页、无写死统计；登录后直达工作台。已按课程规范 7 类通病逐项复核（见结课报告 6.2 节与测试报告第 8 节）。
- **异常与响应**：统一 `Result<T>{code, message, data}`，`code = 0` 成功，非 0 与 HTTP 状态码一致；重复添加（409）时 `data` 携带已存在项，前端据此弹“合并数量”确认后带 `merge: true` 重试。
- **个人中心接口不接受 userId 参数**：`GET /api/me`、`PUT /api/me`、`PUT /api/me/password` 路径和请求体里都没有用户 id，服务端只认 JWT 解析出的 `UserContext.userId()`；因此其他用户即使伪造请求体里的 `id / userId` 也只能改到自己（`docs/04-测试报告.md` 第 9 节有实测）。「我的必带物品」5 个接口同样只认 JWT，并在改 / 停用 / 删除前校验 `user_item.user_id` 归属（不存在 404、非本人 403）。
- **我的必带物品与生成合并口径**：个人必带存 `user_item`；顶部“已启用必带 X 件，默认总重 Y kg”统计的是 `enabled=1 且 always_include=1` 的记录条数与 `SUM(default_weight × default_quantity)`，由 `GET /api/me/items` 的 SQL 对当前用户**全量**统计，分类 / 状态筛选只影响 `items` 列表。生成预览时先并入当前用户“启用且默认带入”的个人必带（`source = USER_DEFAULT`、`essential = true`、默认勾选、`note` 取个人备注），再匹配公共物品库规则；公共物品若与某条个人必带同 `名称（去首尾空格、忽略大小写）+ 分类` 则跳过并计入 `userOverriddenCount`。预览保存时 `USER_DEFAULT` 项保留个人设置的数量与单件重量（即使关联了公共物品的 `item_id`）。停用（`enabled=0`）保留记录，但新旅行预览不再自动带入该物品——同名同分类的公共规则（含天气追加项）也不会把它带回，规则说明写明停用项未带入；删除只动 `user_item`，不影响已生成的 `trip_item` 快照、历史清单与复盘。
- **预览页 → 批量保存 → 清单工作台**：新建旅行提交后进入独立预览页 `/trips/{id}/preview`（`TripPreviewView.vue`），预览接口只读不落库；用户可在页内勾选、改数量、移除预览项、添加自定义预览项（`source=MANUAL`）后确认，`POST /api/trips/{id}/items/batch` 按提交项写入（保留 `USER_DEFAULT / RULE / TEMPLATE / MANUAL`，`packed=0、used_flag=0`，来源为空或未知时兜底，重复项合并数量），空列表返回 400 `请至少选择一项要加入清单的物品`。保存后跳到清单工作台，工作台只展示 `GET /api/trips/{id}/summary` 的后端汇总：`totalWeight` 与分类重量均按 `SUM(weight × quantity)` 计算，并返回 `categoryWeights[]`（含 `itemCount / quantity / weight / percent / heaviest`）、`heaviestCategory / heaviestCategoryWeight / heaviestCategoryPercent` 与 `overweightAmount`（超重值），前端据此显示超重提示与“最重分类”，不自行累加。
- **模板保存 / 套用 / 删除（阶段 4）**：`POST /api/trips/{id}/save-template` 把当前 `trip_item` 复制到 `template / template_item`，模板归属 JWT 当前用户；`POST /api/trips/{id}/apply-template/{templateId}` 校验模板归属（本人或公共）与旅行可编辑，逐项写入 `trip_item`，统一 `source=TEMPLATE、packed=0、used_flag=0`，同名同分类自动合并数量，套用后与模板解耦、可继续编辑。删除模板只级联删除 `template_item`，不触碰 `trip_item`。
- **一键复制旅行（阶段 4）**：`POST /api/trips/{id}/copy` 在同一事务里新建旅行（标题追加“（副本）”、复制目的地 / 交通 / 活动 / 预算）并复制全部清单项（保留 `itemId/name/category/quantity/weight/note/source`，`packed=0、used_flag=0`）；**日期列写入 `NULL`**、清空缓存天气、`status=PLANNING`，返回 `TripCopyVO{id, sourceTripId, title, copiedCount, needsSchedule}`。`trip.start_date / end_date` 因此放开为可空（仅复制路径会产生空日期，新增 / 编辑仍校验必填）；副本在补齐日期前调用 `generate-items` / `weather` 返回 400 `请先补充出发和返程日期，再生成清单或获取天气`，补齐后恢复，列表排序把“未完成且无日期”的副本排后。
- **打包模式（阶段 4）**：前端开关只切换数据源为 `GET /api/trips/{id}/items?packed=0`（服务端既有 `packed` 条件，不新增接口）；勾选打包后该项从当前列表移除并重新拉取 `summary`，未打包列表递减、进度与“还有 N 件未打包”同步；`summary.unpackedCount = 0 且 totalCount > 0` 时展示“已全部打包”空状态并可直接退出打包模式；关闭开关重新展示全部项，勾选状态以服务端为准。
- **分类重量与出发倒计时展示（阶段 4）**：`summary.categoryWeights[]` 由 SQL `GROUP BY category` 按 `SUM(weight × quantity)` 汇总（各项之和等于 `totalWeight`），头卡“分类重量”汇总条逐项显示重量 / 占比，最重分类用琥珀底与“最重”徽章标出；超重时总重卡片给出超重值与最重分类。`TripVO.daysUntilStart` 由服务端按 `LocalDate.now()` 实时计算（无日期或 `COMPLETED` 为 `null`，当天出发为 0，进行中为负），不建提醒表、不落库；前端优先使用后端值，无日期显示“日期待确认 / 待定日期”。
- **注册与密码口径**：用户名唯一索引 `uk_user_username` + 业务层查重（并发由唯一索引兜底返回 409「用户名已存在」）；密码 BCrypt 存储、绝不出现在接口返回中；修改密码必须先 `matches` 校验原密码。

更完整的内容见：

- [docs/01-接口文档.md](docs/01-接口文档.md)
- [docs/02-数据库设计.md](docs/02-数据库设计.md)
- [docs/03-结课报告.md](docs/03-结课报告.md)
- [docs/04-测试报告.md](docs/04-测试报告.md)

---

## 六、已知边界

- 天气来自 Open-Meteo 公开接口，只覆盖未来约 15 天且需要能访问外网；演示环境断网或日期超出范围时会看到降级提示，这是预期行为。
- 重量为按清单估算，页面已提示“是否超重以实际称重为准”；不包含行李箱自重，也不区分托运 / 随身额度。
- 未实现多人共享清单与自然语言解析（需求中列为 P2、可选）。
- 修改密码后，旧 Token 在 7 天有效期内仍可使用（无状态 JWT，未做服务端黑名单；如需强制失效需增加 token 版本号或黑名单）。
- `trip.weather_text / weather_temp` 仅缓存最近一次成功获取的天气，目的地或日期变化后会清空并在下次生成时重新获取。
- 复制出的新旅行在补充出发 / 返程日期之前不会生成清单或获取天气（接口返回 400 并提示原因），这是为了避免用空日期推算季节、天数与预报；补齐日期后功能全部恢复。
- “打包模式”是清单工作台的展示筛选（只请求 `packed=0` 的清单项），不改动旅行状态；所有物品打包后仍可关闭开关查看完整清单，或在底部“结束旅行，去复盘”。
- 删除模板只影响模板与模板明细；此前通过套用模板写入的清单项是独立快照，不受影响；同样，修改或删除公共物品库中的物品也不会改动已有旅行清单与模板。

---

## 七、上传到 GitHub

仓库已在本地按开发阶段完成分阶段提交（分支 `main`：阶段 1 注册与个人中心、阶段 2 我的必带物品、阶段 3 必带接入生成与清单预览页、阶段 4 模板闭环 / 复制旅行 / 打包模式 / 分类重量与倒计时、阶段 5 测试复核 / 文档与交付整理，各阶段按数据库、后端、前端、文档拆分提交），构建产物、依赖、日志、`.workbuddy/` 均已通过 `.gitignore` 排除。推送到远程后，请把仓库链接补填到本文档开头的“基本信息与开发模式申报”：

```bash
# 在 GitHub / Gitee 新建空仓库（不要勾选 README / .gitignore / License），然后：
git remote add origin https://github.com/<你的用户名>/<仓库名>.git
git branch -M main
git push -u origin main
```

- 建议仓库名：`xingnang-packing-planner`
- 建议简介（About）：`行囊清单——旅行行李规划与打包系统（Spring Boot + MyBatis + MySQL + Vue 3 + Vite，课程结课项目）`
- 建议 Topics：`spring-boot` `mybatis` `mysql` `vue3` `vite` `jwt` `travel` `packing-list` `course-project`
- 如需公开，许可证可在 GitHub 仓库页 Add License 选择（课程项目常用 MIT）；演示账号与默认数据库密码仅为本地演示用。
- 克隆后运行见[一、快速开始](#一快速开始)；推荐按“环境要求 → 初始化数据库 → 一键构建 → 启动后端”的顺序操作。

---

## 八、验收截图说明

以下截图全部由 Edge Headless（1440×900，窄屏两张为 390×844）在真实运行的系统上截取，对应自动化脚本 `.e2e/stage1_ui.js ~ stage5_ui.js`，**无原型图、无设计稿、无合成图**。截图文件统一位于 `docs/screenshots/`（提交包中为 `docs/screenshots/`）。

### 8.1 本次扩展（阶段 1 ~ 4）验收要点对应截图

| 验收点 | 截图 | 画面说明 |
| --- | --- | --- |
| 注册页 | `16-register.png` | 左侧纯色品牌区，右侧用户名 / 密码 / 确认密码与选填资料，注册成功自动登录 |
| 注册校验 | `17-register-validation.png` / `18-register-duplicate.png` | 空提交的字段校验提示；重复用户名返回 409 并显示“用户名已存在” |
| 个人中心基本信息 | `19-account-profile.png` | 左侧“基本信息 / 修改密码 / 必带物品”三标签，右侧回显服务端资料 |
| 修改密码 | `20-account-password-error.png` | 原密码错误被拦截并提示“原密码不正确” |
| 我的必带物品列表 | `26-user-items-list.png` | 顶部“已启用必带 X 件，默认总重 Y kg”来自后端汇总，表格含分类、数量、单重、默认带入标签、启用开关、编辑 / 删除 |
| 添加必带物品表单校验 | `24-user-item-validation.png` | 名称为空、默认数量 0、单件重量 -1 被逐项拦截并给出红色字段提示 |
| 添加必带物品表单 | `25-user-item-form.png` | 名称、分类、默认数量、单件重量、默认带入开关与备注 |
| 重复必带物品 | `27-user-item-duplicate.png` | 409 后弹窗横幅“已存在，是否编辑数量？”+ 已有记录摘要 + “编辑数量”按钮 |
| 必带物品加载 / 空状态 | `22-user-items-loading.png` / `23-user-items-empty.png` | 加载时的骨架屏与“正在读取必带物品汇总…”；空状态显示真实 0 件 / 0kg 与“还没有必带物品” |
| 清单预览含“我的必带”来源 | `29-preview-user-default.png` | 生成清单预览：身份证带“个人必带”徽章并默认勾选，规则说明写明合并件数与替代的公共规则条数 |
| 停用必带后新旅行预览 | `40-preview-disabled-default.png` | 停用身份证后新旅行生成预览：规则说明写明“有 1 项处于停用状态，本次未自动带入新清单”，预览项不再出现身份证 |
| 工作台个人必带来源 | `30-workspace-personal-source.png` | 来源统计显示“个人必带”件数 |
| 清单预览页与空预览提示 | `32-trip-preview.png` / `34-preview-empty-save.png` | 独立预览页（可增删调数量）；移除全部预览项后确认不保存并给出红色横幅提示 |
| 清单工作台打包中 | `38-packing-mode.png` | 打包模式开关开启，仅请求并显示 3 项未打包物品，标题“打包模式 · 仅显示未打包（剩余 3 件）” |
| 已全部打包 | `39-all-packed.png` | 全部打包后的空状态“已全部打包”+“退出打包模式”，进度 3/3 |
| 超重提示 | `36-workspace-category-weight.png` | 总重 4.5kg / 预算 3kg：总重卡“已超出预算 1.5kg，最重分类：衣物 3.2kg（占 71.1%）”，头卡分类重量汇总条标出最重，倒计时“距出发还有 7 天” |
| 模板套用 | `41-template-applied.png` / `08-apply-template.png` | 套用模板后的工作台 3 项均标“模板复用”、进度 0/3；`08` 为套用弹窗中预览模板明细 |
| 复制旅行 | `37-copy-confirm-date.png` | 复制为新旅行后跳转 `?copy=1` 日期确认页：横幅说明清单已保留（均为未打包），日期为空待确认 |
| 空状态 | `42-trips-empty.png` | 新用户“我的旅行”空状态：“还没有旅行，创建第一个旅行”与“新建旅行”按钮，真实 0 个旅行 |
| 窄屏适配 | `21` / `31` / `35` | 390px 宽度下的个人中心、必带物品与清单预览页，无横向溢出 |

### 8.2 全部截图索引（01 ~ 42）

| 编号 | 文件 | 说明 |
| --- | --- | --- |
| 01 | `01-login.png` | 登录页：品牌区 + 表单 + 演示账号快捷填入 |
| 02 | `02-dashboard.png` | 工作台：进行中旅行、倒计时、三项指标、提醒与最近模板 |
| 03 | `03-trips.png` | 我的旅行：状态标签、倒计时、打包进度与重量 |
| 04 | `04-trip-form.png` | 新建旅行：两段式表单与右侧实时概览 |
| 05 | `05-workspace.png` | 清单工作台：头卡指标、左侧筛选与构成、右侧清单行、底部操作条 |
| 06 | `06-generate-preview.png` | 清单生成预览：天气、降权提示、规则依据、逐项勾选 |
| 07 | `07-add-item.png` | 添加物品弹窗：从公共物品库选择或添加自定义物品 |
| 08 | `08-apply-template.png` | 套用模板弹窗：选择模板并即时预览明细 |
| 09 | `09-review.png` | 复盘页：使用率、统计块、逐项标记与多带重量 |
| 10 | `10-items.png` | 公共物品库：多条件筛选与分页 |
| 11 | `11-templates.png` | 模板与历史：模板卡片、公共 / 我的标签、套用与编辑入口 |
| 12 | `12-admin-empty.png` | 管理员账号（无个人旅行）的工作台空状态 |
| 13 | `13-workspace-locked.png` | 已完成旅行的清单工作台：锁定提示与只读清单 |
| 14 | `14-admin-item-form.png` | 管理员新增公共物品表单 |
| 15 | `15-preview-fallback.png` | 天气不可用时的季节规则降级提示（不编造天气） |
| 16 | `16-register.png` | 注册页 |
| 17 | `17-register-validation.png` | 注册页字段校验提示 |
| 18 | `18-register-duplicate.png` | 注册重复用户名提示“用户名已存在” |
| 19 | `19-account-profile.png` | 个人中心基本信息 |
| 20 | `20-account-password-error.png` | 修改密码：原密码错误被拦截 |
| 21 | `21-account-mobile.png` | 390px 宽度的个人中心 |
| 22 | `22-user-items-loading.png` | 必带物品加载中：骨架屏 + “正在读取必带物品汇总…” |
| 23 | `23-user-items-empty.png` | 必带物品空状态：真实 0 件 / 0kg 与引导文案 |
| 24 | `24-user-item-validation.png` | 添加必带物品表单校验：名称 / 数量 / 重量逐项拦截 |
| 25 | `25-user-item-form.png` | 添加必带物品表单（名称、分类、数量、单重、默认带入、备注） |
| 26 | `26-user-items-list.png` | 我的必带物品列表工作区 |
| 27 | `27-user-item-duplicate.png` | 重复必带物品：409 提示“已存在，是否编辑数量？”与“编辑数量”按钮 |
| 28 | `28-user-items-filter.png` | 必带物品按分类 / 启用状态筛选与重置 |
| 29 | `29-preview-user-default.png` | 生成预览合并个人必带（“个人必带”徽章 + 合并说明） |
| 30 | `30-workspace-personal-source.png` | 清单工作台：来源统计中的“个人必带” |
| 31 | `31-user-items-mobile.png` | 390px 窄屏：必带物品纵向卡片行与开关 |
| 32 | `32-trip-preview.png` | 清单预览页：概览统计、生成依据、按分类分组的预览项与确认栏 |
| 33 | `33-workspace-category-weight.png` | 清单工作台：超重 0.21kg 与最重分类随身杂物 1.2kg（占 99.2%），头卡分类重量条 |
| 34 | `34-preview-empty-save.png` | 空预览保存提示：红色横幅“预览中没有可加入清单的物品…” |
| 35 | `35-preview-mobile.png` | 390px 宽度的清单预览页 |
| 36 | `36-workspace-category-weight.png` | 清单工作台：头卡分类重量汇总条、超重值与最重分类、倒计时同屏 |
| 37 | `37-copy-confirm-date.png` | 复制为新旅行后的日期确认页（横幅说明 + 日期为空 + Toast） |
| 38 | `38-packing-mode.png` | 打包模式开启：仅显示未打包项、进度 0/3 |
| 39 | `39-all-packed.png` | 已全部打包空状态与“退出打包模式” |
| 40 | `40-preview-disabled-default.png` | 停用必带后的新旅行生成预览（不再带入身份证） |
| 41 | `41-template-applied.png` | 模板套用后的清单工作台（3 项“模板复用”） |
| 42 | `42-trips-empty.png` | 我的旅行空状态（新用户 0 个旅行） |

---

## 九、验收与交付自检

### 9.1 验收要点对照（均已在真实环境验证）

| # | 验收要点 | 实测结论 | 明细位置 |
| --- | --- | --- | --- |
| 1 | 未登录拦截 | 未带 Token 访问任意业务接口返回 401 `请先登录后再操作` | 测试报告 13.1 / 13.2 |
| 2 | 越权访问 | 跨用户访问旅行 / 必带 / 模板返回 403；管理员不能看他人旅行、普通用户不能维护物品库 | 13.1 / 13.2、`docs/04` 第 6 节 |
| 3 | 用户名重复 | 注册已存在用户名返回 409 `用户名已存在` | 13.1 / 13.2 |
| 4 | 密码加密 | `user.password_hash` 为 BCrypt `$2a$` 60 位哈希，接口不回传密码；改密后旧密码失效 | 13.1 / 13.2 |
| 5 | 日期倒置 | 返程日期早于出发日期在新建 / 编辑时均被 400 拦截，同一天允许 | 13.1 / 13.2 |
| 6 | 重复必带物品 | 同用户同名称同分类 409 并带回已有记录，可一键转编辑 | 13.1 / 13.2 |
| 7 | 停用必带不影响历史 | 停用只改 `enabled=0`；历史清单与汇总不变；新旅行预览不带回该物品 | 13.1 / 13.2、截图 40 |
| 8 | 生成预览去重 | 按名称（忽略大小写）+ 分类唯一；个人必带优先于公共规则；预览不落库 | 13.1 / 13.2 |
| 9 | 空预览保存 | 空列表 / 未传 `items` 返回 400，前端确认按钮拦截并提示 | 13.1 / 13.2、截图 34 |
| 10 | 超重统计 | 分类重量之和 = 总重量；超重值 = 总重 − 预算；最重分类唯一标记 | 13.1 / 13.2、截图 36 |
| 11 | 模板套用 | 套用写入 `TEMPLATE / packed=0 / used_flag=0` 且可编辑；删除模板不影响已生成清单 | 13.1 / 13.2、截图 41 |
| 12 | 复制旅行 | 新旅行日期置空待确认，清单项 `packed=0、used_flag=0`，补日期后恢复全部功能 | 13.1 / 13.2、截图 37 |
| 13 | 打包模式 | `GET /items?packed=0` 只返回未打包项；勾选后列表递减、进度更新，全部打包显示“已全部打包” | 13.1 / 13.2、截图 38 / 39 |
| 14 | 空状态 | 我的旅行、必带物品、清单工作台、预览、打包完成均有真实空状态与下一步入口 | 13.1 / 13.3、截图 23 / 34 / 39 / 42 |
| 15 | Loading | 必带物品加载展示 5 行骨架屏与“正在读取必带物品汇总…”，完成后显示真实数据 | 13.1 / 13.3、截图 22 |
| 16 | 接口失败提示 | 500 时显示“必带物品加载失败 + 后端错误信息 + 重新加载”，点击可恢复；400 / 401 / 403 / 404 / 409 均有明确中文提示 | 13.1 / 13.3 |

最终回归结果：接口测试 359 项（阶段 1 ~ 5：44 + 94 + 63 + 67 + 91）、浏览器端到端 137 项（23 + 7 + 36 + 29 + 27 + 15）全部通过；`sql/init.sql` 可一键复位演示库（2 个账号、10 个分类、49 件公共物品、3 段演示旅行、2 个模板、4 条必带物品）。

### 9.2 代码说明文档索引（本次扩展相关章节）

| 内容 | 位置 |
| --- | --- |
| 数据库新增 `user_item`（我的必带物品）表结构、字段、唯一索引、外键与汇总口径 | `docs/02-数据库设计.md` §2.8；`README.md`「五、关键设计说明」 |
| 注册 `POST /api/auth/register`、登录 `POST /api/auth/login` | `docs/01-接口文档.md` §2.1、§2.2 |
| 个人中心 `GET/PUT /api/me`、`PUT /api/me/password` | `docs/01-接口文档.md` §2.3 ~ §2.5 |
| 个人中心必带物品接口（列表与汇总 / 新增 / 编辑 / 启停 / 删除） | `docs/01-接口文档.md` §2.6.1 ~ §2.6.5 |
| 生成清单合并规则（个人必带优先、同名同分类去重、停用不带回、天气追加去重） | `docs/01-接口文档.md` §5.1；`docs/03-结课报告.md` §5.9 |
| 批量保存流程（预览不落库 → 确认后 `POST /items/batch` 写入 `packed=0、used_flag=0`、保留四种 `source`） | `docs/01-接口文档.md` §5.2；`docs/03-结课报告.md` §5.1 / §5.10；`README.md`「五」 |
| 阶段 4 接口：复制旅行 `POST /api/trips/{id}/copy`、保存 / 套用模板、打包筛选、分类重量与 `daysUntilStart` | `docs/01-接口文档.md` §4.6、§5.3、§6.1、§8.3、§8.4 |
| 验收截图说明（16 项验收点对应截图 + 42 张全索引） | `README.md`「八、验收截图说明」；`docs/04-测试报告.md` §13.5 |
| 测试清单与最终回归（16 项验收点、91 项接口、15 项浏览器、全量 496 项） | `docs/04-测试报告.md` §13 |

### 9.3 提交包说明

- 压缩包命名：`学号_姓名_行囊清单_轨道B.zip`（提交前把“学号 / 姓名”替换为本人信息，并同步补填到本文件开头与结课报告开头）。
- 包内根目录：`backend/`、`frontend/`（源码，不含 `node_modules`、`dist`、`target`、`.idea`、`static` 构建产物）、`sql/`（初始化与增量 SQL）、`scripts/`（一键构建脚本）、`docs/`（接口 / 数据库 / 结课报告 / 测试报告与 42 张截图）、`README.md`（代码说明文档）。
- 压缩包内不含：`node_modules`、`target`、`dist`、`static`、`.idea`、`.git`、`.workbuddy`、`.e2e`、日志与旧压缩包。
- 解压后从 `README.md`「一、快速开始」按序执行：导入 `sql/init.sql` → 一键构建（`bash scripts/build.sh` 或 `.\scripts\build.ps1`，会自动安装前端依赖）→ `java -jar backend/target/xingnang-backend-1.0.0.jar` → 访问 `http://127.0.0.1:8080`（演示账号 `demo / 123456`，管理员 `admin / 123456`）。
