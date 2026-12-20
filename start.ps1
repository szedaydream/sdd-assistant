$ErrorActionPreference = 'Stop'
try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch { }
try { & chcp.com 65001 > $null } catch { }

$Root = $PSScriptRoot
Set-Location $Root

# 从项目根目录的.env读取本地配置（.env已加入.gitignore，不会提交到GitHub）
$EnvFile = Join-Path $Root '.env'
if (Test-Path $EnvFile) {
    $allowedKeys = @('DB_HOST','DB_PORT','DB_NAME','DB_USER','DB_PASSWORD','APP_INVITE_CODE','APP_INVITE_MAX_USES','APP_INVITE_EXPIRE_DAYS','AI_BASE_URL','AI_API_KEY','AI_MODEL','PORT','COOKIE_SECURE')
    Get-Content $EnvFile -Encoding UTF8 | ForEach-Object {
        if ($_ -match '^\s*([^#][^=]*)=(.*)$') {
            $name = $Matches[1].Trim()
            $value = $Matches[2].Trim()
            if (($allowedKeys -contains $name) -and (-not [Environment]::GetEnvironmentVariable($name, 'Process'))) {
                [Environment]::SetEnvironmentVariable($name, $value, 'Process')
            }
        }
    }
}
if (-not $env:DB_PASSWORD) {
    Write-Host '缺少数据库密码。请复制.env.example为.env，并在其中填写DB_PASSWORD和APP_INVITE_CODE。' -ForegroundColor Red
    exit 1
}
if (-not $env:APP_INVITE_CODE) {
    Write-Host '缺少邀请码。请复制.env.example为.env，并在其中填写APP_INVITE_CODE（至少12位随机字符串）。' -ForegroundColor Red
    exit 1
}

function Test-Port([int]$port) {
    $c = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    return ($null -ne $c)
}

function Get-RepoFile([string]$relative) {
    return (Join-Path $Root $relative)
}

$Jar = Get-RepoFile 'target\sdd-assistant-0.1.0.jar'

# 如果系统已经在运行，直接打开浏览器
if (Test-Port 9090) {
    Write-Host 'SDD规格书助手已在运行，正在打开浏览器...' -ForegroundColor Green
    Start-Process 'http://localhost:9090/login'
    exit 0
}

# Java
$Java = $null
if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    $Java = Join-Path $env:JAVA_HOME 'bin\java.exe'
} elseif (Test-Path 'D:\lessons\J2EE\jdk-25.0.4.1\bin\java.exe') {
    $Java = 'D:\lessons\J2EE\jdk-25.0.4.1\bin\java.exe'
} elseif (Get-Command java.exe -ErrorAction SilentlyContinue) {
    $Java = (Get-Command java.exe).Source
} else {
    Write-Host '未找到Java。请先安装JDK 17及以上，或设置JAVA_HOME。' -ForegroundColor Red
    exit 1
}

# Maven（存在时自动编译，拉取新代码后再点一次启动即可更新）
$Mvn = $null
if ($env:MAVEN_HOME -and (Test-Path (Join-Path $env:MAVEN_HOME 'bin\mvn.cmd'))) {
    $Mvn = Join-Path $env:MAVEN_HOME 'bin\mvn.cmd'
} elseif (Test-Path 'D:\lessons\J2EE\lab1\apache-maven-3.9.16\bin\mvn.cmd') {
    $Mvn = 'D:\lessons\J2EE\lab1\apache-maven-3.9.16\bin\mvn.cmd'
} elseif (Get-Command mvn.cmd -ErrorAction SilentlyContinue) {
    $Mvn = (Get-Command mvn.cmd).Source
}

if ($Mvn) {
    Write-Host '正在编译项目...' -ForegroundColor Cyan
    & $Mvn -q -DskipTests package
    if ($LASTEXITCODE -ne 0) {
        Write-Host '编译失败，请查看上面的Maven输出。' -ForegroundColor Red
        exit 1
    }
} elseif (-not (Test-Path $Jar)) {
    Write-Host '没有找到Maven，且target目录下没有已编译的jar。请安装Maven或先打包。' -ForegroundColor Red
    exit 1
} else {
    Write-Host '未找到Maven，直接使用已有jar启动。' -ForegroundColor Yellow
}

