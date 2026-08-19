#!/usr/bin/env bash
# scripts/sync-prompts.sh
# Mac/Linux — prompts/ 의 모든 .md 파일을 두 AI 도구 양식으로 동기화.
#
#   prompts/<name>.md
#     -> .claude/commands/<name>.md      (Claude Code: 그대로 복사)
#     -> .codex/skills/<name>/SKILL.md   (Codex Skills: frontmatter 변환)
#
# Codex Custom Prompts(`~/.codex/prompts/` 또는 `.codex/prompts/`)는
# 2026 deprecated. Skills로 대체됨.
#
# 사용: ./scripts/sync-prompts.sh

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SOURCE_DIR="$ROOT/prompts"
CLAUDE_DIR="$ROOT/.claude/commands"
SKILLS_DIR="$ROOT/.codex/skills"
LEGACY_DIR="$ROOT/.codex/prompts"

if [[ ! -d "$SOURCE_DIR" ]]; then
    echo "Source not found: $SOURCE_DIR" >&2
    exit 1
fi

mkdir -p "$CLAUDE_DIR" "$SKILLS_DIR"

# 구 .codex/prompts/ 흔적 제거 (Codex Custom Prompts deprecated)
if [[ -d "$LEGACY_DIR" ]]; then
    rm -rf "$LEGACY_DIR"
    echo "removed legacy: .codex/prompts/ (deprecated by Codex Skills)"
fi

count=0
declare -a synced_names=()
declare -a synced_bases=()

for src in "$SOURCE_DIR"/*.md; do
    [[ -e "$src" ]] || continue
    file_name=$(basename "$src")
    [[ "$file_name" == "README.md" ]] && continue
    base="${file_name%.md}"

    # Claude Code: 원본 그대로 복사
    cp -f "$src" "$CLAUDE_DIR/$file_name"

    # frontmatter 추출: 첫 줄이 --- 이면, 다음 --- 전까지에서 description: 한 줄 찾기
    description=""
    body=""
    if [[ "$(head -n 1 "$src")" == "---" ]]; then
        # frontmatter 영역(첫 --- 다음 줄부터 두 번째 --- 직전까지)에서 description 추출
        description=$(sed -n '2,/^---$/{ s/^[[:space:]]*description:[[:space:]]*//p; }' "$src" \
                     | head -n 1 \
                     | sed -e 's/^"\(.*\)"$/\1/' -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//')
        # 본문: 두 번째 --- 다음 줄부터 끝까지
        body=$(awk 'BEGIN{fm=0} /^---$/{fm++; next} fm>=2{print}' "$src")
    else
        body=$(cat "$src")
    fi

    if [[ -z "$description" ]]; then
        description="펫자리 프로젝트 슬래시 커맨드: /$base"
    fi

    skill_dir="$SKILLS_DIR/$base"
    mkdir -p "$skill_dir"
    {
        printf -- "---\n"
        printf -- "name: %s\n" "$base"
        printf -- "description: %s\n" "$description"
        printf -- "---\n"
        printf -- "%s" "$body"
    } > "$skill_dir/SKILL.md"

    synced_names+=("$file_name")
    synced_bases+=("$base")
    count=$((count + 1))
    echo "synced: $base"
done

# orphan 제거 — Claude 단일 파일
contains() {
    local needle="$1"; shift
    local item
    for item in "$@"; do
        [[ "$item" == "$needle" ]] && return 0
    done
    return 1
}

for existing in "$CLAUDE_DIR"/*.md; do
    [[ -e "$existing" ]] || continue
    existing_name=$(basename "$existing")
    if ! contains "$existing_name" "${synced_names[@]}"; then
        rm -f "$existing"
        echo "removed orphan (claude): $existing_name"
    fi
done

for existing_dir in "$SKILLS_DIR"/*/; do
    [[ -d "$existing_dir" ]] || continue
    existing_base=$(basename "$existing_dir")
    if ! contains "$existing_base" "${synced_bases[@]}"; then
        rm -rf "$existing_dir"
        echo "removed orphan (codex): $existing_base/"
    fi
done

echo ""
echo "Synced $count prompt(s) -> .claude/commands/, .codex/skills/<name>/SKILL.md"
