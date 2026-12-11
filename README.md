# my-stock

> **数据库访问**：本项目使用 [Army](https://github.com/PillArmy/army) 访问 PostgreSQL 数据库。
>
> **免责声明**：本项目仅用于个人学习与研究，不得用于商业用途，不构成任何投资建议。数据来自公开渠道，请遵守数据源网站的服务条款及相关法律法规。

## 这个项目做什么

`my-stock` 用 Java 从 AKTools 拉取 A 股数据，写入本地 PostgreSQL。

当前包含：

- 股票主数据同步
- 停牌/复牌信息同步
- 退市股票快照同步
- 股票状态更新
- 东方财富不复权日 K 线同步

日 K 线接口限流时，会自动切换到腾讯行情接口。

> 本项目不再包含 MinIO、公告 PDF、公司资料、板块、行业等旧功能。README 只按当前代码写。

## 技术栈

| 组件          | 版本/说明                  |
|-------------|------------------------|
| Java        | 25                     |
| Spring Boot | 4.2.0                  |
| Army        | 0.6.8-SNAPSHOT         |
| PostgreSQL  | 18                     |
| Maven       | 3.9+                   |
| AKTools     | 基于 AKShare 的 HTTP 数据服务 |

数据库访问层完全使用 Army：

- 实体：`BaseDomain` / `MinBaseDomain` + `@Table` / `@Column`
- 查询：Army Criteria API + 注解处理器生成的 `*_` MetaModel
- 事务：`TransactionTemplate` 编程式事务
- 建表：`army.stock.ddl.mode: UPDATE`，应用启动时自动建表/更新表

## 项目结构

```text
my-stock/
├── pom.xml                         父 POM，统一管理依赖版本
├── README.md
└── stock/
    ├── pom.xml
    └── src/
        ├── main/java/io/zoro/stock/
        │   ├── StockApp.java       启动类
        │   ├── DataPullRunner.java 启动后自动拉数据
        │   ├── config/             Army 数据源/事务配置
        │   ├── domain/             数据库实体
        │   ├── dao/                DAO 接口与 Army 实现
        │   ├── service/            同步业务编排
        │   └── support/            AKTools 客户端和工具类
        ├── main/resources/
        │   ├── application.yaml    数据库、AKTools 配置
        │   ├── command.txt         启动 AKTools 的命令
        │   └── AkTool.http         常用 AKTools 接口示例
        └── test/java/               DAO/Service 集成测试
```

---

# 傻瓜式安装教程

下面以 macOS 为例。Linux 把包管理器命令换成对应系统的即可；Windows 建议使用 WSL2，命令与 Linux 基本相同。

**请严格按顺序做。** 每一步都有验证命令，验证不通过不要进入下一步。

---

## 第 0 步：安装 Python 和 AKTools

Java 不直接抓网页，而是通过 HTTP 调用 AKTools；AKTools 再调用 AKShare。

### 0.1 创建独立虚拟环境

```bash
python3 -m venv ~/.local/share/aktools-venv
```

### 0.2 安装 AKTools

```bash
~/.local/share/aktools-venv/bin/pip install -U pip
~/.local/share/aktools-venv/bin/pip install -U aktools
```

### 0.3 验证安装

```bash
~/.local/share/aktools-venv/bin/python -c "import aktools, akshare; print(aktools.__version__, akshare.__version__)"
```

能输出两个版本号即可。

### 0.4 启动 AKTools

**单独打开一个新的终端窗口**，打开项目里的：

```text
stock/src/main/resources/command.txt
```

把文件里的命令整段复制出来，直接粘贴到终端执行。不要改路径，也不要拆成多行。

这条命令会启动 AKTools，并监听 `127.0.0.1:18080`。这个终端不要关，后面 Java 程序要靠它取数据。

### 0.5 验证 AKTools

再开一个终端：

```bash
curl -s http://127.0.0.1:18080/api/interfaces | head
```

能看到 JSON 数组就说明 AKTools 正常。

如果提示：

```text
Connection refused
```

说明 AKTools 没启动，或端口不是 `18080`。回到 3.4 检查。

> `env -u AKTOOLS_TOKEN` 会清掉可能存在的 token 环境变量，让本地服务免鉴权访问。

---

## 第 1 步：安装 PostgreSQL 18

### 方式 A：Homebrew（推荐 macOS）

```bash
brew install postgresql@18
```

把 `psql` 加入 PATH：

```bash
echo 'export PATH="$(brew --prefix postgresql@18)/bin:$PATH"' >> ~/.zshrc
source ~/.zshrc
```

启动数据库：

```bash
brew services start postgresql@18
```

验证：

```bash
pg_isready -h 127.0.0.1 -p 5432
```

输出：

```text
accepting connections
```

### 方式 B：Docker

```bash
docker run -d --name stock-pg \
  -p 5432:5432 \
  -e POSTGRES_PASSWORD=postgres \
  postgres:18
```

验证：

```bash
docker ps | grep stock-pg
```

### 1.1 创建数据库用户和 schema

Homebrew 方式：

```bash
psql -h 127.0.0.1 -d postgres
```

Docker 方式：

```bash
psql -h 127.0.0.1 -U postgres -d postgres
```

如果本机没有 `psql`，Docker 方式可以进入容器：

```bash
docker exec -it stock-pg psql -U postgres -d postgres
```

进入 `psql` 后，逐条执行：

```sql
CREATE USER army_w WITH PASSWORD 'army123';
CREATE SCHEMA IF NOT EXISTS stock_db AUTHORIZATION army_w;
GRANT CONNECT ON DATABASE postgres TO army_w;
```

如果提示：

```text
role "army_w" already exists
```

说明之前创建过，跳过 `CREATE USER` 这一条即可。

退出：

```sql
\q
```

### 1.2 验证新用户

```bash
PGPASSWORD=army123 psql -h 127.0.0.1 -U army_w -d postgres \
  -c "select current_user;" \
  -c "select schema_name from information_schema.schemata where schema_name = 'stock_db';"
```

应该能看到：

```text
army_w
stock_db
```

> 不要手动建表。项目配置了 Army 的 `ddl.mode: UPDATE`，`StockApp` 启动后会自动建表。

---

## 第 2 步：安装 Army 快照

项目依赖：

```text
io.qinarmy:army-*:0.6.8-SNAPSHOT
```

这个快照还没有发布到 Maven 中央仓库，必须先安装到本机 Maven 仓库一次。

```bash
git clone https://github.com/PillArmy/army.git ~/army
cd ~/army
mvn -DskipTests clean install
```

验证本机仓库里已经有 Army：

```bash
ls ~/.m2/repository/io/qinarmy/army-core/0.6.8-SNAPSHOT/
```

能看到 `army-core-0.6.8-SNAPSHOT.jar` 即可。

如果 Army 源码安装出来的版本不是 `0.6.8-SNAPSHOT`，打开项目根目录的 `pom.xml`，把：

```xml

<army.version>0.6.8-SNAPSHOT</army.version>
```

改成实际安装的版本，再继续。

---

## 第 3 步：检查配置文件

打开：

```text
stock/src/main/resources/application.yaml
```

确认数据库配置和你在第 1 步创建的一致：

```yaml
spring:
  datasource:
    url: jdbc:postgresql://127.0.0.1:5432/postgres?currentSchema=stock_db
    username: army_w
    password: army123
```

确认 AKTools 地址：

```yaml
stock:
  aktools:
    base-url: http://127.0.0.1:18080/api/public
```

如果你改过端口、用户名、密码，这里必须同步改。

可选参数：

```yaml
stock:
  aktools:
    concurrency: 4
    request-interval-ms: 1000
```

- `concurrency` 越小，请求越慢，但越不容易被限流
- `request-interval-ms` 是两次请求之间的最小间隔
- 东方财富 K 线触发 429 后会进入冷却，期间直接使用腾讯接口

---

## 第 4 步：编译项目

回到项目根目录：

```bash
cd ~/my-stock
```

执行编译：

```bash
mvn -q -DskipTests -pl stock -am compile
```

第一次会下载依赖，时间会长一些。

如果报：

```text
Cannot resolve io.qinarmy:army-*:0.6.8-SNAPSHOT
```

说明第 2 步没成功，回到第 2 步重新安装 Army。

---

## 第 5 步：生成运行时 classpath

```bash
mvn -q -pl stock dependency:build-classpath \
  -Dmdep.outputFile="${PWD}/stock/target/cp.txt"
```

验证文件存在：

```bash
ls stock/target/cp.txt
```

这个文件后面启动 Java 程序要用。

---

## 第 6 步：启动项目

确保两个服务都还开着：

```text
终端 A：AKTools，监听 127.0.0.1:18080
终端 B：PostgreSQL，监听 127.0.0.1:5432
```

然后回到项目根目录，执行：

```bash
cd ~/my-stock
java -cp "stock/target/classes:$(cat stock/target/cp.txt)" io.zoro.stock.StockApp
```

看到类似日志就说明启动成功：

```text
Started StockApp
```

### 启动后会自动做什么

`DataPullRunner` 会在启动后自动执行：

```text
1. 同步股票主数据
2. 同步当天停牌/复牌信息
3. 同步退市股票快照
4. 更新股票状态
5. 同步缺失的日 K 线
```

这些步骤会按顺序执行。

第一次运行数据量很大，可能需要几分钟到几十分钟；中途不要关闭 AKTools 和 PostgreSQL。

`stock_suspension_sync` 和 `data_pull_log` 会记录已经处理过的日期，下次启动会跳过已完成的部分。K
线按股票逐只增量同步，已同步到最新交易日的股票不会重复请求。

### 关于耗时和限流

东方财富 K 线接口有频率限制。如果看到：

```text
HTTP 429
```

程序会：

```text
记录冷却时间
当前 K 线改用腾讯接口
冷却期内不再请求东方财富 K 线
```

不要反复重启程序来“重试”，否则可能延长限流时间。

---

## 第 7 步：验证数据是否写进去了

打开新终端：

```bash
PGPASSWORD=army123 psql -h 127.0.0.1 -U army_w -d postgres
```

进入 psql 后执行：

```sql
-- 股票数量
select count(*) from stock_db.stock;

-- 当前停牌股票
select code, name, status
from stock_db.stock
where status = 'STOPT'
order by code
limit 20;

-- 停牌/复牌记录
select stock_id, suspend_start_date, suspend_end_date, expected_resume_date
from stock_db.stock_suspension
order by suspend_start_date desc
limit 20;

-- 日 K 线数量
select count(*) from stock_db.stock_candle;

-- 每只股票最新 K 线
select stock_id, max(date) as last_date
from stock_db.stock_candle
group by stock_id
order by last_date desc
limit 20;
```

退出：

```sql
\q
```

只要 `stock`、`stock_suspension`、`stock_candle` 都有数据，就说明整条链路跑通了。

---

## 日常使用

### 再次启动

只要环境没变，每次启动只需要：

```text
终端 A：打开 stock/src/main/resources/command.txt，复制里面的命令并执行
```

```bash
# 终端 B：启动项目
cd ~/my-stock
java -cp "stock/target/classes:$(cat stock/target/cp.txt)" io.zoro.stock.StockApp
```

PostgreSQL 如果已经设置为开机启动，不需要每次手动启动。

### 改了 Java 代码后

```bash
cd ~/my-stock
mvn -q -DskipTests -pl stock -am compile
mvn -q -pl stock dependency:build-classpath \
  -Dmdep.outputFile="${PWD}/stock/target/cp.txt"
```

然后重新启动 `StockApp`。

---

## 常见问题

### 1. `Cannot resolve io.qinarmy:army-*:0.6.8-SNAPSHOT`

Army 快照没有安装。

```bash
cd ~/army
mvn -DskipTests clean install
```

如果还没克隆：

```bash
git clone https://github.com/PillArmy/army.git ~/army
cd ~/army
mvn -DskipTests clean install
```

### 2. `Connection refused` 连接 18080

AKTools 没启动。

回到第 0.4 步启动 AKTools，确认：

```bash
curl -s http://127.0.0.1:18080/api/interfaces | head
```

### 3. `Connection refused` 连接 5432

PostgreSQL 没启动。

```bash
brew services start postgresql@18
pg_isready -h 127.0.0.1 -p 5432
```

Docker：

```bash
docker start stock-pg
```

### 4. `schema "stock_db" does not exist`

第 1.1 步没有创建 schema，或者 `application.yaml` 指向了别的 schema。

重新执行：

```sql
CREATE SCHEMA IF NOT EXISTS stock_db AUTHORIZATION army_w;
```

### 5. `password authentication failed for user "army_w"`

数据库密码和第 3 步配置不一致。

检查：

```bash
PGPASSWORD=army123 psql -h 127.0.0.1 -U army_w -d postgres -c "select 1;"
```

失败就重新创建/修改角色密码，并同步修改 `application.yaml`。

### 6. `HTTP 429` / 东方财富限流

说明东方财富行情接口被限流。

处理：

- 停止重复调用东方财富接口
- 等待 5 分钟以上，反复触发过则需要更久
- 确认程序使用的是腾讯 fallback
- 调大 `stock.aktools.request-interval-ms`
- 调小 `stock.aktools.concurrency`

不要通过反复重启来“重试”。

### 7. `Main method not found` / `ClassNotFoundException`

说明 classpath 不对。

重新生成：

```bash
cd ~/my-stock
mvn -q -DskipTests -pl stock -am compile
mvn -q -pl stock dependency:build-classpath \
  -Dmdep.outputFile="${PWD}/stock/target/cp.txt"
```

确认执行命令时位于项目根目录：

```bash
pwd
ls stock/target/classes/io/zoro/stock/StockApp.class
```

### 8. `Address already in use`，端口 18080

已经有 AKTools 在跑。

```bash
lsof -i :18080
```

如果确认是旧的 AKTools，停掉旧进程再启动；不要同时启动两个 AKTools。

### 9. 启动后没有数据

按顺序检查：

```text
1. AKTools 是否可访问 /api/interfaces
2. PostgreSQL 是否能连上 stock_db
3. 应用日志是否有 SQL 异常
4. stock 表是否有数据
```

先看 `stock` 表：

```sql
select count(*) from stock_db.stock;
```

如果股票表都是空的，问题在 AKTools 或股票列表同步；如果股票表有数据但 K 线为空，问题在 K 线同步或限流。

---

## 当前数据来源

| 数据             | 来源                        |
|----------------|---------------------------|
| 股票列表           | AKShare（上交所、深交所、北交所）      |
| 停牌/复牌          | 东方财富 `stock_tfp_em`       |
| 退市股票           | 上交所、深交所退市列表               |
| 日 K 线          | 东方财富 `stock_zh_a_hist_em` |
| K 线限流 fallback | 腾讯 `stock_zh_a_hist_tx`   |

所有日 K 线都保存**不复权真实价格**，不保存前复权/后复权数据。

## 关于 Army

- 项目主页：<https://github.com/PillArmy/army>
- 官网：<https://qinarmy.io>

本项目的数据访问层完全基于 Army，包含：

- 实体映射：`BaseDomain` + `@Table` / `@Column`
- 查询：`SQLs.query()` 等 Criteria API
- MetaModel：由注解处理器生成 `*_` 类
- 事务：`TransactionTemplate` 编程式事务
- 批量写入：`ON CONFLICT DO NOTHING` / `ON CONFLICT DO UPDATE`

---
