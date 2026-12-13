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
- 东方财富不复权日 K 线同步（限流时自动切换腾讯行情接口）
- 公告同步：巨潮资讯公告列表 → PDF 下载 → SHA-256 → MinIO

日 K 线接口限流时，会自动切换到腾讯行情接口。

> 本项目包含公告 PDF 与 MinIO 对象存储；公司资料、板块、行业等旧功能不再包含。

> **硬盘空间警告**：公告 PDF 体积很大，实测前 10 只股票约产生 **8 GB** PDF。同步全部股票前，请先确认硬盘剩余空间是否足够。
>
> 检查硬盘：
>
> ```bash
> df -h
> ```
>
> MinIO 数据目录所在的硬盘必须有足够空间；按股票数量增长，长期全市场同步建议预留 TB 级空间。

## 技术栈

| 组件          | 版本/说明                  |
|-------------|------------------------|
| Java        | 25                     |
| Spring Boot | 4.2.0                  |
| Army        | 0.6.8-SNAPSHOT         |
| PostgreSQL  | 18                     |
| Maven       | 3.9+                   |
| AKTools     | 基于 AKShare 的 HTTP 数据服务 |
| MinIO       | 公告 PDF 对象存储            |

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
        │   ├── runner/DataPullRunner.java 启动后自动拉数据
        │   ├── config/             Army 数据源/事务和 MinIO 配置
        │   ├── domain/             数据库实体
        │   ├── dao/                DAO 接口与 Army 实现
        │   ├── service/            同步业务编排
        │   └── support/            AKTools、MinIO、CNINFO PDF 工具
        ├── main/resources/
        │   ├── application.yaml    数据库、AKTools、MinIO 配置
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

## 第 3.1 步：启动 MinIO（公告 PDF 需要）

公告同步会把 PDF 上传到 MinIO；没有 MinIO 时，股票和 K 线仍能同步，但公告文件无法保存。

> **同步前先确认硬盘空间**：公告 PDF 很大，前 10 只股票就可能达到 **8 GB**。请先执行 `df -h` 检查 MinIO
> 数据目录所在硬盘的剩余空间；空间不足时不要启动公告同步。

### 3.1.1 使用 Docker 启动

```bash
docker run -d --name stock-minio \
  -p 9000:9000 \
  -p 9001:9001 \
  -e MINIO_ROOT_USER=minioadmin \
  -e MINIO_ROOT_PASSWORD=minioadmin123 \
  -v stock-minio-data:/data \
  minio/minio:latest server /data --console-address ":9001"
```

验证 API：

```bash
curl -f http://127.0.0.1:9000/minio/health/live
```

返回成功（HTTP 200）即可。

浏览器打开控制台：

```text
http://127.0.0.1:9001
```

用 `minioadmin / minioadmin123` 登录。

> 如果本机已经有 MinIO，不要重复启动。先确认它的 API 端口、access-key、secret-key，再与下面的配置保持一致。

### 3.1.2 配置 MinIO

打开：

```text
stock/src/main/resources/application.yaml
```

确认：

```yaml
stock:
  minio:
    endpoint: http://127.0.0.1:9000
    access-key: minioadmin
    secret-key: minioadmin123
    bucket: stock
```

说明：

- `endpoint` 是 MinIO API 地址，不是控制台地址
- 常见端口是 `9000`，控制台是 `9001`；`9090` 没有监听时不能上传
- `bucket` 不需要手动创建，应用第一次上传时会自动创建 `stock`

如果 MinIO 账号不允许自动建桶，先在控制台手动创建 `stock` bucket。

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

确保三个服务都还开着：

```text
终端 A：AKTools，监听 127.0.0.1:18080
终端 B：PostgreSQL，监听 127.0.0.1:5432
终端 C：MinIO，API 监听 127.0.0.1:9000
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
2. 同步缺失的日 K 线
3. 同步公告列表、下载 PDF、上传 MinIO
```

这些步骤会按顺序执行。

第一次运行数据量很大，可能需要几分钟到几十分钟；中途不要关闭 AKTools 和 PostgreSQL。

`data_pull_log` 和 `stock_disclosure_pull_log` 会记录已经处理过的日期，下次启动会跳过已完成的部分。K
线按股票逐只增量同步，已同步到最新交易日的股票不会重复请求。公告按股票和公告日期增量同步，同一只股票同一天不会重复拉取。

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

## 公告同步教程

> **先确认硬盘空间**：公告 PDF 占用空间很大，前 10 只股票约 **8 GB**。同步前请执行 `df -h`，确认 MinIO
> 数据目录所在硬盘有足够空间；空间不足时不要同步公告。

公告同步入口：

```java
StockDisclosureService#

syncDisclosures()
```

`DataPullRunner` 在股票主数据和日 K 线之后调用它。

### 1. 同步流程

