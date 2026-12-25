# 公网部署说明

## 推荐拓扑

浏览器 -> HTTPS(443) -> Caddy -> 127.0.0.1:9090 -> Spring Boot -> Docker MySQL(sdd_app)

## 服务器准备

- Ubuntu 22.04/24.04，2核4G内存以上
- 安全组/防火墙开放22、80、443
- 域名A记录指向服务器公网IP

## 启动

```bash
git clone https://github.com/szedaydream/sdd-assistant.git
cd sdd-assistant
cp .env.example .env
nano .env
docker compose up -d --build
```

`.env`至少使用新的随机值：

```env
MYSQL_ROOT_PASSWORD=...
DB_PASSWORD=...
APP_INVITE_CODE=至少12位随机字符串
APP_CRYPTO_KEY=32字节随机密钥的Base64
COOKIE_SECURE=true
```

不要直接使用`.env.example`中的占位符。

## Caddy

```caddyfile
your.domain.com {
    encode gzip
    reverse_proxy 127.0.0.1:9090
}
```

## 上线检查

- HTTPS证书有效，HTTP自动跳转HTTPS
- 响应头有`Content-Security-Policy`、`X-Frame-Options: DENY`、`Referrer-Policy`、HSTS
- 未登录访问`/projects`会跳到登录页
- 模型设置中https://127.0.0.1、https://2130706433、http://localhost等地址被拒
- 注册错误只显示统一提示
- 自试账号可新建项目、生成草稿、审查、确认导出
- 外网不能访问3306；9090只监听127.0.0.1

## 运维

```bash
docker compose logs --tail=100 app
docker compose exec db mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" sdd_assistant > backup.sql
```

上线后请把真实`.env`和用户数据做好备份，不要提交到Git。
