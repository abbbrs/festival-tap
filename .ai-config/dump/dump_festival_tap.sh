#!/usr/bin/env bash
# =============================================================================
# dump_festival_tap.sh – Full Project Dump for AI-Assisted Coding
# =============================================================================
#
# Generates a single text dump of the Beer Tap Dispenser codebase,
# including all blueprints, ADRs, user stories, source code, contracts,
# and configuration.  Output is designed to be fed to an AI assistant
# as a "restart package" (Manifesto §20).
#
# ============================
# DIRECTORIES INCLUDED IN DUMP
# ============================
#
#   festival-tap/
#   ├── .ai-config/          (blueprints, manifesto, decisions, features)
#   ├── api-contract/        (OpenAPI spec)
#   ├── user-stories/        (user stories per feature)
#   ├── common/              (shared runtime utilities)
#   ├── test-support/        (shared test utilities)
#   ├── backend/             (Spring Boot monolith)
#   ├── frontend/            (Angular app – future)
#   ├── (any other top-level directory not in EXCLUDE_DIRS)
#   └── root-level config files (pom.xml, .gitignore, README.txt, etc.)
#
#   Directories EXCLUDED: .git, target, node_modules, build, dist,
#   .idea, .vscode, .gradle, .m2, logs, data, volumes, out.
#
# USAGE
#   Run from the project root (festival-tap/):
#
#     chmod +x .ai-config/dump/dump_festival_tap.sh && ./.ai-config/dump/dump_festival_tap.sh > .ai-config/dump/ai-context-dump.txt
#
#   Or, if you prefer to keep the log in the current directory:
#
#     ./.ai-config/dump/dump_festival_tap.sh > dump_festival_tap.log
# =============================================================================

# bash 3.2 compatible (macOS default)
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"

info() { echo "[INFO] $*" >&2; }

info "Script started."
info "Project root : $PROJECT_ROOT"

# ---------------------------------------------------------------------------
# Configuration — space-separated strings (bash 3.2, no associative arrays)
# ---------------------------------------------------------------------------

# File extensions to include (lowercase, no dot)
TEXT_EXTENSIONS="java xml yml yaml properties json md adoc sh bash txt sql html css js ts less scss cfg conf gitignore gitattributes editorconfig"

# Exact filenames always included regardless of extension
EXACT_NAMES="pom.xml .gitignore .gitattributes .editorconfig Dockerfile docker-compose.yml Makefile start-infra.sh README LICENSE CHANGELOG"

# Filename prefixes: README.*, CHANGELOG.*, Dockerfile.*
INCLUDE_PREFIXES="README CHANGELOG Dockerfile"

# Filenames to always exclude (the output file wherever it lands)
EXCLUDE_FILENAMES="ai-context-dump.txt"

# Directory names to skip entirely
EXCLUDE_DIRS=".git .idea .vscode .gradle .m2 target build dist out node_modules logs data volumes"

# ---------------------------------------------------------------------------
# should_include FILEPATH → 0 (include) | 1 (skip)
# ---------------------------------------------------------------------------
should_include() {
    local filename
    filename="$(basename "$1")"
    local ext="${filename##*.}"
    if [ "$ext" = "$filename" ]; then ext=""; fi   # no dot → no extension

    # Never include the output file
    for excl in $EXCLUDE_FILENAMES; do
        if [ "$filename" = "$excl" ]; then return 1; fi
    done

    # 1. Exact filename match
    for name in $EXACT_NAMES; do
        if [ "$filename" = "$name" ]; then return 0; fi
    done

    # 2. Prefix match (README.*, CHANGELOG.*, Dockerfile.*)
    for prefix in $INCLUDE_PREFIXES; do
        case "$filename" in
            "${prefix}"*) return 0 ;;
        esac
    done

    # 3. Extension match (case-insensitive)
    if [ -n "$ext" ]; then
        local lower_ext
        lower_ext="$(printf '%s' "$ext" | tr '[:upper:]' '[:lower:]')"
        for allowed in $TEXT_EXTENSIONS; do
            if [ "$lower_ext" = "$allowed" ]; then return 0; fi
        done
    fi

    return 1
}

