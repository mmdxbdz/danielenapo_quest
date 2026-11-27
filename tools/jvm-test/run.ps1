<#
.SYNOPSIS
    用桌面 JDK 编译并运行 cubeassist 的求解逻辑测试（不需要 Android SDK / Gradle）。

.DESCRIPTION
    它做两件事：
      1) RunSelfTest   —— 跑 App 里那个"打乱 → 求解 → 回代"的自检
      2) StressTest2   —— 100 组随机打乱 + 置换表可逆性 + 非法状态拦截 + 非标准配色
    需要用到的求解器源码（cs/min2phase/*.java）会在几个常见位置自动查找。

.EXAMPLE
    pwsh -File tools\jvm-test\run.ps1
    pwsh -File tools\jvm-test\run.ps1 -Rounds 500 -Jdk "C:\Program Files\Java\jdk-21"
#>
[CmdletBinding()]
param(
    # JDK 目录（留空则自动在常见位置查找）
    [string]$Jdk = '',

    # 包含 cs/min2phase/*.java 的目录（留空则自动查找）
    [string]$SolverDir = '',

    # 随机打乱轮数
    [int]$Rounds = 100
)

$ErrorActionPreference = 'Stop'

function Fail([string]$m) {
    Write-Host "x $m" -ForegroundColor Red
    exit 1
}

$here = $PSScriptRoot
if (-not $here) { $here = Split-Path -Parent $MyInvocation.MyCommand.Path }
$repo = Split-Path -Parent (Split-Path -Parent $here)

# ---------------------------------------------------------------- 找 JDK
if (-not $Jdk) {
    foreach ($candidate in @(
                $env:JAVA_HOME,
                'G:\dev\jdk17',
                'C:\Program Files\Java\jdk-21',
                'C:\Program Files\Java\jdk-17',
                'G:\Program Files\Java\jdk-21',
                'G:\soft\jdk-25')) {
        if ($candidate -and (Test-Path (Join-Path $candidate 'bin\javac.exe'))) {
            $Jdk = $candidate
            break
        }
    }
}
if (-not $Jdk -or -not (Test-Path (Join-Path $Jdk 'bin\javac.exe'))) {
    Fail '找不到 JDK（需要 JDK 11 以上）。用 -Jdk 指定，例如 -Jdk "C:\Program Files\Java\jdk-21"'
}

# ---------------------------------------------------------------- 找求解器源码
if (-not $SolverDir) {
    foreach ($candidate in @(
                (Join-Path $repo 'vendor\cs\min2phase'),
                (Join-Path $repo 'cubeassist\app\src\main\java\cs\min2phase'),
                (Join-Path $repo '.build\verify\app\src\main\java\cs\min2phase'),
                (Join-Path $repo 'upstream\app\src\main\java\cs\min2phase'))) {
        if (Test-Path (Join-Path $candidate 'Search.java')) {
            $SolverDir = $candidate
            break
        }
    }
}
if (-not $SolverDir -or -not (Test-Path (Join-Path $SolverDir 'Search.java'))) {
    Fail @'
找不到 cs/min2phase/*.java（Kociemba 求解器源码）。请先执行：

  Copy-Item -Recurse -Force vendor\cs cubeassist\app\src\main\java\cs

（本仓库已经带了上游原版 vendor\cs，一般不用自己 clone）

或者用 -SolverDir 指定目录。
'@
}

Write-Host "JDK      : $Jdk"
Write-Host "求解器    : $SolverDir"
Write-Host "轮数      : $Rounds"
Write-Host ''

# ---------------------------------------------------------------- 编译
$out = Join-Path $repo '.build\jvm-test-out'
Remove-Item $out -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $out | Out-Null

$core = @(
    'core\CubeMoves.java', 'core\CubeModel.java', 'core\Move.java',
    'core\Solver.java', 'core\SelfTest.java', 'core\ColorClassifier.java'
) | ForEach-Object { Join-Path $repo "cubeassist\app\src\main\java\com\cubeassist\$_" }

$src = @()
$src += $core
$src += (Join-Path $here 'stub\android\graphics\Color.java')
$src += (Join-Path $here 'RunSelfTest.java')
$src += (Join-Path $here 'StressTest2.java')
$src += (Get-ChildItem $SolverDir -Filter '*.java' | ForEach-Object { $_.FullName })

& (Join-Path $Jdk 'bin\javac.exe') -encoding UTF-8 -nowarn -d $out @src
if ($LASTEXITCODE -ne 0) { Fail 'javac 编译失败' }
Write-Host "编译通过（$($src.Count) 个源文件）" -ForegroundColor Green
Write-Host ''

# ---------------------------------------------------------------- 运行
$env:JAVA_TOOL_OPTIONS = ''
& (Join-Path $Jdk 'bin\java.exe') '-Dsun.stdout.encoding=UTF-8' '-Dsun.stderr.encoding=UTF-8' -cp $out RunSelfTest
$selfTestOk = ($LASTEXITCODE -eq 0)
Write-Host ''
& (Join-Path $Jdk 'bin\java.exe') '-Dsun.stdout.encoding=UTF-8' '-Dsun.stderr.encoding=UTF-8' -cp $out StressTest2 $Rounds
$stressOk = ($LASTEXITCODE -eq 0)

Write-Host ''
if ($selfTestOk -and $stressOk) {
    Write-Host '两套测试都通过。' -ForegroundColor Green
    exit 0
}
Fail '有测试未通过'