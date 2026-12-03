# 프론트 빌드 결과를 run/web 아래에 배포하거나 직전 배포로 되돌린다. (Windows PowerShell 5.1)
#   배포: .\scripts\deploy-frontend.ps1 -App shell [-Source <빌드 폴더>] [-WebRoot <대상 루트>]
#   롤백: .\scripts\deploy-frontend.ps1 -App shell -Rollback
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet('shell', 'course-mfe', 'enrollment-mfe')]
    [string]$App,
    [string]$Source,
    [string]$WebRoot,
    [switch]$Rollback
)

$ErrorActionPreference = 'Stop'

# 5.1에서는 param 기본값에 $PSScriptRoot를 쓸 수 없어 본문에서 계산한다.
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$repoRoot = Split-Path -Parent $scriptDir

if ([string]::IsNullOrEmpty($WebRoot)) {
    $WebRoot = Join-Path $repoRoot 'run\web'
}
if ([string]::IsNullOrEmpty($Source)) {
    $Source = Join-Path $repoRoot ('frontend\apps\' + $App + '\dist')
}

$subPath = @{
    'shell'          = 'shell'
    'course-mfe'     = 'mfe\course'
    'enrollment-mfe' = 'mfe\enrollment'
}[$App]

$target = Join-Path $WebRoot $subPath
$new = $target + '.new'
$prev = $target + '.prev'
$old = $target + '.prev.old'
$broken = $target + '.broken'
$lockDir = $target + '.lock'
$lockAcquired = $false
# 폴더 교체 구간에 들어가 있는 동안 true. 이 상태로 끝나면(중단 포함) 잠금을 남겨 사람이 확인하게 한다.
$inSwap = $false

function Fail($message) {
    Write-Host ('오류: ' + $message) -ForegroundColor Red
    exit 1
}

# 이름 변경을 5회까지 재시도한다. (파일 잠금 등 일시적 실패 대비)
# 목적지가 이미 있으면 그 안으로 들어가 버리지 않도록 옮기지 않고 실패시킨다.
function Move-WithRetry($from, $to) {
    if (Test-Path -LiteralPath $to) {
        throw ('목적지가 이미 있어 옮기지 않았습니다: ' + $to)
    }
    for ($i = 1; $i -le 5; $i++) {
        try {
            Move-Item -LiteralPath $from -Destination $to -ErrorAction Stop
            return
        }
        catch {
            if ($i -eq 5) { throw }
            Start-Sleep -Milliseconds 500
        }
    }
}

function Remove-IfExists($path) {
    if (Test-Path -LiteralPath $path) {
        Remove-Item -LiteralPath $path -Recurse -Force
    }
}

# 폴더 안 어느 파일이든 text를 포함하면 $true
function Test-TreeContains($dir, $text) {
    foreach ($f in (Get-ChildItem -LiteralPath $dir -Recurse -File -Force)) {
        if (Select-String -LiteralPath $f.FullName -SimpleMatch -Pattern $text -Quiet) {
            return $true
        }
    }
    return $false
}

function Test-FileContains($file, $text) {
    if (-not (Test-Path -LiteralPath $file -PathType Leaf)) { return $false }
    return [bool](Select-String -LiteralPath $file -SimpleMatch -Pattern $text -Quiet)
}

# 앱별 빌드 검증: build:deploy 결과인지 확인한다.
function Test-BuildSource {
    $hint = ' (npm run build:deploy -w apps/' + $App + ' 으로 배포용 빌드를 만드세요)'
    $index = Join-Path $Source 'index.html'
    $remote = Join-Path $Source 'remoteEntry.js'
    if ($App -eq 'shell') {
        if (-not (Test-Path -LiteralPath $index -PathType Leaf)) {
            Fail ('원본에 index.html이 없습니다: ' + $Source + $hint)
        }
        if (Test-Path -LiteralPath $remote) {
            Fail ('shell 빌드가 아닙니다. 원본 루트에 remoteEntry.js가 있습니다(마이크로프런트 빌드로 보임): ' + $Source + $hint)
        }
        foreach ($p in @('/mfe/course/remoteEntry.js', '/mfe/enrollment/remoteEntry.js')) {
            if (-not (Test-TreeContains $Source $p)) {
                Fail ('shell 배포용 빌드가 아닙니다. ' + $p + ' 경로가 없습니다: ' + $Source + $hint)
            }
        }
    }
    else {
        $short = $App -replace '-mfe$', ''
        if (-not (Test-Path -LiteralPath $remote -PathType Leaf)) {
            Fail ('원본에 remoteEntry.js가 없습니다: ' + $Source + $hint)
        }
        if (-not (Test-FileContains $index ('/mfe/' + $short + '/assets/'))) {
            Fail ($App + ' 배포용 빌드가 아닙니다. index.html에 /mfe/' + $short + '/assets/ 경로가 없습니다: ' + $Source + $hint)
        }
    }
}

try {
    # 앱별 잠금: 같은 앱을 동시에 배포·롤백하지 못하게 한다.
    $parentDir = Split-Path -Parent $target
    if (-not (Test-Path -LiteralPath $parentDir)) {
        New-Item -ItemType Directory -Path $parentDir -Force | Out-Null
    }
    try {
        New-Item -ItemType Directory -Path $lockDir -ErrorAction Stop | Out-Null
        $lockAcquired = $true
    }
    catch {
        Fail ('다른 배포가 진행 중이거나 이전 배포가 비정상 종료되었습니다. 진행 중인 배포가 없으면 잠금 폴더를 직접 지우세요: ' + $lockDir)
    }

    # 교체 도중 중단된 상태(현재 폴더 없음 + .prev 있음)면 자동으로 건드리지 않고 사람이 복구하게 한다.
    # (자동 복구하지 않고 중단하는 방식을 택했다.)
    if (-not (Test-Path -LiteralPath $target) -and (Test-Path -LiteralPath $prev)) {
        Fail ('현재 폴더가 없는데 .prev가 있습니다. 이전 교체가 중단된 것으로 보입니다. 마지막 정상 버전인 ' + $prev + ' 을(를) ' + $target + ' 로 옮겨 복구한 뒤 다시 실행하세요 (' + $old + ', ' + $new + ' 도 확인)')
    }

    if ($Rollback) {
        if (-not (Test-Path -LiteralPath $prev)) {
            Fail ('되돌릴 이전 배포(.prev)가 없습니다: ' + $prev)
        }
        $movedToBroken = $false
        $failure = $null
        $inSwap = $true
        try {
            Remove-IfExists $broken
            if (Test-Path -LiteralPath $target) {
                Move-WithRetry $target $broken
                $movedToBroken = $true
            }
            Move-WithRetry $prev $target
        }
        catch {
            $failure = $_.Exception.Message
        }
        if ($failure) {
            if ($movedToBroken -and -not (Test-Path -LiteralPath $target) -and (Test-Path -LiteralPath $broken)) {
                $restored = $true
                try { Move-WithRetry $broken $target } catch { $restored = $false }
                if ($restored) {
                    $inSwap = $false
                    Fail ('롤백에 실패해 현재 버전을 그대로 복구했습니다: ' + $failure)
                }
                Fail ('롤백 실패 후 현재 버전 복구도 실패했습니다. 현재 버전은 ' + $broken + ' 에, 이전 버전은 ' + $prev + ' 에 있습니다. 직접 ' + $target + ' 로 옮기세요: ' + $failure)
            }
            if (Test-Path -LiteralPath $target) { $inSwap = $false }
            Fail ('롤백 중 실패했습니다: ' + $failure)
        }
        $inSwap = $false
        Write-Host ('롤백 완료: ' + $target + ' (문제 버전은 ' + $broken + ')')
        exit 0
    }

    # 배포
    if (-not (Test-Path -LiteralPath $Source -PathType Container)) {
        Fail ('원본 폴더가 없습니다: ' + $Source)
    }
    Test-BuildSource

    # .prev가 없는데 .prev.old만 있으면 유일한 이전 버전일 수 있으므로 사람이 확인한다.
    if ((Test-Path -LiteralPath $old) -and -not (Test-Path -LiteralPath $prev)) {
        Fail ('이전 배포가 중단된 흔적이 있습니다. ' + $old + ' 이(가) 유일한 이전 버전일 수 있으니 확인 후 ' + $prev + ' 로 옮기거나 지우세요')
    }

    $movedToPrev = $false
    $movedOldPrev = $false
    try {
        Remove-IfExists $new
        Remove-IfExists $old
        New-Item -ItemType Directory -Path $new -Force | Out-Null
        Get-ChildItem -LiteralPath $Source -Force | Copy-Item -Destination $new -Recurse -Force

        # 기존 .prev는 지금 버전을 옮긴 뒤에야 지운다. (.prev.old로 잠시 보관)
        $inSwap = $true
        if (Test-Path -LiteralPath $prev) {
            Move-WithRetry $prev $old
            $movedOldPrev = $true
        }
        if (Test-Path -LiteralPath $target) {
            Move-WithRetry $target $prev
            $movedToPrev = $true
        }
        Move-WithRetry $new $target
    }
    catch {
        $msg = $_.Exception.Message
        try {
            if ($movedToPrev -and -not (Test-Path -LiteralPath $target) -and (Test-Path -LiteralPath $prev)) {
                Move-WithRetry $prev $target
            }
            if ($movedOldPrev -and -not (Test-Path -LiteralPath $prev) -and (Test-Path -LiteralPath $old)) {
                Move-WithRetry $old $prev
            }
        }
        catch {
            $msg = $msg + ' (복구도 실패: ' + $_.Exception.Message + ' / 확인할 폴더: ' + $target + ', ' + $prev + ', ' + $old + ')'
        }
        # 복구가 끝나 상태가 일관될 때만 잠금을 풀 수 있게 한다.
        if (-not (Test-Path -LiteralPath $old) -and ((Test-Path -LiteralPath $target) -or -not (Test-Path -LiteralPath $prev))) {
            $inSwap = $false
        }
        Fail ('배포 중 실패했습니다: ' + $msg)
    }
    $inSwap = $false
    try { Remove-IfExists $old } catch { Write-Host ('경고: 임시 폴더를 지우지 못했습니다: ' + $old) -ForegroundColor Yellow }

    Write-Host ('배포 완료: ' + $App + ' -> ' + $target)
    exit 0
}
finally {
    if ($lockAcquired -and -not $inSwap) {
        Remove-Item -LiteralPath $lockDir -Recurse -Force -ErrorAction SilentlyContinue
    }
    elseif ($lockAcquired) {
        Write-Host ('폴더 교체 도중 중단되어 잠금을 남깁니다. 상태를 확인(' + $target + ', ' + $prev + ', ' + $old + ')한 뒤 잠금 폴더를 직접 지우세요: ' + $lockDir) -ForegroundColor Yellow
    }
}
