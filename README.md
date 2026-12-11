# my-stock

> **数据库访问**：本项目使用 [Army](https://github.com/PillArmy/army) 访问 PostgreSQL 数据库。

[中文](#中文教程)

> **免责声明**：本项目仅用于个人学习与研究，不得用于商业用途，不构成任何投资建议。数据来自公开渠道，请遵守数据源网站的服务条款及相关法律法规。

---

## 中文教程

这个项目用 Java 拉取 A 股数据（股票列表、K 线、公司信息、公告和公告 PDF），存进本地 PostgreSQL，PDF 存在本地 MinIO。
按下面第 0 到第 5 步做，就能把数据拉到自己的电脑上。

> 说明：本项目用 [Army](https://github.com/PillArmy/army) 作为 ORM。跟着做完，你也会顺带看到 Army 的
> Criteria API、MetaModel 和编程式事务是怎么用的。

### 开始前：安装必备工具

| 软件         | 版本要求  | 用途                   |
|------------|-------|----------------------|
| JDK        | 25    | 运行 StockApp，编译 Army  |
| Maven      | 3.9+  | 编译项目                 |
| Python     | 3.10+ | 运行 AKTools（股票数据 SDK） |
| PostgreSQL | 18    | 存数据                  |
| MinIO      | 最新版   | 存公告 PDF              |
| Git        | 任意    | 克隆项目                 |

下面命令以 macOS 为例（Linux 换成对应包管理器；Windows 需要把 classpath 里的 `:` 换成 `;`）。

**安装 JDK 25 和 Maven**

```bash
brew install openjdk@25 maven

# openjdk@25 是 keg-only，Homebrew 不会自动加进 PATH
echo 'export JAVA_HOME="$(brew --prefix openjdk@25)"' >> ~/.zshrc
echo 'export PATH="$JAVA_HOME/bin:$PATH"' >> ~/.zshrc
source ~/.zshrc
```

**确认版本**

```bash
java -version    # 需要 25
mvn -version     # 需要 3.9+，且 Java version 显示 25
python3 --version
git --version    # 没有 git 时先执行 xcode-select --install
```

> `mvn -version` 里的 Java version 不是 25 时先别继续，否则编译会报 `release version 25 not supported`。

### 第 0 步：把项目代码拿到本地

```bash
git clone https://github.com/qinarmy-zoro/my-stock.git ~/my-stock
cd ~/my-stock
```

后面所有命令都默认在这个目录下执行；仓库地址不同就换成你实际的地址。

### 第 1 步：安装 Python SDK（AKTools）

AKTools 是 AKShare 的 HTTP 服务版。Java 通过 HTTP 调它，所以数据抓取能力其实来自 Python 的 AKShare。

```bash
# 1. 创建独立的 Python 虚拟环境（只需执行一次）
python3 -m venv ~/.local/share/aktools-venv

# 2. 安装 AKTools（会自动安装 AKShare）
~/.local/share/aktools-venv/bin/pip install -U pip
~/.local/share/aktools-venv/bin/pip install -U aktools

# 3. 验证
~/.local/share/aktools-venv/bin/python -c "import aktools, akshare; print(aktools.__version__, akshare.__version__)"
```

### 第 2 步：安装对象存储（MinIO）

MinIO 用来存公告 PDF。下面两种方式任选一种。

**方式 A：macOS 直接安装**

```bash
brew tap minio/stable
brew install minio/stable/minio

mkdir -p ~/minio-data
MINIO_ROOT_USER=minioadmin MINIO_ROOT_PASSWORD=minioadmin123 \
  minio server ~/minio-data --address :9000 --console-address :9001
```

`minio server` 会一直占用当前终端，**不要关这个终端**；启动成功后会打印 `API: http://127.0.0.1:9000`。

**方式 B：Docker**

```bash
docker run -d --name minio \
  -p 9000:9000 -p 9001:9001 \
  -e MINIO_ROOT_USER=minioadmin \
  -e MINIO_ROOT_PASSWORD=minioadmin123 \
  -v ~/minio-data:/data \
  minio/minio server /data --console-address ":9001"
```

- API 地址：`http://127.0.0.1:9000`
- 管理台：`http://127.0.0.1:9001`，账号 `minioadmin` / `minioadmin123`

桶（bucket）`stock` 不用手动创建，StockApp 第一次启动时会自动建。

**关于账号**：上面的 `MINIO_ROOT_USER` / `MINIO_ROOT_PASSWORD` 在 MinIO 启动时就会自动创建超级用户
`minioadmin`（密码 `minioadmin123`），所以**不需要再手动建用户**。项目默认就用这个账号，正好对应
`application.yaml` 里的 `stock.minio.access-key` / `stock.minio.secret-key`。

如果你不想让应用直接用超级用户，可以创建一对独立的访问密钥：

1. 打开管理台 <http://127.0.0.1:9001>，用 `minioadmin` / `minioadmin123` 登录。
2. 左侧菜单进入 **Access Keys**，点 **Create access key**，生成一对新的 Access Key / Secret Key。
3. 把 [stock/src/main/resources/application.yaml](stock/src/main/resources/application.yaml) 里的
   `stock.minio.access-key` / `stock.minio.secret-key` 改成新生成的值，然后重启 StockApp。

### 第 3 步：用 command.txt 里的命令启动 SDK

打开 [stock/src/main/resources/command.txt](stock/src/main/resources/command.txt)，内容就是这一条：

```bash
cd ~ && env -u AKTOOLS_TOKEN ~/.local/share/aktools-venv/bin/python -m uvicorn aktools.main:app --host 127.0.0.1 --port 18080
```

在终端里执行它，并**保持这个终端不要关**。第 5 步启动 StockApp 之前，这个服务必须一直开着。

验证：

```bash
curl -s http://127.0.0.1:18080/api/public/stock_zh_a_spot_em | head -c 200
```

能返回一段 JSON 就说明 SDK 正常（第一次调用要从上游抓数据，可能要十几秒）。也可以打开 <http://127.0.0.1:18080/docs> 看接口文档。

> `env -u AKTOOLS_TOKEN` 的作用是清掉可能存在的 token 环境变量，让本地服务免鉴权访问。

### 第 4 步：创建 PostgreSQL schema 和用户

**安装并启动 PostgreSQL 18**

```bash
brew install postgresql@18
brew services start postgresql@18

# postgresql@18 是 keg-only，psql 也要手动加入 PATH
echo 'export PATH="$(brew --prefix postgresql@18)/bin:$PATH"' >> ~/.zshrc
source ~/.zshrc

# 确认数据库已启动（输出 accepting connections 即可）
pg_isready -h 127.0.0.1 -p 5432
```

或使用 Docker：

```bash
docker run -d --name stock-pg \
  -p 5432:5432 \
  -e POSTGRES_PASSWORD=postgres \
  postgres:18
```

**创建用户和 schema**

用超级用户连上数据库。两种安装方式的超级用户不同：

```bash
# Homebrew 方式：超级用户就是你自己的 macOS 用户名，不加 -U 即可
psql -h 127.0.0.1 -d postgres

# Docker 方式：超级用户是 postgres
psql -h 127.0.0.1 -U postgres -d postgres
```

本机没装 `psql` 时，Docker 方式可以进容器执行：`docker exec -it stock-pg psql -U postgres -d postgres`。

在 psql 里执行：

```sql
CREATE ROLE army_w LOGIN PASSWORD 'army123';
CREATE SCHEMA IF NOT EXISTS stock_db AUTHORIZATION army_w;
GRANT CONNECT ON DATABASE postgres TO army_w;
```

> 如果执行 `CREATE ROLE` 时提示 role 已存在，说明之前建过，跳过这一句即可。

退出 psql，验证新用户能连上、schema 已建好：

```bash
PGPASSWORD=army123 psql -h 127.0.0.1 -U army_w -d postgres \
  -c "select current_user;" \
  -c "select schema_name from information_schema.schemata where schema_name = 'stock_db';"
```

表结构不用手写。项目配置了 `army.stock.ddl.mode: UPDATE`，StockApp 启动时会根据实体类自动建表。

这些连接信息要和 [stock/src/main/resources/application.yaml](stock/src/main/resources/application.yaml) 一致：

```yaml
spring:
  datasource:
    url: jdbc:postgresql://127.0.0.1:5432/postgres?currentSchema=stock_db
    username: army_w
    password: army123
```

如果你改了用户名、密码或端口，记得同步修改这个文件。

### 第 5 步：启动 StockApp

**5.1 先安装 Army 依赖**

项目依赖 `io.qinarmy:army-*:0.6.8-SNAPSHOT`，它还没有发布到 Maven 中央仓库，需要从源码安装一次：

```bash
git clone https://github.com/PillArmy/army.git /tmp/army
cd /tmp/army
mvn -DskipTests clean install
cd ~/my-stock
```

> 如果安装出来的版本号不是 `0.6.8-SNAPSHOT`，请把本项目根目录 `pom.xml` 里的 `army.version` 改成实际安装的版本。

**5.2 编译并生成运行时 classpath**

确认当前在项目根目录（能看到 `pom.xml` 的那一层），然后执行：

```bash
cd ~/my-stock
mvn -q -DskipTests -pl stock -am compile
mvn -q -pl stock dependency:build-classpath -Dmdep.outputFile="${PWD}/stock/target/cp.txt"
```

**5.3 启动**

```bash
java -cp "stock/target/classes:$(cat stock/target/cp.txt)" io.zoro.stock.StockApp
```

看到类似 `Started StockApp` 的日志就说明启动成功了。服务端口是 `8090`。

**启动后会发生什么**

StockApp 会自动开始“三步同步”（增量行情 → 历史补全 → 字段修复），数据会被逐步写入 `stock_db`。
第一次跑数据量很大，耗时会比较久；中途停掉也没关系，下次启动会从断点继续。

另开一个终端查看进度：

```bash
# 当前/最近一次同步的汇总
curl -s http://127.0.0.1:8090/api/sync/summary

# 各阶段断点（total_count / done_count）
curl -s http://127.0.0.1:8090/api/sync/checkpoints

# 直接查库：股票数量是否在增长
PGPASSWORD=army123 psql -h 127.0.0.1 -U army_w -d postgres \
  -c "select count(*) from stock_db.stock;"
```

**手动触发同步（可选）**

| 方法   | 地址                                      | 用途           |
|------|-----------------------------------------|--------------|
| POST | `/api/sync/full`                        | 全市场全量同步（异步）  |
| POST | `/api/sync/stock/{code}`                | 只同步一只股票      |
| POST | `/api/sync/announcements/repair?days=2` | 只补最近两天公告（异步） |
| POST | `/api/sync/announcements/pdfs`          | 只重试公告 PDF 下载 |
| GET  | `/api/sync/verify`                      | 全市场完整性检查     |

例如：

```bash
curl -X POST "http://127.0.0.1:8090/api/sync/announcements/repair?days=2"
```

如果你只想先启动服务、不想自动跑同步，可以加参数：

```bash
java -cp "stock/target/classes:$(cat stock/target/cp.txt)" io.zoro.stock.StockApp \
  --stock.sync.auto-run=false
```

### 常见问题

| 现象                                                | 原因               | 处理                                                            |
|---------------------------------------------------|------------------|---------------------------------------------------------------|
| `Cannot resolve io.qinarmy:army-*:0.6.8-SNAPSHOT` | Army 快照未安装       | 按第 5.1 步从源码安装                                                 |
| 数据接口返回 403 / 502                                  | 上游（巨潮、东财）按 IP 限流 | 等几分钟；或调大 `stock.aktools.request-interval-ms`、调小 `concurrency` |
| `Connection refused` 连不上 9000                     | MinIO 没启动        | 重新执行第 2 步                                                     |
| 8090 端口被占用                                        | 已有进程在跑           | `lsof -i :8090` 找到进程并停掉                                       |
| 启动报 schema 不存在                                    | 第 4 步没做或名字不一致    | 确认 `stock_db` 已创建且 `application.yaml` 指向它                     |

### 关于 Army

本项目的数据访问层完全基于 Army：

- 实体：`BaseDomain` + `@Table` / `@Column`
- 查询：`SQLs.query()` 等 Criteria API + 注解处理器生成的 `*_` MetaModel
- 事务：`TransactionTemplate` 编程式事务

- 项目主页：<https://github.com/PillArmy/army>
- 官网：<https://qinarmy.io>

---
