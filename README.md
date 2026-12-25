# 行囊清单 · 旅行行李规划与打包系统

一个面向个人旅行者的行李规划与打包工具：出发前按交通方式、天数、季节、活动与目的地类型生成清单预览，打包时实时统计件数、总重与超重，旅行结束后复盘哪些东西没用到，下次同类行程自动降低这些物品的推荐权重。

登录后直接进入工作台，系统围绕三件事展开：**这次带什么、装到哪了、上次哪些没用上**。

- 技术栈：Spring Boot 2.7.18（Java 8）+ Spring MVC + MyBatis（XML Mapper）+ MySQL 8 + JWT；Vue 3 + Pinia + Vite 6 + vue-router + axios
- 仓库地址：<https://github.com/slx0140/xingnang-packing-planner>
- 演示账号：`demo / 123456`（普通用户）、`admin / 123456`（管理员），详见[快速开始](#快速开始)

## 界面预览

| 工作台                                                      | 清单工作台                                                       |
| -------------------------------------------------------- | ----------------------------------------------------------- |
| ![工作台](docs/screenshots/02-dashboard.png)                | ![清单工作台](docs/screenshots/05-workspace.png)                 |
| **清单生成预览**                                               | **复盘**                                                      |
| ![清单生成预览](docs/screenshots/06-generate-preview.png)      | ![复盘](docs/screenshots/09-review.png)                       |
| **我的必带物品**                                               | **生成预览合并个人必带**                                              |
| ![我的必带物品](docs/screenshots/26-user-items-list.png)       | ![生成预览合并个人必带](docs/screenshots/29-preview-user-default.png) |
| **清单预览页（可增删预览项）**                                        | **工作台分类重量、超重定位与倒计时**                                        |
| ![清单预览页](docs/screenshots/32-trip-preview.png)           | ![分类重量](docs/screenshots/36-workspace-category-weight.png)  |
| **复制为新旅行：确认新日期**                                         | **打包模式（仅显示未打包）**                                            |
| ![复制旅行确认日期](docs/screenshots/37-copy-confirm-date.png)   | ![打包模式](docs/screenshots/38-packing-mode.png)               |
| **套装依赖带入与高风险遗漏提示**                                       | **工作台：依赖项 / 遗漏补充项与改重**                                      |
| ![套装依赖带入](docs/screenshots/45-preview-omission-risk.png) | ![工作台依赖与遗漏补充](docs/screenshots/49-workspace-after-edit.png) |

> 全部 54 张截图位于 [`docs/screenshots/`](docs/screenshots/)，均为系统真实运行画面；逐张说明见 [`docs/04-测试报告.md`](docs/04-测试报告.md)。


## 功能特性

| 模块       | 能力                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    |
| -------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 登录与鉴权    | 账号密码登录、BCrypt 校验、JWT（HS256，载荷含用户 id 与 role）无状态鉴权、拦截器校验（放行 `/api/auth/**`）、401 自动跳登录并带 `redirect`、侧栏退出登录                                                                                                                                                                                                                                                                                                                                                                                                               |
| 注册与个人中心  | 注册（用户名唯一、两次密码一致校验、手机号/邮箱格式校验）、注册后自动登录；个人中心三标签（基本信息 / 修改密码 / 必带物品）：查看与修改姓名、邮箱、手机号，修改密码（校验原密码后重新 BCrypt 加密）；登录态用 Pinia 管理并持久化，刷新后保持                                                                                                                                                                                                                                                                                                                                                                                     |
| 我的必带物品   | 维护每次出行都要带的个人物品：名称、分类、默认数量（1~99）、单件重量（0.01~20kg）、是否默认带入、是否启用、备注；同一用户同名称同分类查重（409 提示“已存在，是否编辑数量”，`data` 带回已有记录，页面可一键转为编辑数量）；启用且“默认带入”的物品在生成新清单预览时自动并入并优先于公共规则；停用保留记录但新旅行不再自动带入，历史清单不受影响；顶部汇总“已启用必带 X 件，默认总重 Y kg”由 SQL 全量统计，不随筛选变化；所有接口 userId 只取 JWT，越权返回 403                                                                                                                                                                                                                                                        |
| 工作台      | 规划中 / 打包中 / 已完成计数、进行中旅行（打包优先）、接下来出发、未打包必需品提醒、最近模板，数据全部来自 `GET /api/dashboard`                                                                                                                                                                                                                                                                                                                                                                                                                                         |
| 旅行管理     | 列表（状态 Tab、关键词搜索、分页、按打包优先排序，日期待确认的副本排后）、新建、编辑、删除、**一键复制为新旅行**（保留目的地 / 交通 / 活动 / 预算与清单快照，`packed=0、used_flag=0`，日期置空待确认；未补日期前生成 / 天气返回 400，补齐后恢复）；表单校验（名称与目的地必填、出发 / 返程日期必填、结束日期不早于开始日期、天数 ≤ 30、活动 1~6 个、预算 0.5~50kg，可选目的地类型）；新建提交后进入清单预览页，副本进入 `/trips/{id}/edit?copy=1` 日期确认流程                                                                                                                                                                                                                                      |
| 清单生成（规则） | 先合并当前用户“启用且默认带入”的个人必带物品（个人设置优先，同名称同分类替代公共规则），再按天数、季节（出发至返程覆盖的月份推导）、交通方式、活动标签匹配公共物品库；必需品始终纳入；输出的是**预览**（含 `name / category / quantity / weight / source / note / essential` 等字段），确认后才批量写入；空列表保存返回明确错误                                                                                                                                                                                                                                                                                                                  |
| 清单预览页    | 独立页面 `/trips/{id}/preview`：按分类分组展示预览项，可勾选 / 取消、调数量、移除、添加自定义预览项（名称 / 分类 / 数量 / 单件重量 / 备注，重复添加会提示）、恢复默认建议；实时显示已选件数与预计新增重量；空预览或未勾选任何项时确认不保存并给出明确提示；确认后批量保存并跳转清单工作台；含“依赖带入”徽章 / 统计 / 筛选与“高风险遗漏检测”面板（缺失项只提示不自动插入，支持单条 / 全部补充、检测失败重试）                                                                                                                                                                                                                                                                                       |
| 套装依赖     | `item_dependency` 表与 `GET /api/items/{id}/dependencies`：生成预览时对每个候选递归展开依赖（`enabled=1` 且条件标签为空或命中当前旅行活动 / 交通），`visited` 防环、最大深度 5，同名同分类去重（已存在只补备注）；新依赖项 `source=DEPENDENCY`、`parentItemId / parentName` 记录父物品、数量取配置、重量取库默认、勾选跟随父项；取消 / 移除主项不强制删依赖；批量保存保留来源与父项（六种 `source`）                                                                                                                                                                                                                                              |
| 高风险遗漏    | `omission_rule` 表（预置 6 条规则，含交通、天数区间、活动标签、目的地类型条件与 HIGH / MEDIUM 级别）：生成预览后匹配规则，缺失项写入 `riskItems`（`ruleId / ruleName / itemName / category / severity / message / matchedText / itemId / weight`）只提示不自动插入，无匹配返回 `[]`；`POST /api/trips/{id}/check-omissions` 按当前勾选动态复检，`POST /api/trips/{id}/items/apply-omissions` 接收规则 ID 或风险项直接补充到 `trip_item`（`source=OMISSION`、`packed=0`、`used_flag=0`，按名称 + 分类去重、重新校验条件与归属）；管理员只读 `GET /api/omission-rules`，普通用户 403，无修改接口；`trip` 可选字段 `destinationType`（未标注 / 海滨 / 城市 / 山地 / 雪原） |
| 天气驱动     | 主源 Open-Meteo（免费无需 Key，覆盖未来约 15 天）；主源不可用（超时、断网、解析失败或目的地查不到坐标）时自动切换备用源 wttr.in（按坐标或目的地名称查询，覆盖今天起 3 天），两个来源均免费无需 Key。按温度加保暖外套 / 保暖内衣，按降雨加雨伞（登山为雨衣），按高温加遮阳帽 / 防晒霜，并抑制不合时宜的冬季保暖推荐；天气追加项按名称 + 分类去重；两个来源均不可用、目的地无法解析或超出预报窗口时自动降级为季节规则并明确提示；预览与弹窗以青绿色提示条标注实时来源（`weatherSource=LIVE` / `LIVE_BACKUP`，备用源显示“已结合目的地天气（备用源）…”与“主天气源暂不可用”说明），降级时显示琥珀色提示且不编造数据 |
| 复盘降权     | 旅行完成并标记未使用后，下次同活动标签（有交集）的行程生成时，对非必需品按未使用比例降低推荐权重、默认不勾选、排序靠后并写明原因；证件、药品等必需品永不降权                                                                                                                                                                                                                                                                                                                                                                                                                                        |
| 清单工作台    | 增删改物品、数量步进 / 输入、单件重量行内“改重”、备注行内编辑、勾选打包、按分类 / 未打包 / 已打包 / 必需品 / 关键词筛选、来源统计（规则 / 手动 / 模板套用 / 个人必带 / 套装依赖 / 遗漏补充，仅 >0 显示）、依赖项显示“来自「X」套装依赖”、实时打包进度、总重与预算、超重提醒、出发倒计时（后端 `daysUntilStart`）、未打包必需品名单、重量按“单件 × 数量”展示；**打包模式开关**：开启后只请求并显示未打包项（`GET /items?packed=0`），勾选后列表递减、进度与剩余件数同步，全部打包显示“已全部打包”并可直接退出；头卡“分类重量”汇总条展示各分类重量 / 占比 / 最重标记，超重时提示超重值与最重分类                                                                                                                                                                       |
| 物品库      | 全部用户可浏览、搜索、按分类 / 类型 / 季节 / 活动筛选、分页；管理员可新增、编辑、删除（含标签规范化与引用保护）；普通用户只读                                                                                                                                                                                                                                                                                                                                                                                                                                                   |
| 模板与历史    | 从清单保存模板（`trip_item → template / template_item`，归属当前用户，公共模板仅管理员可设）、套用模板到旅行（校验模板归属与旅行可编辑，写入 `source=TEMPLATE、packed=0、used_flag=0`，自动合并已有物品，套用后可继续编辑）、查看模板明细、编辑名称 / 公共属性、删除二次确认（删除模板只删模板与明细，已生成的旅行清单不变）；历史行程可跳转复盘或工作台，也可一键“复制为新旅行”                                                                                                                                                                                                                                                                                      |
| 体验细节     | 全局 Toast、确认弹窗、骨架屏 / 按钮 Loading、空状态、表单校验、403 / 404 / 409 友好提示、窄屏自适应（≤ 980px 抽屉侧栏）                                                                                                                                                                                                                                                                                                                                                                                                                                      |

## 技术栈

**后端**

| 组件          | 版本 / 说明                                                                                |
| ----------- | -------------------------------------------------------------------------------------- |
| JDK         | 1.8（开发环境 1.8.0_514）                                                                    |
| Spring Boot | 2.7.18（`spring-boot-starter-web`、`spring-boot-starter-validation`）                     |
| MyBatis     | `mybatis-spring-boot-starter` 2.3.1，XML Mapper 位于 `backend/src/main/resources/mapper/` |
| MySQL       | 8.0（`mysql-connector-java` 8.0.33）                                                     |
| 鉴权          | `jjwt`（HS256）无状态 Token + 自定义 `JwtInterceptor`；密码使用 `spring-security-crypto` 的 BCrypt   |
| 其他          | Lombok、Maven 3.9                                                                       |

**前端**

| 组件    | 版本 / 说明                            |
| ----- | ---------------------------------- |
| Vue   | 3.5 + Vite 6                       |
| 状态与路由 | Pinia 3（登录态持久化）、vue-router 4（路由守卫） |
| 请求与图标 | axios 1.7、lucide-vue-next（矢量图标）    |
| 样式    | 浅灰底 + 深青单主色，未使用 UI 组件库             |
| 环境    | Node.js 22 / npm 10                |

前端构建产物由脚本复制到 `backend/src/main/resources/static/`，由 Spring Boot 同源提供；同时 `SpaController` 将 `/login`、`/dashboard`、`/trips/{id}` 等前端路由转发到 `index.html`。

## 快速开始

### 1. 环境要求

| 组件            | 版本（开发环境实测）        |
| ------------- | ----------------- |
| JDK           | 1.8.0_514（Java 8） |
| Maven         | 3.9.16            |
| MySQL         | 8.0.46            |
| Node.js / npm | 22.23.4 / 10.9.9  |

### 2. 初始化数据库

确认本机 MySQL 已启动。脚本与后端默认连接 `127.0.0.1:3306`、`root / 123456`（本地默认值，可用环境变量覆盖，见下文“配置项”）。

```bash
mysql -h127.0.0.1 -P3306 -uroot -p123456 --default-character-set=utf8mb4 < sql/init.sql
```

脚本会重建 `xingnang` 库与 10 张表，并写入演示数据（2 个账号、10 个分类、52 件公共物品、3 段演示旅行、2 个模板及 46 条模板明细、4 条「我的必带物品」、6 条套装依赖、6 条遗漏规则），末尾输出各表条数用于自检。重复执行即可恢复为初始演示状态。

如果库里已有自己的旅行数据、不想重建，可依次执行增量脚本升级表结构（保留现有数据、均可重复执行）：

```bash
mysql -h127.0.0.1 -P3306 -uroot -p123456 --default-character-set=utf8mb4 < sql/upgrade-v2-stage1.sql
mysql -h127.0.0.1 -P3306 -uroot -p123456 --default-character-set=utf8mb4 < sql/upgrade-v2-stage2.sql
mysql -h127.0.0.1 -P3306 -uroot -p123456 --default-character-set=utf8mb4 < sql/upgrade-v2-stage4.sql
mysql -h127.0.0.1 -P3306 -uroot -p123456 --default-character-set=utf8mb4 < sql/upgrade-v2-stage6.sql
```

> 脚本分别对应：`user` 表补 `email / phone`；新建 `user_item` 表；`trip.start_date / end_date` 改为允许为空；新建 `item_dependency`、`omission_rule` 并为 `trip` 补 `destination_type`、为 `trip_item` 补 `parent_item_id / parent_name`（含预置数据）。

### 3. 构建并启动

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

启动后监听 `http://127.0.0.1:8080`，直接访问 <http://127.0.0.1:8080> 即可使用完整系统。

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

| 角色   | 用户名     | 密码       | 说明                                                                                                                                                      |
| ---- | ------- | -------- | ------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 普通用户 | `demo`  | `123456` | 林晓。已有 3 段演示旅行：「三亚看海 5 日」打包中、「西安 4 日城市漫游」规划中（空清单，用来演示生成预览）、「成都 4 日慢慢逛」已完成（已标 2 件未使用物品，用来演示复盘与降权）；个人中心预置 4 条「我的必带物品」（身份证、充电宝默认带入；蒸汽眼罩启用但不自动带入；常用药（个人）已停用） |
| 管理员  | `admin` | `123456` | 周屿。没有个人旅行，可维护公共物品库和公共模板；不能查看或修改其他用户的旅行与必带物品                                                                                                             |

登录页提供“点击即可填入”的演示账号卡片，也可从登录页进入注册页创建新账号（用户名 3-20 位且唯一、密码 6-20 位、BCrypt 存储），注册成功自动登录。

### 6. 配置项与环境变量

`backend/src/main/resources/application.yml` 中的连接信息与密钥均支持环境变量覆盖（未设置时使用本地默认值，便于直接运行）：

| 环境变量                  | 默认值                                        | 说明                                         |
| --------------------- | ------------------------------------------ | ------------------------------------------ |
| `SERVER_PORT`         | `8080`                                     | 后端监听端口                                     |
| `DB_URL`              | `jdbc:mysql://127.0.0.1:3306/xingnang?...` | 数据库连接串（库名可改）                               |
| `DB_USERNAME`         | `root`                                     | 数据库用户名                                     |
| `DB_PASSWORD`         | `123456`                                   | 数据库密码                                      |
| `APP_JWT_SECRET`      | 演示用默认密钥                                    | JWT 签名密钥，**正式部署务必改成自己的长随机串**               |
| `APP_WEATHER_ENABLED` | `true` | 天气总开关；设为 `false` 时直接走季节规则降级 |
| `APP_WEATHER_BACKUP_ENABLED` | `true` | 主源不可用时是否自动尝试备用源 wttr.in（覆盖今天起 3 天） |
| `APP_WEATHER_GEOCODING_URL` / `APP_WEATHER_FORECAST_URL` / `APP_WEATHER_BACKUP_URL` | Open-Meteo / wttr.in 官方地址 | 主源地理编码、主源预报与备用源地址，可替换为代理或镜像 |

```bash
# 示例：使用自己的数据库密码启动
DB_PASSWORD=your_password APP_JWT_SECRET=your_long_random_secret \
  java -jar backend/target/xingnang-backend-1.0.0.jar
```

> 数据库初始化脚本 `sql/init.sql` 里的演示密码（`123456`）与 BCrypt 哈希仅用于本地演示，请勿复用到真实环境。

## 目录结构

```
.
├── README.md                     ← 本文件
├── .gitignore / .gitattributes / .editorconfig
├── scripts/
│   ├── build.sh                  ← 一键构建（Git Bash / WSL / macOS / Linux）
│   └── build.ps1                 ← 一键构建（Windows PowerShell）
├── sql/
│   ├── init.sql                  ← 建库建表 + 索引 + 外键 + 演示数据 + 条数自检（全新库）
│   ├── upgrade-v2-stage1.sql     ← 增量迁移：user 表补 email / phone
│   ├── upgrade-v2-stage2.sql     ← 增量迁移：新建 user_item 表
│   ├── upgrade-v2-stage4.sql     ← 增量迁移：trip.start_date / end_date 改为允许为空
│   └── upgrade-v2-stage6.sql     ← 增量迁移：新增 item_dependency / omission_rule、trip.destination_type、trip_item.parent_item_id / parent_name 与预置数据
├── backend/
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/xingnang/
│       │   ├── common/           ← Result、PageResult、LoginUser、UserContext(ThreadLocal)
│       │   ├── config/           ← WebMvcConfig(拦截器 + CORS)、PasswordConfig(BCrypt)
│       │   ├── controller/       ← Auth / Me / UserItem / Trip / TripItem / Item / Category / Template / Dashboard / OmissionRule / Spa
│       │   ├── dto/              ← 入参对象（Validation 注解）
│       │   ├── entity/           ← 10 张表对应实体
│       │   ├── exception/        ← BizException、GlobalExceptionHandler
│       │   ├── interceptor/      ← JwtInterceptor
│       │   ├── mapper/           ← MyBatis Mapper 接口
│       │   ├── service/          ← Auth / UserItem / Trip / TripItem / Item / Template / RuleEngine / Dependency / Omission / Weather / TripGuard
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
└── docs/
    ├── 01-接口文档.md
    ├── 02-数据库设计.md
    ├── 03-项目报告.md
    ├── 04-测试报告.md
    └── screenshots/              ← 真实运行截图（54 张）
```

## 核心实现说明

- **权限校验在业务层统一收口**：所有涉及旅行的接口先经过 `TripGuard.requireTrip(tripId, currentUserId)` 校验归属（不存在 404、非本人 403），清单项再经 `requireItem` 反查所属旅行；管理员也不能查看或修改他人的旅行。
- **总重量口径**：`trip_item.weight` 存的是**单件重量**，总重 = `SUM(weight * quantity)`，由 `GET /api/trips/{id}/summary` 聚合返回，前端不做统计口径的二次计算（仅预览弹窗里对“本次新增后的预计总重”做加法展示）。自定义物品强制填写重量。
- **生成的是预览不是结果**：`POST /api/trips/{id}/generate-items` 不写库，返回 `GeneratePreviewVO`（含每项建议、原因、是否降权、是否清单中已有、套装带入项 `dependencyCount`、高风险遗漏列表 `riskItems` 与合计、预计超重）；用户确认后由 `POST /api/trips/{id}/items/batch` 一次性写入并自动合并已有项。
- **状态机**：创建为 `PLANNING` → 首次勾选打包自动变为 `PACKING` → 点击结束变为 `COMPLETED` 并把 `used_flag` 重置为 1（默认都用了）→ `COMPLETED` 状态清单锁定，可“重新开启打包”回到 `PACKING`（保留已标记的复盘结果）。
- **复盘降权口径**：统计当前用户**已完成**行程中与本次活动标签有交集的记录，按 `item_id`（自定义物品按 `名称 + 分类`）汇总未使用次数，`未使用占比 ≥ 0.5` 才降权，权重 `clamp(1 − 0.5 × 未使用占比 − 0.1 × (未使用次数 − 1), 0.2, 0.9)`；必需品不参与。重新开启打包中的行程暂不计入历史，再次结束会重置复盘标记。
- **异常与响应**：统一 `Result<T>{code, message, data}`，`code = 0` 成功，非 0 与 HTTP 状态码一致；重复添加（409）时 `data` 携带已存在项，前端据此弹“合并数量”确认后带 `merge: true` 重试。
- **个人中心接口不接受 userId 参数**：`GET /api/me`、`PUT /api/me`、`PUT /api/me/password` 路径和请求体里都没有用户 id，服务端只认 JWT 解析出的 `UserContext.userId()`；因此其他用户即使伪造请求体里的 `id / userId` 也只能改到自己。「我的必带物品」5 个接口同样只认 JWT，并在改 / 停用 / 删除前校验 `user_item.user_id` 归属（不存在 404、非本人 403）。
- **我的必带物品与生成合并口径**：个人必带存 `user_item`；顶部“已启用必带 X 件，默认总重 Y kg”统计的是 `enabled=1 且 always_include=1` 的记录条数与 `SUM(default_weight × default_quantity)`，由 `GET /api/me/items` 的 SQL 对当前用户**全量**统计，分类 / 状态筛选只影响 `items` 列表。生成预览时先并入当前用户“启用且默认带入”的个人必带（`source = USER_DEFAULT`、`essential = true`、默认勾选、`note` 取个人备注），再匹配公共物品库规则；公共物品若与某条个人必带同 `名称（去首尾空格、忽略大小写）+ 分类` 则跳过并计入 `userOverriddenCount`。预览保存时 `USER_DEFAULT` 项保留个人设置的数量与单件重量（即使关联了公共物品的 `item_id`）。停用（`enabled=0`）保留记录，但新旅行预览不再自动带入该物品——同名同分类的公共规则（含天气追加项）也不会把它带回，规则说明写明停用项未带入；删除只动 `user_item`，不影响已生成的 `trip_item` 快照、历史清单与复盘。
- **预览页 → 批量保存 → 清单工作台**：新建旅行提交后进入独立预览页 `/trips/{id}/preview`（`TripPreviewView.vue`），预览接口只读不落库；用户可在页内勾选、改数量、移除预览项、添加自定义预览项（`source=MANUAL`）后确认，`POST /api/trips/{id}/items/batch` 按提交项写入（保留 `USER_DEFAULT / RULE / TEMPLATE / MANUAL / DEPENDENCY / OMISSION` 六种来源，其中依赖项写入 `parentItemId / parentName`，`packed=0、used_flag=0`，来源为空或未知时兜底，重复项合并数量），空列表返回 400 `请至少选择一项要加入清单的物品`。保存后跳到清单工作台，工作台只展示 `GET /api/trips/{id}/summary` 的后端汇总：`totalWeight` 与分类重量均按 `SUM(weight × quantity)` 计算，并返回 `categoryWeights[]`（含 `itemCount / quantity / weight / percent / heaviest`）、`heaviestCategory / heaviestCategoryWeight / heaviestCategoryPercent` 与 `overweightAmount`（超重值），前端据此显示超重提示与“最重分类”，不自行累加。
- **模板保存 / 套用 / 删除**：`POST /api/trips/{id}/save-template` 把当前 `trip_item` 复制到 `template / template_item`，模板归属 JWT 当前用户；`POST /api/trips/{id}/apply-template/{templateId}` 校验模板归属（本人或公共）与旅行可编辑，逐项写入 `trip_item`，统一 `source=TEMPLATE、packed=0、used_flag=0`，同名同分类自动合并数量，套用后与模板解耦、可继续编辑。删除模板只级联删除 `template_item`，不触碰 `trip_item`。
- **一键复制旅行**：`POST /api/trips/{id}/copy` 在同一事务里新建旅行（标题追加“（副本）”、复制目的地 / 交通 / 活动 / 预算）并复制全部清单项（保留 `itemId/name/category/quantity/weight/note/source`，`packed=0、used_flag=0`）；**日期列写入 `NULL`**、清空缓存天气、`status=PLANNING`，返回 `TripCopyVO{id, sourceTripId, title, copiedCount, needsSchedule}`。`trip.start_date / end_date` 因此放开为可空（仅复制路径会产生空日期，新增 / 编辑仍校验必填）；副本在补齐日期前调用 `generate-items` / `weather` 返回 400 `请先补充出发和返程日期，再生成清单或获取天气`，补齐后恢复，列表排序把“未完成且无日期”的副本排后。
- **打包模式**：前端开关只切换数据源为 `GET /api/trips/{id}/items?packed=0`（服务端既有 `packed` 条件，不新增接口）；勾选打包后该项从当前列表移除并重新拉取 `summary`，未打包列表递减、进度与“还有 N 件未打包”同步；`summary.unpackedCount = 0 且 totalCount > 0` 时展示“已全部打包”空状态并可直接退出打包模式；关闭开关重新展示全部项，勾选状态以服务端为准。
- **分类重量与出发倒计时展示**：`summary.categoryWeights[]` 由 SQL `GROUP BY category` 按 `SUM(weight × quantity)` 汇总（各项之和等于 `totalWeight`），头卡“分类重量”汇总条逐项显示重量 / 占比，最重分类用琥珀底与“最重”徽章标出；超重时总重卡片给出超重值与最重分类。`TripVO.daysUntilStart` 由服务端按 `LocalDate.now()` 实时计算（无日期或 `COMPLETED` 为 `null`，当天出发为 0，进行中为负），不建提醒表、不落库；前端优先使用后端值，无日期显示“日期待确认 / 待定日期”。
- **套装依赖展开与父项存储**：`item_dependency` 记录“主物品 → 依赖物品 + 数量 + 条件标签”；生成预览在 USER_DEFAULT + RULE、天气调整与停用过滤后调用 `RuleEngineService.expandDependencies`：`enabled=1` 且 `condition_tag` 为空或按逗号拆分命中当前旅行活动 / 交通的配置才生效；BFS 递归，`visited` 用 `name.trim().toLowerCase() + "|" + category.trim()` 防环，最大深度 5（根深度 0，≥5 不再展开子级）；已存在于候选或清单的同键项只补 `note` 不重复；新依赖项 `source=DEPENDENCY`、`selected` 跟随父项（已存在或父项降权则不勾选）、`weight` 取库默认、不参与复盘降权。父子关系采用 `trip_item.parent_item_id`（FK `item.id` ON DELETE SET NULL）+ `parent_name` 快照两列，不改 `note` 备注语义；`batch` 保存仅对 `DEPENDENCY` 写入父项（`parentName` 去空格截断 60），其余来源置 `NULL / ""`；复制旅行保留父项信息。
- **高风险遗漏检测与补充**：`omission_rule` 按交通方式、天数闭区间、活动标签、目的地类型匹配（空 / `NULL` 条件不限，填写条件全部满足），已带集合 = 清单已有物品 ∪ 预览已勾选项（统一键 `name.trim().toLowerCase() + "|" + category.trim()`）；缺失项只写入 `GeneratePreviewVO.riskItems`，不自动插入。`POST /api/trips/{id}/check-omissions` 按前端当前勾选复检（不落库）；`POST /api/trips/{id}/items/apply-omissions` 接收 `ruleIds` / `riskItems`，重新校验归属、可编辑、规则存在与启用、条件匹配后直接写入 `trip_item`（`source=OMISSION`、`packed=0`、`used_flag=0`、`quantity=1`、`weight` 取库默认或 `0.00`）并按名称 + 分类去重。前端补充成功后把该项在预览中标记为 `persisted`（“遗漏补充 + 清单已有 1 件”，不可重复勾选 / 移除，`save()` 跳过），避免与批量保存重复合并数量；工作台补齐单件重量行内修改，0kg 项也能修正。普通用户访问规则维护返回 403，无规则修改接口（POST 返回 405）。目的地类型采用 `trip.destination_type` 可选列（`'' / 海滨 / 城市 / 山地 / 雪原`），不按关键词猜测。
- **注册与密码口径**：用户名唯一索引 `uk_user_username` + 业务层查重（并发由唯一索引兜底返回 409「用户名已存在」）；密码 BCrypt 存储、绝不出现在接口返回中；修改密码必须先 `matches` 校验原密码。

## 已知边界

- 天气主源为 Open-Meteo 公开接口，覆盖未来约 15 天；主源不可用（超时、断网、解析失败或地理编码查不到坐标）时自动切换备用源 wttr.in，备用源覆盖今天起 3 天。两个来源都需要能访问外网；均不可用或行程日期超出预报窗口时会看到明确的降级提示，这是预期行为。
- 重量为按清单估算，页面已提示“是否超重以实际称重为准”；不包含行李箱自重，也不区分托运 / 随身额度。
- 暂未实现多人共享清单与自然语言解析。
- 修改密码后，旧 Token 在 7 天有效期内仍可使用（无状态 JWT，未做服务端黑名单；如需强制失效需增加 token 版本号或黑名单）。
- `trip.weather_text / weather_temp` 仅缓存最近一次成功获取的天气，目的地或日期变化后会清空并在下次生成时重新获取。
- 复制出的新旅行在补充出发 / 返程日期之前不会生成清单或获取天气（接口返回 400 并提示原因），补齐日期后功能全部恢复。
- “打包模式”是清单工作台的展示筛选（只请求 `packed=0` 的清单项），不改动旅行状态；所有物品打包后仍可关闭开关查看完整清单，或在底部“结束旅行，去复盘”。
- 删除模板只影响模板与模板明细；此前通过套用模板写入的清单项是独立快照，不受影响；同样，修改或删除公共物品库中的物品也不会改动已有旅行清单与模板。

## 文档

- [接口文档](docs/01-接口文档.md)：全部 REST 接口、请求 / 响应字段与错误码
- [数据库设计](docs/02-数据库设计.md)：10 张表结构、索引、外键与演示数据说明
- [项目报告](docs/03-项目报告.md)：需求分析、系统设计、实现细节与 40 张正文截图
- [测试报告](docs/04-测试报告.md)：各功能模块的接口与浏览器端到端测试记录
- 演示数据：见 [`sql/init.sql`](sql/init.sql) 与[演示账号](#5-演示账号)（`demo` 账号自带 3 段不同状态的旅行，可分别体验打包、生成预览与复盘降权）
