#!/usr/bin/env bash
# BASE（比べる元のコミット）から HEAD までに変わったファイルを見て、テスト・ビルドするモジュールを1行に1つ出す。
# - アプリのフォルダだけが変わった → そのアプリ
# - track-common が変わった → track-common と、それを使うアプリ
# - common・Gradle の設定・CI が変わった、または BASE が無い（最初の push など） → 全部
# 使い方: bash tools/changed-modules.sh <BASE>   /   bash tools/changed-modules.sh --self-test
set -euo pipefail
cd "$(dirname "$0")/.."

modules() { sed -nE 's/^include\(":([^"]+)"\)$/\1/p' settings.gradle.kts; }
users_of() { for m in $(modules); do grep -q "project(\":$1\")" "$m/build.gradle.kts" 2>/dev/null && echo "$m"; done; }

# 変わったファイルの一覧（標準入力）からモジュールを決める
decide() {
  local all=0 out=""
  local mods
  mods=" $(modules | tr '\n' ' ') "
  while IFS= read -r f; do
    [ -z "$f" ] && continue
    top="${f%%/*}"
    case "$top" in
      common | build-logic | gradle | build.gradle.kts | settings.gradle.kts | gradle.properties | gradlew | gradlew.bat | .github | tools) all=1 ;;
      track-common) out+=" track-common $(users_of track-common | tr '\n' ' ')" ;;
      *) [[ "$mods" == *" $top "* ]] && out+=" $top" ;;
    esac
  done
  if [ "$all" = 1 ]; then modules; else tr ' ' '\n' <<< "$out" | sed '/^$/d' | sort -u; fi
}

if [ "${1:-}" = "--self-test" ]; then
  got="$(printf 'idea-memo/src/a.kt\nidea-memo/build.gradle.kts\n' | decide | tr '\n' ' ')"
  [ "$got" = "idea-memo " ] || { echo "self-test 失敗（アプリだけ）: $got"; exit 1; }
  got="$(printf 'track-common/src/x.kt\n' | decide | tr '\n' ' ')"
  [[ "$got" == *"track-common"* && "$got" == *"navi"* && "$got" != *"idea-memo"* ]] || { echo "self-test 失敗（track-common）: $got"; exit 1; }
  got="$(printf 'common/src/x.kt\n' | decide | wc -l)"
  [ "$got" = "$(modules | wc -l)" ] || { echo "self-test 失敗（common は全部）: $got"; exit 1; }
  got="$(printf 'README.md\n' | decide | wc -l)"
  [ "$got" = 0 ] || { echo "self-test 失敗（資料だけ）: $got"; exit 1; }
  echo "changed-modules self-test: OK"
  exit 0
fi

base="${1:-}"
if [ -z "$base" ] || [ "$base" = 0000000000000000000000000000000000000000 ] || ! git cat-file -e "$base^{commit}" 2>/dev/null; then
  modules
else
  git diff --name-only "$base" HEAD | decide
fi
