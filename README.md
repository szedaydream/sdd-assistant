# SDD规格书助手

第一次拿到项目请先看：[组员先看.md](组员先看.md)。下面是完整说明。

按[SPEC.md](SPEC.md) v0.6实现的P0+P1可演示版本。技术栈为Java 17+Spring Boot 3.5.16+MySQL 8，页面使用Thymeleaf服务端渲染。

## 已实现功能

- 邀请码注册、登录、退出；BCrypt密码哈希
- 每个用户只能查看、修改、删除自己的项目
- 项目与一句话需求录入
- 规则模板生成四要素规格草稿：功能描述、输入输出、约束条件、验收标准
- 质量检查：缺项、模糊表述、验收标准不可验证、提示词注入风险
- 产品/开发/测试/安全四角色规则审查，问题带P0/P1/P2优先级
- P0问题未关闭不能确认；必须人工点击确认
- 确认后保存规格快照，导出提示词、验收清单、下载SPEC.md/REVIEW.md/prompt.txt
- 归档记录查看
- P1：版本历史、字段对比、回滚为新草稿
- P1：模板库（登录、列表、文件上传、天气海报）和“一键示例项目”
- P1：一键导出Vibe Coding包（SPEC.md、REVIEW.md、AGENT_PROMPT.md、ACCEPTANCE.md、SDD-PACK-README.md）
- P1：前端“模型设置”页，按登录账号配置API地址、模型和密钥，只对当前账号生效
- P1：模型设置页“测试连通性”；项目表单6个字段和规格草稿4个字段都能用AI辅助生成（根据上下文，可选填写提示词）
- 可选AI接口：账号配置优先，未配置时使用部署者环境变量，失败自动降级到规则模板
- 安全项：参数化SQL、CSRF、输出转义、登录限速与IP维度封锁、会话超时、统一错误页、CSP安全头
- 公网加固：SSRF地址校验、AI响应2MB上限、AI调用频率限制、项目/版本/字段长度边界、密码强度校验、Tomcat 10.1.60；详见[SECURITY-FIXES.md](SECURITY-FIXES.md)

## 环境

- JDK 17及以上（本机使用JDK 25.0.4.1，编译目标17）
- Maven 3.9+
- MySQL 8（数据库账号和密码请填写在本地`.env`文件中，不要提交到仓库）
- 端口默认9090，可用环境变量`PORT`修改

## 启动步骤

### 方式A：Windows一键启动（推荐）

首次使用前，把`.env.example`复制为`.env`，填写自己的MySQL密码、一个至少12位的随机邀请码`APP_INVITE_CODE`。`.env`已加入`.gitignore`，不要提交。

然后双击项目根目录的`启动.bat`（或`start.bat`），脚本会：

1. 检查Java、Maven和MySQL；
2. 如果MySQL没启动会自动尝试启动本机便携版MySQL；
3. 执行`db/schema.sql`检查表结构；
4. 自动执行`mvn package`编译最新代码；
5. 启动应用并自动打开`http://localhost:9090/login`。

如果系统已经运行，双击后只会打开浏览器。拉取GitHub最新代码后，先运行`stop.bat`停止旧实例，再双击`启动.bat`，脚本会重新编译并启动最新版本。

### 方式B：Docker一键启动

安装了Docker Desktop的组员，先把`.env.example`复制为`.env`，填写`MYSQL_ROOT_PASSWORD`、`DB_PASSWORD`、`APP_INVITE_CODE`、`APP_CRYPTO_KEY`，再双击`docker-start.bat`，或执行：

```powershell
docker compose up -d --build
```

启动后访问`http://localhost:9090/login`。停止：

```powershell
docker compose down
```

本机用Docker的HTTP访问时，在`.env`中设置`COOKIE_SECURE=false`；公网HTTPS部署保持`COOKIE_SECURE=true`。

`APP_CRYPTO_KEY`必须是32字节随机密钥的Base64编码（或64位十六进制），不要用普通口令。可以这样生成：

```bash
openssl rand -base64 32
```

### 方式C：手动启动

1. 启动MySQL。
2. 初始化数据库：

```powershell
cd "D:\lessons\软件安全\大作业\SDD规格书助手"
D:\lessons\J2EE\mysql-8.0.28\bin\mysql.exe -u root -p --default-character-set=utf8mb4 < db\schema.sql
```

3. 构建：

```powershell
cd "D:\lessons\软件安全\大作业\SDD规格书助手"
D:\lessons\J2EE\lab1\apache-maven-3.9.16\bin\mvn.cmd -DskipTests package
```

4. 启动：

```powershell
java -jar target\sdd-assistant-0.1.0.jar
```

浏览器打开：http://localhost:9090/login

邀请码不要写在代码或README里，请通过本地环境变量或`.env`中的`APP_INVITE_CODE`提供，至少12位随机字符串。首次启动时由`DataInitializer`写入数据库哈希：

```powershell
$env:APP_INVITE_CODE="你自己的至少12位随机邀请码"
$env:DB_PASSWORD="你的MySQL密码"
java -jar target\sdd-assistant-0.1.0.jar
```

注意：邀请码已在数据库保存哈希后，修改环境变量不会覆盖旧码，需要换库或删除`invite_codes`表记录。

## 环境变量