# MySQL：没有运行就尝试用本机便携MySQL启动
$MysqlHome = if ($env:MYSQL_HOME) { $env:MYSQL_HOME } else { 'D:\lessons\J2EE\mysql-8.0.28' }
$Mysqld = Join-Path $MysqlHome 'bin\mysqld.exe'
$MysqlCli = Join-Path $MysqlHome 'bin\mysql.exe'
$MyIni = Join-Path $MysqlHome 'my.ini'

if (-not (Test-Port 3306)) {
    if (Test-Path $Mysqld) {
        Write-Host 'MySQL没有运行，正在启动本机MySQL...' -ForegroundColor Cyan
        if (Test-Path $MyIni) {
            Start-Process -FilePath $Mysqld -ArgumentList "--defaults-file=$MyIni" -WindowStyle Hidden | Out-Null
        } else {
            Start-Process -FilePath $Mysqld -WindowStyle Hidden | Out-Null
        }
        $ok = $false
        for ($i = 0; $i -lt 30; $i++) {
            Start-Sleep -Seconds 1
            if (Test-Port 3306) { $ok = $true; break }
        }
        if (-not $ok) {
            Write-Host 'MySQL启动超时。请检查MySQL配置或手动启动MySQL后再试。' -ForegroundColor Red
            exit 1
        }
    } else {
        Write-Host 'MySQL没有运行，也没有找到便携版MySQL。请先启动本机MySQL，或使用Docker Compose启动。' -ForegroundColor Red
        exit 1
    }
}

if (-not $env:DB_HOST) { $env:DB_HOST = 'localhost' }
if (-not $env:DB_PORT) { $env:DB_PORT = '3306' }
if (-not $env:DB_NAME) { $env:DB_NAME = 'sdd_assistant' }
if (-not $env:DB_USER) { $env:DB_USER = 'root' }

# 初始化表结构（脚本是CREATE IF NOT EXISTS，不会清掉已有数据）
$Schema = Get-RepoFile 'db\schema.sql'
if ((Test-Path $MysqlCli) -and (Test-Path $Schema)) {
    $cmd = "`"$MysqlCli`" -u$($env:DB_USER) -p$($env:DB_PASSWORD) --default-character-set=utf8mb4 < `"$Schema`""
    Start-Process -FilePath 'cmd.exe' -ArgumentList '/c', $cmd -WindowStyle Hidden -Wait | Out-Null
} else {
    Write-Host '未找到mysql命令行或schema.sql，跳过数据库初始化检查。' -ForegroundColor Yellow
}

# 启动应用
Write-Host '正在启动SDD规格书助手...' -ForegroundColor Cyan
$appLog = Get-RepoFile 'app.log'
$errLog = Get-RepoFile 'app.err.log'
$javaArgs = @('-jar', $Jar)
$proc = Start-Process -FilePath $Java -ArgumentList $javaArgs -WorkingDirectory $Root -WindowStyle Hidden -RedirectStandardOutput $appLog -RedirectStandardError $errLog -PassThru

$ok = $false
for ($i = 0; $i -lt 40; $i++) {
    Start-Sleep -Seconds 1
    if ($proc.HasExited) { break }
    if (Test-Port 9090) { $ok = $true; break }
}
if (-not $ok) {
    Write-Host '应用启动失败。查看app.log和app.err.log排查：' -ForegroundColor Red
    if (Test-Path $appLog) { Get-Content $appLog -Tail 30 -Encoding UTF8 }
    if (Test-Path $errLog) { Get-Content $errLog -Tail 20 -Encoding UTF8 }
    exit 1
}

Write-Host '启动成功，正在打开浏览器...' -ForegroundColor Green
Start-Process 'http://localhost:9090/login'
