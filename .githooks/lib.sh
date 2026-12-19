# Shared by the git hooks, bin/check, bin/task, the Stop hook and eisenctl. Source it from bash; it runs nothing.
#
# Evidence says which checks passed on which sources: one file per source key, a line per pass ("tests", "emulator",
# "journeys"). The key is the hash of the exact files the checks read, as git would commit them. So the working copy,
# the staged index and every commit have a key: a partial commit cannot borrow what the whole working copy passed, and
# a rebased commit has only what its own files passed, however its message got there. Evidence lives in the shared git
# directory, so every worktree sees it and no change can carry it along.

# What the APK is built from. A commit or push that changes these changes the app.
EISEN_APP=(apps/android apps/web/src/assets)
# What the checks read: the app, the test scripts and the journeys with their fixtures.
EISEN_INPUTS=("${EISEN_APP[@]}" bin .claude/skills/verify-eisen .githooks .github/workflows/android.yml .github/workflows/android-verify.yml)

eisen_root() { git rev-parse --show-toplevel; }
# State of this worktree only (the Stop hook's rounds, the commit gate's count).
eisen_dir() { local d; d="$(git rev-parse --git-path eisen)"; mkdir -p "$d"; (cd "$d" && pwd); }
# State of every worktree of the clone: the evidence and the gate log.
eisen_shared_dir() { local d; d="$(git rev-parse --path-format=absolute --git-common-dir)/eisen"; mkdir -p "$d"; echo "$d"; }
eisen_log() { echo "$(date +%Y-%m-%dT%H:%M:%S) $*" >> "$(eisen_shared_dir)/gate.log"; }

# The inputs as "mode object<TAB>path" lines: of the working copy (no argument), of the index (--staged), or of a commit.
# The working copy is staged into a throwaway index, so it is hashed as git would commit it: ignored files left out.
eisen_files() (
  set -o pipefail
  cd "$(eisen_root)" || exit 1
  case "${1:-}" in
    "")
      tmp="$(mktemp -d "$(eisen_dir)/key.XXXXXX")" || exit 1
      trap '/bin/rm -rf "$tmp"' EXIT
      index="$(git rev-parse --path-format=absolute --git-path index)"
      [ -f "$index" ] && cp -p "$index" "$tmp/index"
      export GIT_INDEX_FILE="$tmp/index"
      # git add fails on a path that matches nothing, in the folder or in the index.
      paths=()
      for p in "${EISEN_INPUTS[@]}"; do
        if [ -e "$p" ] || [ -n "$(git ls-files -- "$p" | head -1)" ]; then paths+=("$p"); fi
      done
      if [ ${#paths[@]} -gt 0 ]; then git add -A -- "${paths[@]}" || exit 1; fi
      git ls-files -s -- "${EISEN_INPUTS[@]}" | awk -F'\t' '{ split($1, a, " "); print a[1] " " a[2] "\t" $2 }'
      ;;
    --staged)
      git ls-files -s -- "${EISEN_INPUTS[@]}" | awk -F'\t' '{ split($1, a, " "); print a[1] " " a[2] "\t" $2 }'
      ;;
    *)
      tree="$(git rev-parse -q --verify "$1^{tree}")" || { echo "no commit $1" >&2; exit 1; }
      git ls-tree -r "$tree" -- "${EISEN_INPUTS[@]}" | awk -F'\t' '{ split($1, a, " "); print a[1] " " a[3] "\t" $2 }'
      ;;
  esac
)

# The key of the sources: of the working copy, the index (--staged) or a commit, as for eisen_files.
eisen_key() { local files; files="$(set -o pipefail; eisen_files "$@" | LC_ALL=C sort)" || return 1; printf '%s\n' "$files" | git hash-object --stdin; }
eisen_source_hash() { eisen_key; }

# Records that check $1 passed on the sources of key $2 (default: the working copy, now).
eisen_stamp() {
  local key; key="${2:-$(eisen_key)}"; [ -n "$key" ] || return 1
  mkdir -p "$(eisen_shared_dir)/evidence"
  printf '%s\t%s\t%s\t%s\n' "$1" "$(date +%Y-%m-%dT%H:%M:%S)" "$(git rev-parse --short HEAD 2>/dev/null)" "$(eisen_root)" \
    >> "$(eisen_shared_dir)/evidence/$key"
}
# 0 when check $1 passed on the sources of key $2.
eisen_has() { [ -n "${2:-}" ] && grep -q "^$1	" "$(eisen_shared_dir)/evidence/$2" 2>/dev/null; }
# 0 when check $1 passed on these sources: the working copy, or as named by $2 (--staged, a commit).
eisen_stamped() { local key; key="$(eisen_key "${@:2}")" && eisen_has "$1" "$key"; }

# What a commit of these sources may claim: "emulator, tests", "tests", "emulator" or "none".
# The sources are the working copy, or as named by $1 (--staged, a commit).
eisen_verified() {
  local key how; key="$(eisen_key "$@")" || { echo none; return; }
  how=""
  eisen_has emulator "$key" && how="emulator"
  eisen_has tests "$key" && how="${how:+$how, }tests"
  echo "${how:-none}"
}

# 0 when the app's sources differ from the last commit. Reads only: another git in this checkout keeps its lock.
eisen_dirty() { [ -n "$(cd "$(eisen_root)" && git --no-optional-locks status --porcelain -- "${EISEN_APP[@]}")" ]; }