| 变量 | 默认值 | 说明 |
|---|---|---|
| `PORT` | 9090 | 服务端口 |
| `DB_HOST` | localhost | MySQL主机 |
| `DB_PORT` | 3306 | MySQL端口 |
| `DB_NAME` | sdd_assistant | 数据库名 |
| `DB_USER` | root | 数据库账号 |
| `DB_PASSWORD` | 必填 | 数据库密码，写在本地`.env` |
| `APP_INVITE_CODE` | 必填 | 至少12位随机邀请码，写在本地`.env` |
| `APP_INVITE_MAX_USES` | 50 | 邀请码最大使用次数 |
| `APP_INVITE_EXPIRE_DAYS` | 7 | 邀请码有效天数 |
| `AI_BASE_URL` | 空 | OpenAI兼容接口基础地址，如`https://api.deepseek.com/v1` |
| `AI_API_KEY` | 空 | 模型API密钥，只从环境变量读取 |
| `AI_MODEL` | 空 | 模型名，如`deepseek-chat` |
| `COOKIE_SECURE` | true | 会话Cookie的Secure属性；公网HTTPS保持true，本机HTTP联调时可显式设为false |
| `AI_ALLOW_PRIVATE_HOSTS` | false | 是否允许账号配置本机/内网AI地址，演示默认禁止 |
| `APP_CRYPTO_KEY` | 必填（Docker） | 32字节随机主密钥的Base64编码或64位十六进制；本机Windows启动不填时会在`APP_CRYPTO_KEY_FILE`生成本地密钥文件，Docker部署需在`.env`设置 |
| `APP_CRYPTO_KEY_FILE` | `.sdd-crypto.key` | 本地加密主密钥文件路径，不要提交到代码仓库 |
| `TRUSTED_PROXIES` | `127.0.0.1,::1,0:0:0:0:0:0:0:1` | 只有这些反向代理的`X-Forwarded-For`才用于限速；Caddy与应用同机时保持默认 |

AI三个环境变量可以作为部署者默认配置；任一为空且账号没有自己的配置时，系统只用规则模板。登录后可在顶部“模型设置”页填写自己的API地址、模型和密钥，配置只对当前登录账号生效并保存到数据库，密钥用AES-GCM加密，页面不回显，也不写入日志。AI调用失败时页面会显示降级提示，核心流程不受影响。

## 演示流程

1. 用邀请码注册用户A，登录。
   也可以直接点击“一键示例项目”，系统会创建天气海报示例项目并生成草稿。
2. 新建项目，功能名称为“天气海报生成”，需求填写：`做一个天气海报生成功能，要分享方便`。
3. 点击“生成规格草稿”，能看到四要素草稿，其中带若干“待补充”。
4. 点击“查看/编辑规格”，直接去审查页可看到质量检查和P0问题。
5. 修改草稿，例如：
   - 输入输出：输入城市、日期、天气数据；输出1080x1920 PNG海报。
   - 约束条件：30秒内最多生成3次；天气数据缺失时显示提示；输入只按文本处理并校验参数。
   - 验收标准：当输入城市和日期时，系统在3秒内生成1080x1920的PNG海报，失败时显示错误提示。
6. 保存草稿，点击“运行四角色审查”，P0问题关闭后点击“确认规格并归档”。
7. 在导出页复制提示词、下载Markdown文件，查看归档记录。
   点击“下载Vibe Coding包”下载zip，解压到你的代码项目根目录，让DSH/ClaudeCode先读SPEC.md和AGENT_PROMPT.md。
8. 在项目详情页点击“版本历史”，可以查看v1/v2，点击“与最新版对比”查看差异；点击“回滚为新草稿”会把旧版本复制成新的草稿版本。
9. 注册用户B，登录后访问用户A的项目地址，应提示“项目不存在或无权访问”。
10. 登录用户A，在顶部点击“模型设置”，填写自己的DeepSeek/OpenAI兼容API地址、模型和密钥后保存；只对用户A生效，退出后重新登录仍然保留；在用户B下看不到用户A的配置。

## 目录说明

```
SDD规格书助手/
├─ SPEC.md                 规格书 v0.6
├─ REVIEW.md               审查记录
├─ README.md               本文件
├─ db/schema.sql           数据库初始化脚本
├─ pom.xml                 Maven配置
├─ src/main/java/...       Java源码
├─ src/main/resources/     Thymeleaf页面、CSS、配置
└─ TEST-REPORT.md          验收测试记录
```

## 公网部署要点

推荐一台Linux云服务器 + Docker Compose + Caddy自动HTTPS：

1. `.env`使用随机强密码和新的邀请码；
2. 应用只映射`127.0.0.1:9090`，MySQL不映射到宿主机；
3. Caddy监听80/443并反向代理到`127.0.0.1:9090`；
4. 安全组只开放22、80、443；
5. 上线前检查CSP、HTTPS、Cookie Secure、SSRF拦截和登录锁定。

完整操作步骤见[DEPLOY.md](DEPLOY.md)。

## 已知限制

- 演示账号未实现，改用“一键示例项目”方便体验；当前P0保留确认快照和归档记录。
- 登录限速和注册限速是内存实现，重启后清零；多实例部署需要改为Redis等共享存储。
- 未实现找回密码、文件上传、只读分享链接和MCP/插件接入。
- 真实AI接口已验证（DeepSeek兼容接口和`deepseek-flash`）：模型在“生成规格草稿”时生成四要素草稿；质量检查和四角色审查仍由规则模板完成，最终需人工确认。无AI时核心流程仍可完整运行。
