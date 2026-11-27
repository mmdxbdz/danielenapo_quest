<#
.SYNOPSIS
    把 cubeassist/ 里的源码、资源、清单搬进一个 Android Studio 新建的工程里。

.DESCRIPTION
    为什么需要这个脚本：cubeassist/ 目录里没有 gradle-wrapper.jar（二进制文件，
    只能由 Android Studio 或 gradle 自己生成）。最省事的做法是用 AS 新建一个
    Empty Views Activity 工程拿到可用的 Gradle/AGP 配置，然后把本工程的业务代码搬进去。
    这个脚本就做"搬"这件事，并且会备份将被覆盖的文件。

.EXAMPLE
    pwsh -File tools\install-into-as-project.ps1 -TargetProject C:\Users\me\AndroidStudioProjects\CubeAssist
#>
[CmdletBinding()]
param(
    # Android Studio 新建工程的根目录（里面应该有 app/build.gradle.kts 或 app/build.gradle）
    [Parameter(Mandatory = $true)]
    [string]$TargetProject,

    # 仓库根目录（一般不用传，脚本会自动推断）
    [string]$RepoRoot,

    # 明确知道要覆盖时加这个开关
    [switch]$Force
)

$ErrorActionPreference = 'Stop'

function Fail([string]$message) {
    Write-Host "✗ $message" -ForegroundColor Red
    exit 1
}

$scriptDir = $PSScriptRoot
if (-not $scriptDir -and $MyInvocation.MyCommand.Path) {
    $scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
}
if ($RepoRoot) {
    $repoRoot = $RepoRoot
} elseif ($scriptDir) {
    $repoRoot = Split-Path -Parent $scriptDir
} else {
    Fail '无法推断仓库根目录，请用 -RepoRoot 指定'
}

$source = Join-Path $repoRoot 'cubeassist\app'
$note   = @()

# ---------------------------------------------------------------- 校验目标工程
if (-not (Test-Path $TargetProject)) { Fail "目标目录不存在: $TargetProject" }

$targetApp = Join-Path $TargetProject 'app'
if (-not (Test-Path $targetApp)) { Fail "目标目录里没有 app/，看起来不是 Android 工程: $TargetProject" }

$targetGradleKts = Join-Path $targetApp 'build.gradle.kts'
$targetGradleGroovy = Join-Path $targetApp 'build.gradle'
if (-not (Test-Path $targetGradleKts) -and -not (Test-Path $targetGradleGroovy)) {
    Fail "目标 app/ 里既没有 build.gradle.kts 也没有 build.gradle"
}
if (-not (Test-Path (Join-Path $TargetProject 'gradle\wrapper\gradle-wrapper.jar'))) {
    $note += "目标工程缺少 gradle/wrapper/gradle-wrapper.jar，请先用 Android Studio 打开它让它自动补全。"
}

if (-not (Test-Path $source)) { Fail "找不到源目录: $source" }

Write-Host "源:      $source"
Write-Host "目标:    $TargetProject"
Write-Host ''

# ---------------------------------------------------------------- 备份 + 清掉模板代码
$backup = Join-Path $TargetProject '.cubeassist-backup'
if (-not (Test-Path $backup)) { New-Item -ItemType Directory -Path $backup | Out-Null }

foreach ($file in @($targetGradleKts, $targetGradleGroovy,
                    (Join-Path $targetApp 'proguard-rules.pro'))) {
    if (Test-Path $file) {
        Copy-Item $file (Join-Path $backup (Split-Path -Leaf $file)) -Force
        Write-Host "已备份 $(Split-Path -Leaf $file) → .cubeassist-backup\"
    }
}

# 模板自带的 MainActivity（Java 或 Kotlin）会与我们的 ui/MainActivity 冲突，先删掉
foreach ($pattern in @('MainActivity.java', 'MainActivity.kt')) {
    Get-ChildItem -Path $targetApp -Recurse -Filter $pattern -File -ErrorAction SilentlyContinue |
        Where-Object { $_.FullName -notlike '*\com\cubeassist\*' } |
        ForEach-Object {
            Copy-Item $_.FullName (Join-Path $backup $_.Name) -Force
            Remove-Item $_.FullName -Force
            Write-Host "已移除模板文件 $($_.FullName)"
        }
}

# ---------------------------------------------------------------- 复制业务代码
Write-Host ''
Write-Host '复制 java / res / AndroidManifest.xml ...'
Copy-Item -Recurse -Force (Join-Path $source 'src\main\java\com\cubeassist') `
                          (Join-Path $targetApp 'src\main\java\com\cubeassist')

# res 逐个目录合并，不删除目标工程已有的 mipmap（保留它生成的图标）
$srcRes = Join-Path $source 'src\main\res'
$dstRes = Join-Path $targetApp 'src\main\res'
Get-ChildItem $srcRes -Directory | ForEach-Object {
    $dst = Join-Path $dstRes $_.Name
    if (-not (Test-Path $dst)) { New-Item -ItemType Directory -Path $dst -Force | Out-Null }
    Copy-Item (Join-Path $_.FullName '*') $dst -Recurse -Force
}

# 清单与混淆规则直接覆盖（都已备份）
Copy-Item (Join-Path $source 'src\main\AndroidManifest.xml') `
          (Join-Path $targetApp 'src\main\AndroidManifest.xml') -Force
Copy-Item (Join-Path $source 'proguard-rules.pro') `
          (Join-Path $targetApp 'proguard-rules.pro') -Force

# ---------------------------------------------------------------- 构建脚本
if (Test-Path $targetGradleKts) {
    Copy-Item (Join-Path $source 'build.gradle.kts') $targetGradleKts -Force
    Write-Host '已写入 app/build.gradle.kts（原文件已备份）'
    $note += "若你的 Android Studio 使用 Groovy DSL，请手动把 app/build.gradle.kts 里的依赖抄进 app/build.gradle。"
} else {
    Write-Host ''
    Write-Host '⚠ 目标工程用的是 Groovy DSL（app/build.gradle），脚本不会覆盖它。' -ForegroundColor Yellow
    Write-Host '  请把 cubeassist/app/build.gradle.kts 里的 namespace / compileSdk / minSdk / dependencies 抄过去。'
}

# ---------------------------------------------------------------- 收尾提示
Write-Host ''
Write-Host '完成。接下来：' -ForegroundColor Green
Write-Host '  1) 把 Kociemba 求解器放到 app\src\main\java\cs（见 docs/01 第 2 节）：'
Write-Host '       Copy-Item -Recurse -Force upstream\app\src\main\java\cs <目标工程>\app\src\main\java\cs'
Write-Host '  2) Android Studio → Sync Project with Gradle Files → Run'
Write-Host '  3) 首页 →「③ 使用说明 / 自检」→ 运行自检，确认求解器工作正常'
if ($note.Count -gt 0) {
    Write-Host ''
    Write-Host '注意：' -ForegroundColor Yellow
    $note | ForEach-Object { Write-Host "  - $_" }
}