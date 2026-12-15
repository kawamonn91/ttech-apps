#!/usr/bin/env bash
# CD（.github/workflows/release-app.yml）が使う GitHub Secrets を、手元の鍵から登録する（AGENTS.md）。
# アプリごとに、そのフォルダの keystore.properties と署名鍵を tar.gz にまとめ、base64 にして
# SIGNING_<アプリ名を大文字に、- を _ に> に入れる。値はコマンドの引数に出さず、標準入力から gh に渡す。
#
# 使い方（リポジトリの直下で）:
#   bash tools/set-release-secrets.sh                 # 全部（settings.gradle.kts に include したアプリ）
#   bash tools/set-release-secrets.sh weight-log navi # 指定したものだけ
set -euo pipefail

repo="${REPO:-kawamonn91/ttech-apps}"
cd "$(dirname "$0")/.."

prop() { grep "^$2=" "$1" | head -n 1 | cut -d= -f2- | tr -d '\r\n'; }

if [ "$#" -gt 0 ]; then
  apps=("$@")
else
  apps=()
  while read -r m; do apps+=("$m"); done < <(sed -nE 's/^include\(":([^"]+)"\)$/\1/p' settings.gradle.kts)
fi

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

for app in "${apps[@]}"; do
  dir="$app"
  # ライブラリのモジュール（common など）は鍵を持たない
  if [ ! -f "$dir/keystore.properties" ]; then echo "- $app: keystore.properties が無いので飛ばす"; continue; fi
  store_file="$(prop "$dir/keystore.properties" storeFile)"
  [ -f "$dir/$store_file" ] || { echo "$dir/$store_file がありません" >&2; exit 1; }

  files=(keystore.properties "$store_file")
  stage="$work/$app"
  mkdir -p "$stage"
  for f in "${files[@]}"; do mkdir -p "$stage/$(dirname "$f")"; cp "$dir/$f" "$stage/$f"; done

  secret="SIGNING_$(echo "$app" | tr 'a-z-' 'A-Z_')"
  tar -czf - -C "$stage" "${files[@]}" | base64 -w0 | gh secret set "$secret" -R "$repo"
  echo "- $app: $secret（${files[*]}）"
done

gh secret list -R "$repo"