# ---------------------------------------------------------------------------
# is_excluded_dir DIRNAME → 0 (skip) | 1 (keep)
# ---------------------------------------------------------------------------
is_excluded_dir() {
    for excl in $EXCLUDE_DIRS; do
        if [ "$1" = "$excl" ]; then return 0; fi
    done
    return 1
}

# ---------------------------------------------------------------------------
# find_files DIR — prints NUL-delimited file paths, pruning excluded dirs.
# No eval. Prune args built as positional parameters and passed directly.
# ---------------------------------------------------------------------------
find_files() {
    local dir="$1"
    # Build: ( -name A -o -name B -o ... ) -prune -o -type f -print0
    # into $@ so find receives each token as a separate argument — no eval,
    # no word-splitting issues, works on bash 3.2 and macOS BSD find.
    set --
    local first=true
    for excl in $EXCLUDE_DIRS; do
        if $first; then
            set -- "$@" "(" "-name" "$excl"
            first=false
        else
            set -- "$@" "-o" "-name" "$excl"
        fi
    done
    set -- "$@" ")" "-prune" "-o" "-type" "f" "-print0"
    find "$dir" "$@" 2>/dev/null || true
}

# ---------------------------------------------------------------------------
# dump_file FILEPATH — emits header + content to stdout
# ---------------------------------------------------------------------------
dump_file() {
    local file="$1"
    local rel="${file#"$PROJECT_ROOT"/}"

    if ! grep -qI . "$file" 2>/dev/null; then
        info "Skipping binary: $rel"
        return
    fi

    echo "===== $rel ====="
    cat "$file"
    printf '\n\n'
}

# ---------------------------------------------------------------------------
# dump_directory DIR — scans recursively, honouring exclusions
# ---------------------------------------------------------------------------
dump_directory() {
    local dir="$1"
    [ ! -d "$dir" ] && return
    info "Scanning: ${dir#"$PROJECT_ROOT"/}"

    local tmpfile
    tmpfile="$(mktemp /tmp/dump_find_XXXXXX)"
    find_files "$dir" > "$tmpfile"
    while IFS= read -r -d '' file; do
        if should_include "$file"; then
            dump_file "$file"
        fi
    done < "$tmpfile"
    rm -f "$tmpfile"
}

# ---------------------------------------------------------------------------
# Main
# ---------------------------------------------------------------------------
info "Starting dump..."

echo "Code & Config Dump — $(date)"
echo "=============================================="
echo ""

# 1. Root-level files only (no recursion into subdirs)
info "Scanning root-level files..."
local_tmp="$(mktemp /tmp/dump_root_XXXXXX)"
find "$PROJECT_ROOT" -maxdepth 1 -type f -print0 2>/dev/null > "$local_tmp" || true
while IFS= read -r -d '' file; do
    if should_include "$file"; then
        dump_file "$file"
    fi
done < "$local_tmp"
rm -f "$local_tmp"

# 2. All top-level subdirectories — find handles hidden dirs (.ai-config etc.)
#    No dotglob needed; find -mindepth 1 -maxdepth 1 returns them naturally.
dir_tmp="$(mktemp /tmp/dump_dirs_XXXXXX)"
find "$PROJECT_ROOT" -mindepth 1 -maxdepth 1 -type d -print0 2>/dev/null > "$dir_tmp" || true
while IFS= read -r -d '' dir; do
    dir_name="$(basename "$dir")"
    if is_excluded_dir "$dir_name"; then
        info "Skipping excluded dir: $dir_name"
        continue
    fi
    dump_directory "$dir"
done < "$dir_tmp"
rm -f "$dir_tmp"

echo "=============================================="
echo "Dump complete."

info "✅ Done."
