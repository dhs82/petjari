# scripts/sync-prompts.ps1
# Windows PowerShell — prompts/ 의 모든 .md 파일을 두 AI 도구 양식으로 동기화.
#
#   prompts/<name>.md
#     -> .claude/commands/<name>.md      (Claude Code: 그대로 복사)
#     -> .codex/skills/<name>/SKILL.md   (Codex Skills: frontmatter 변환)
#
# Codex Custom Prompts(`~/.codex/prompts/` 또는 `.codex/prompts/`)는
# 2026 deprecated. Skills로 대체됨.
#
# 사용: 프로젝트 루트에서
#   pwsh scripts/sync-prompts.ps1

$ErrorActionPreference = 'Stop'

[string]$RootDir = (Split-Path -Parent $PSScriptRoot)
[string]$SourceDir = [System.IO.Path]::Combine($RootDir, 'prompts')
[string]$ClaudeDir = [System.IO.Path]::Combine($RootDir, '.claude', 'commands')
[string]$SkillsDir = [System.IO.Path]::Combine($RootDir, '.codex', 'skills')
[string]$LegacyPromptsDir = [System.IO.Path]::Combine($RootDir, '.codex', 'prompts')

if (-not [System.IO.Directory]::Exists($SourceDir)) {
    Write-Error "Source not found: $SourceDir"
    exit 1
}

if (-not [System.IO.Directory]::Exists($ClaudeDir)) {
    [System.IO.Directory]::CreateDirectory($ClaudeDir) | Out-Null
}
if (-not [System.IO.Directory]::Exists($SkillsDir)) {
    [System.IO.Directory]::CreateDirectory($SkillsDir) | Out-Null
}

# 구 .codex/prompts/ 흔적 제거 (Custom Prompts deprecated by Codex Skills)
if ([System.IO.Directory]::Exists($LegacyPromptsDir)) {
    [System.IO.Directory]::Delete($LegacyPromptsDir, $true)
    Write-Host "removed legacy: .codex/prompts/ (deprecated by Codex Skills)"
}

$Utf8NoBom = New-Object System.Text.UTF8Encoding $false
$SourceFiles = [System.IO.Directory]::GetFiles($SourceDir, '*.md')

$Count = 0
$SyncedNames = New-Object System.Collections.Generic.List[string]
$SyncedBases = New-Object System.Collections.Generic.List[string]

foreach ($SourcePath in $SourceFiles) {
    [string]$BaseName = [System.IO.Path]::GetFileNameWithoutExtension($SourcePath)
    [string]$FileName = [System.IO.Path]::GetFileName($SourcePath)
    if ($FileName -eq 'README.md') { continue }

    [string]$Raw = [System.IO.File]::ReadAllText($SourcePath, [System.Text.Encoding]::UTF8)

    # Claude Code: 원본 그대로 복사
    [string]$ClaudeDest = [System.IO.Path]::Combine($ClaudeDir, $FileName)
    [System.IO.File]::Copy($SourcePath, $ClaudeDest, $true)

    # frontmatter 에서 description 추출 (인라인, 함수 없이)
    [string]$Description = ''
    [string]$Body = $Raw
    $FmMatch = [regex]::Match($Raw, '(?s)\A---\r?\n(.*?)\r?\n---\r?\n(.*)\z')
    if ($FmMatch.Success) {
        [string]$Fm = $FmMatch.Groups[1].Value
        $Body = $FmMatch.Groups[2].Value
        $DescMatch = [regex]::Match($Fm, '(?m)^\s*description:\s*"?(.+?)"?\s*$')
        if ($DescMatch.Success) {
            $Description = $DescMatch.Groups[1].Value.Trim()
        }
    }
    if ([string]::IsNullOrWhiteSpace($Description)) {
        $Description = "펫자리 프로젝트 슬래시 커맨드: /$BaseName"
    }

    # Codex Skills: 새 frontmatter + 본문
    [string]$SkillContent = "---`nname: $BaseName`ndescription: $Description`n---`n$Body"
    [string]$SkillDir = [System.IO.Path]::Combine($SkillsDir, $BaseName)
    if (-not [System.IO.Directory]::Exists($SkillDir)) {
        [System.IO.Directory]::CreateDirectory($SkillDir) | Out-Null
    }
    [string]$SkillPath = [System.IO.Path]::Combine($SkillDir, 'SKILL.md')
    [System.IO.File]::WriteAllText($SkillPath, $SkillContent, $Utf8NoBom)

    $SyncedNames.Add($FileName)
    $SyncedBases.Add($BaseName)
    $Count++
    Write-Host "synced: $BaseName"
}

# orphan 제거 — Claude 단일 파일
$ExistingClaude = [System.IO.Directory]::GetFiles($ClaudeDir, '*.md')
foreach ($ExistingPath in $ExistingClaude) {
    [string]$ExistingName = [System.IO.Path]::GetFileName($ExistingPath)
    if (-not $SyncedNames.Contains($ExistingName)) {
        [System.IO.File]::Delete($ExistingPath)
        Write-Host "removed orphan (claude): $ExistingName"
    }
}

# orphan 제거 — Codex skill 디렉터리
$ExistingSkillDirs = [System.IO.Directory]::GetDirectories($SkillsDir)
foreach ($ExistingDir in $ExistingSkillDirs) {
    [string]$ExistingBase = [System.IO.Path]::GetFileName($ExistingDir)
    if (-not $SyncedBases.Contains($ExistingBase)) {
        [System.IO.Directory]::Delete($ExistingDir, $true)
        Write-Host "removed orphan (codex): $ExistingBase/"
    }
}

Write-Host ""
Write-Host "Synced $Count prompt(s) -> .claude/commands/, .codex/skills/<name>/SKILL.md"
