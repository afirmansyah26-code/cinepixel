<#
.SYNOPSIS
    Automates CinePixel version bump, release commit, annotated tag, and GitHub Release trigger.

.DESCRIPTION
    Safely bumps versionCode & versionName in app/build.gradle.kts, commits the bump,
    creates an annotated vX.Y.Z tag, and pushes ONLY the target branch and that single tag
    (never `git push --tags`, so legacy upstream tags are never pushed).
    Pushing a v* tag automatically triggers `.github/workflows/build-android.yml`
    to run unit tests, build signed Release APK, verify signature, and publish GitHub Release.

.EXAMPLE
    .\scripts\release.ps1 -DryRun
    Preview the next auto-incremented patch release without changing any files.

.EXAMPLE
    .\scripts\release.ps1 -Version 1.0.2 -Wait
    Bump to 1.0.2, commit, tag v1.0.2, push to origin, and wait for GitHub Actions to finish.

.EXAMPLE
    .\scripts\release.ps1 -Version 1.1.0 -Message "Add mobile improvements" -NoPush
    Prepare commit & tag locally without pushing.
#>
[CmdletBinding()]
param(
    [string]$Version = "",
    [int]$VersionCode = 0,
    [string]$Branch = "",
    [string]$Remote = "origin",
    [string]$Message = "",
    [switch]$DryRun,
    [switch]$NoPush,
    [switch]$Wait,
    [switch]$Force,
    [switch]$AllowDirty
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

function Write-Step([string]$Text) {
    Write-Host "`n==> $Text" -ForegroundColor Cyan
}

function Write-Ok([string]$Text) {
    Write-Host "    [OK] $Text" -ForegroundColor Green
}

function Write-Warn([string]$Text) {
    Write-Host "    [WARN] $Text" -ForegroundColor Yellow
}

function Invoke-Git {
    param([string[]]$GitArgs)
    $prevEap = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $out = & git @GitArgs 2>&1
    $code = $LASTEXITCODE
    $ErrorActionPreference = $prevEap
    if ($code -ne 0) {
        $msg = ($out | Out-String).Trim()
        throw "git $($GitArgs -join ' ') gagal (exit $code): $msg"
    }
    return $out
}

function Parse-SemVer([string]$Raw) {
    $clean = $Raw.Trim().TrimStart('v', 'V')
    if ($clean -notmatch '^(\d+)\.(\d+)\.(\d+)(-[0-9A-Za-z.-]+)?$') {
        return $null
    }
    return [PSCustomObject]@{
        Major  = [int]$Matches[1]
        Minor  = [int]$Matches[2]
        Patch  = [int]$Matches[3]
        Suffix = if ($Matches[4]) { $Matches[4] } else { "" }
        Text   = $clean
    }
}

function Compare-SemVer($A, $B) {
    if ($A.Major -ne $B.Major) { return $A.Major.CompareTo($B.Major) }
    if ($A.Minor -ne $B.Minor) { return $A.Minor.CompareTo($B.Minor) }
    return $A.Patch.CompareTo($B.Patch)
}

function Get-GitHubSlug([string]$RemoteUrl) {
    if ($RemoteUrl -match 'github\.com[:/]([^/]+/[^/.]+?)(?:\.git)?$') {
        return $Matches[1]
    }
    return $null
}

# 1. Locate repository root & Gradle file
$repoRoot = (Invoke-Git @("rev-parse", "--show-toplevel") | Select-Object -First 1).ToString().Trim()
Set-Location $repoRoot

$gradlePath = Join-Path $repoRoot "app\build.gradle.kts"
if (-not (Test-Path $gradlePath)) {
    throw "File tidak ditemukan: $gradlePath"
}

Write-Step "Memeriksa status repositori"
$currentBranch = (Invoke-Git @("rev-parse", "--abbrev-ref", "HEAD") | Select-Object -First 1).ToString().Trim()
if ($currentBranch -eq "HEAD") {
    throw "Repositori dalam kondisi detached HEAD. Checkout ke branch terlebih dahulu."
}
$targetBranch = if ([string]::IsNullOrWhiteSpace($Branch)) { $currentBranch } else { $Branch.Trim() }

$remoteUrl = (Invoke-Git @("remote", "get-url", $Remote) | Select-Object -First 1).ToString().Trim()
$repoSlug = Get-GitHubSlug $remoteUrl
Write-Ok "Repo root      : $repoRoot"
Write-Ok "Branch aktif   : $currentBranch (target push: $Remote/$targetBranch)"
Write-Ok "Remote URL     : $remoteUrl"

$dirtyFiles = @(& git status --porcelain)
if ($dirtyFiles.Count -gt 0 -and -not $AllowDirty) {
    Write-Host "`nWorking tree memiliki perubahan yang belum di-commit:" -ForegroundColor Red
    $dirtyFiles | ForEach-Object { Write-Host "  $_" -ForegroundColor Yellow }
    throw "Commit atau stash perubahan terlebih dahulu, atau jalankan ulang dengan -AllowDirty."
}

# 2. Read current versionCode & versionName from app/build.gradle.kts
$gradleContent = [System.IO.File]::ReadAllText($gradlePath, [System.Text.Encoding]::UTF8)

$codeMatch = [regex]::Match($gradleContent, 'versionCode\s*=\s*(\d+)')
$nameMatch = [regex]::Match($gradleContent, 'versionName\s*=\s*"([^"]+)"')
if (-not $codeMatch.Success -or -not $nameMatch.Success) {
    throw "Gagal membaca versionCode atau versionName dari $gradlePath"
}

$currentCode = [int]$codeMatch.Groups[1].Value
$currentName = $nameMatch.Groups[1].Value
Write-Ok "Versi Gradle   : versionName=$currentName, versionCode=$currentCode"

# 3. Inspect remote tags to avoid collisions & compute next patch version
Write-Step "Memeriksa tag rilis di remote ($Remote)"
$remoteTags = @()
$prevEap = $ErrorActionPreference
$ErrorActionPreference = "Continue"
$lsTagsRaw = & git ls-remote --tags $Remote "refs/tags/v*" 2>$null
$lsTagsExit = $LASTEXITCODE
$ErrorActionPreference = $prevEap
if ($lsTagsExit -eq 0) {
    foreach ($line in $lsTagsRaw) {
        if ($line -match 'refs/tags/(v[^\^\s]+)$') {
            $t = $Matches[1]
            if ($remoteTags -notcontains $t) { $remoteTags += $t }
        }
    }
}

$highestVer = Parse-SemVer $currentName
foreach ($rt in $remoteTags) {
    $sv = Parse-SemVer $rt
    if ($null -ne $sv -and ($null -eq $highestVer -or (Compare-SemVer $sv $highestVer) -gt 0)) {
        $highestVer = $sv
    }
}

if ($remoteTags.Count -gt 0) {
    Write-Ok "Tag remote     : $($remoteTags -join ', ')"
} else {
    Write-Ok "Tag remote     : (belum ada)"
}

# Determine target version & versionCode
if ([string]::IsNullOrWhiteSpace($Version)) {
    if ($null -eq $highestVer) {
        throw "Tidak bisa auto-increment versi. Tentukan secara eksplisit dengan -Version X.Y.Z"
    }
    $targetVersionName = "$($highestVer.Major).$($highestVer.Minor).$($highestVer.Patch + 1)"
} else {
    $parsedTarget = Parse-SemVer $Version
    if ($null -eq $parsedTarget) {
        throw "Format -Version tidak valid ('$Version'). Gunakan format semver seperti 1.0.2 atau v1.0.2."
    }
    $targetVersionName = $parsedTarget.Text
}

$targetTag = "v$targetVersionName"
$targetCode = if ($VersionCode -gt 0) { $VersionCode } else { $currentCode + 1 }
if ($targetCode -le $currentCode -and -not $Force) {
    Write-Warn "versionCode target ($targetCode) <= saat ini ($currentCode). Android memerlukan versionCode naik untuk update APK."
}

$tagMessage = if ([string]::IsNullOrWhiteSpace($Message)) {
    "Release CinePixel $targetTag"
} else {
    $Message.Trim()
}

Write-Step "Rencana Rilis"
Write-Host "    Target Tag         : $targetTag" -ForegroundColor White
Write-Host "    versionName        : $currentName -> $targetVersionName" -ForegroundColor White
Write-Host "    versionCode        : $currentCode -> $targetCode" -ForegroundColor White
Write-Host "    Target Push Branch : $Remote/$targetBranch" -ForegroundColor White
Write-Host "    Pesan Tag          : $tagMessage" -ForegroundColor White
Write-Host "    Mode               : $(if ($DryRun) { 'DRY RUN (tidak ada perubahan)' } elseif ($NoPush) { 'Lokal saja (-NoPush)' } else { 'Commit + Tag + Push GitHub Release' })" -ForegroundColor White

# 4. Check tag collision & remote branch fast-forward status
$localTagExists = (& git tag -l $targetTag | Measure-Object).Count -gt 0
$remoteTagExists = $remoteTags -contains $targetTag
if (($localTagExists -or $remoteTagExists) -and -not $Force) {
    throw "Tag '$targetTag' sudah ada (lokal=$localTagExists, remote=$remoteTagExists). Pilih versi lain (misal -Version ...) atau pakai -Force untuk menimpa."
}

if (-not $NoPush) {
    $remoteBranchLines = @(& git ls-remote --heads $Remote "refs/heads/$targetBranch" 2>$null)
    $lsExit = $LASTEXITCODE
    $remoteBranchLine = if ($remoteBranchLines.Count -gt 0) { [string]$remoteBranchLines[0] } else { "" }
    if ($lsExit -eq 0 -and -not [string]::IsNullOrWhiteSpace($remoteBranchLine)) {
        $remoteBranchSha = ($remoteBranchLine -split '\s+')[0]
        $prevEap = $ErrorActionPreference
        $ErrorActionPreference = "Continue"
        & git merge-base --is-ancestor $remoteBranchSha HEAD 2>$null
        $ancestorExit = $LASTEXITCODE
        $ErrorActionPreference = $prevEap
        if ($ancestorExit -ne 0) {
            Write-Warn "Branch lokal ($currentBranch) belum memuat commit terbaru di $Remote/$targetBranch ($($remoteBranchSha.Substring(0,7)))."
            Write-Host "    Sinkronkan dulu sebelum rilis, misalnya:" -ForegroundColor Yellow
            Write-Host "      git fetch $Remote $targetBranch" -ForegroundColor Yellow
            Write-Host "      git merge $Remote/$targetBranch" -ForegroundColor Yellow
            if (-not $DryRun) {
                throw "Dibatalkan agar push ke $Remote/$targetBranch tidak ditolak (non-fast-forward)."
            }
        }
    }
}

if ($DryRun) {
    Write-Step "DRY RUN - Perintah yang akan dijalankan"
    Write-Host "  1. Update app/build.gradle.kts: versionCode = $targetCode, versionName = `"$targetVersionName`""
    Write-Host "  2. git add app/build.gradle.kts"
    Write-Host "  3. git commit -m `"release: $targetTag`""
    Write-Host "  4. git tag -a $targetTag -m `"$tagMessage`""
    if (-not $NoPush) {
        Write-Host "  5. git push $Remote HEAD:$targetBranch"
        Write-Host "  6. git push $Remote refs/tags/$targetTag"
    }
    Write-Ok "Dry run selesai. Tidak ada file atau ref git yang diubah."
    exit 0
}

# 5. Update app/build.gradle.kts (UTF-8 without BOM)
Write-Step "Memperbarui app/build.gradle.kts"
$updatedGradle = [regex]::Replace($gradleContent, 'versionCode\s*=\s*\d+', "versionCode = $targetCode", 1)
$updatedGradle = [regex]::Replace($updatedGradle, 'versionName\s*=\s*"[^"]+"', "versionName = `"$targetVersionName`"", 1)

$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText($gradlePath, $updatedGradle, $utf8NoBom)
Write-Ok "Diperbarui: versionCode=$targetCode, versionName=$targetVersionName"

# 6. Commit & create annotated tag
Write-Step "Membuat commit & tag $targetTag"
Invoke-Git @("add", "--", "app/build.gradle.kts") | Out-Null

$stagedCheck = & git diff --cached --name-only -- app/build.gradle.kts
if (-not [string]::IsNullOrWhiteSpace(($stagedCheck | Out-String).Trim())) {
    Invoke-Git @("commit", "-m", "release: $targetTag") | Out-Null
    Write-Ok "Commit dibuat: $((Invoke-Git @('log', '-1', '--oneline') | Select-Object -First 1).ToString().Trim())"
} else {
    Write-Warn "app/build.gradle.kts tidak berubah; menandai commit HEAD saat ini."
}

$releaseSha = (Invoke-Git @("rev-parse", "HEAD") | Select-Object -First 1).ToString().Trim()

if ($Force) {
    Invoke-Git @("tag", "-fa", $targetTag, "-m", $tagMessage) | Out-Null
} else {
    Invoke-Git @("tag", "-a", $targetTag, "-m", $tagMessage) | Out-Null
}
Write-Ok "Annotated tag dibuat: $targetTag -> $($releaseSha.Substring(0,7))"

if ($NoPush) {
    Write-Step "Selesai (Mode Lokal -NoPush)"
    Write-Host "    Untuk memicu build & GitHub Release nanti, jalankan:"
    Write-Host "      git push $Remote HEAD:$targetBranch"
    Write-Host "      git push $Remote refs/tags/$targetTag"
    exit 0
}

# 7. Push target branch + ONLY this single release tag
Write-Step "Push branch & tag $targetTag ke $Remote"
Invoke-Git @("push", $Remote, "HEAD:$targetBranch") | Out-Null
Write-Ok "Branch di-push: HEAD -> $Remote/$targetBranch"

if ($Force) {
    Invoke-Git @("push", $Remote, "refs/tags/$targetTag", "--force") | Out-Null
} else {
    Invoke-Git @("push", $Remote, "refs/tags/$targetTag") | Out-Null
}
Write-Ok "Tag di-push: $targetTag (hanya tag ini, tag lama tidak ikut)"

if ($repoSlug) {
    Write-Step "Tautan GitHub"
    Write-Host "    Actions  : https://github.com/$repoSlug/actions" -ForegroundColor White
    Write-Host "    Release  : https://github.com/$repoSlug/releases/tag/$targetTag" -ForegroundColor White
    Write-Host "    APK URL  : https://github.com/$repoSlug/releases/download/$targetTag/CinePixel-$targetTag.apk" -ForegroundColor White
}

# 8. Optional: wait and monitor GitHub Actions run via public REST API
if ($Wait -and $repoSlug) {
    Write-Step "Memantau workflow GitHub Actions untuk tag $targetTag"
    $runId = $null
    for ($i = 0; $i -lt 18; $i++) {
        Start-Sleep -Seconds 5
        try {
            $runsResp = Invoke-RestMethod -Uri "https://api.github.com/repos/$repoSlug/actions/runs?per_page=10" -UseBasicParsing
            $match = $runsResp.workflow_runs | Where-Object {
                $_.head_branch -eq $targetTag -or ($_.head_sha -eq $releaseSha -and $_.event -eq "push")
            } | Select-Object -First 1
            if ($null -ne $match) {
                $runId = $match.id
                Write-Ok "Run terdeteksi: #$runId ($($match.html_url))"
                break
            }
        } catch {
            Write-Warn "Menunggu API GitHub: $($_.Exception.Message)"
        }
    }

    if ($null -eq $runId) {
        Write-Warn "Run belum muncul di API setelah 90 detik. Pantau manual di https://github.com/$repoSlug/actions"
        exit 0
    }

    $maxPolls = 60 # up to ~10 minutes
    for ($p = 0; $p -lt $maxPolls; $p++) {
        Start-Sleep -Seconds 10
        try {
            $run = Invoke-RestMethod -Uri "https://api.github.com/repos/$repoSlug/actions/runs/$runId" -UseBasicParsing
            Write-Host ("    [{0:HH:mm:ss}] status={1} conclusion={2}" -f (Get-Date), $run.status, $run.conclusion)
            if ($run.status -eq "completed") {
                if ($run.conclusion -eq "success") {
                    Write-Ok "Build & GitHub Release $targetTag SUKSES!"
                    Write-Host "    Unduh APK: https://github.com/$repoSlug/releases/download/$targetTag/CinePixel-$targetTag.apk" -ForegroundColor Green
                    exit 0
                } else {
                    throw "Workflow selesai dengan status '$($run.conclusion)'. Cek log: $($run.html_url)"
                }
            }
        } catch {
            if ($_.Exception.Message -like "Workflow selesai*") { throw }
            Write-Warn "Gagal cek status sementara: $($_.Exception.Message)"
        }
    }
    Write-Warn "Timeout menunggu workflow selesai. Cek langsung: https://github.com/$repoSlug/actions/runs/$runId"
}