```text
data_pull_log（ANNOUNCEMENT）
  -> 查询待同步股票
  -> stock_disclosure_pull_log（按股票、日期）
  -> AKTools stock_zh_a_disclosure_report_cninfo
  -> stock_disclosure_download_record（先落一条待下载记录）
  -> 下载巨潮 PDF
  -> 计算 SHA-256
  -> 上传 MinIO
  -> stock_disclosure（成功解析出的公告）
```

### 2. 增量范围

每只股票：

```text
最新一条公告日期 -> startDate
没有公告时使用 stock.listing_date
endDate = 今天
```

起始日期使用最新公告日期本身，不额外加一天，这样同一天新增或修正的公告也能再次拉到。

完成一只股票后写入：

```text
stock_disclosure_pull_log(stock_id, date)
```

### 3. 表与唯一键

| 表                                  | 作用      | 唯一键                                        |
|------------------------------------|---------|--------------------------------------------|
| `stock_disclosure`                 | 公告主记录   | `(stock_id, file_hash, announcement_date)` |
| `stock_disclosure_pull_log`        | 单股票拉取日志 | `(stock_id, date)`                         |
| `stock_disclosure_download_record` | 公告下载记录  | `(stock_id, announcement_date, url)`       |

`stock_disclosure_download_record` 在下载前就会插入，初始 `file_hash` 和 `object_path` 为 `null`；下载并上传成功后回填。

### 4. MinIO 对象路径

```text
disclosure/{exchange}/{code}/{yyyyMMdd}/{sha256}.pdf
```

例如：

```text
disclosure/sh/600000/20261209/9130a7de...d4622.pdf
```

PDF 内容相同会得到相同 SHA-256，因此对象路径相同，不会重复上传。

### 5. 失败时会发生什么

下载失败：

```text
fileHash   = null
objectPath = null
```

该公告不会生成 `stock_disclosure`，但会在 `stock_disclosure_download_record` 留一条记录。

上传失败：

```text
fileHash   = 有值
objectPath = null
```

日志会记录具体的下载或上传异常；不会因为单条公告失败中断其它股票。

排查：

```sql
select stock_id, announcement_date, title, url, file_hash, object_path
from stock_db.stock_disclosure_download_record
where file_hash is null
   or object_path is null
order by announcement_date desc;
```

### 6. 公告相关日志

应用日志关键字：

```text
调用 AKTOOL 获取 ... 公告
从数据源下载 公告
MinIO 上传
disclosure sync failed
```

如果看到：

```text
CNINFO PDF download failed
```

重点检查：

1. 巨潮公告链接是否可访问
2. PDF 地址是否为 `static.cninfo.com.cn`
3. 网络是否能访问巨潮
4. 该公告是否已经被删除或变更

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

### 10. `Connection refused` 连接 9000

MinIO 没启动，或端口不是 `9000`。

```bash
curl -f http://127.0.0.1:9000/minio/health/live
```

Docker：

```bash
docker ps | grep minio
docker start stock-minio
```

如果容器映射的是别的端口，`application.yaml` 的 `stock.minio.endpoint` 必须同步修改。

### 11. 公告上传失败 / bucket 不存在

检查：

```bash
curl -f http://127.0.0.1:9000/minio/health/live
```

确认 `application.yaml` 中的：

```yaml
stock:
  minio:
    endpoint: http://127.0.0.1:9000
    access-key: minioadmin
    secret-key: minioadmin123
    bucket: stock
```

与 MinIO 容器一致。

应用会自动创建 `stock` bucket；如果账号没有建桶权限，在 MinIO 控制台手动创建。

### 12. `CNINFO PDF download failed`

说明公告列表拿到了，但 PDF 下载失败。

排查顺序：

```text
1. 公告 URL 是否仍可访问
2. 巨潮 static.cninfo.com.cn 是否可访问
3. 是否被网络/代理拦截
4. 公告是否已删除或链接变更
```

失败记录会保留在：

```sql
select stock_id, announcement_date, title, url, file_hash, object_path
from stock_db.stock_disclosure_download_record
where file_hash is null or object_path is null
order by announcement_date desc;
```

---

## 当前数据来源

| 数据             | 来源                                                  |
|----------------|-----------------------------------------------------|
| 股票列表           | AKShare（上交所、深交所、北交所）                                |
| 停牌/复牌          | 东方财富 `stock_tfp_em`                                 |
| 退市股票           | 上交所、深交所退市列表                                         |
| 日 K 线          | 东方财富 `stock_zh_a_hist_em`                           |
| K 线限流 fallback | 腾讯 `stock_zh_a_hist_tx`                             |
| 公告列表           | AKShare `stock_zh_a_disclosure_report_cninfo`（巨潮资讯） |
| 公告 PDF         | 巨潮资讯 `static.cninfo.com.cn`                         |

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
