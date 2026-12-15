# ttech-apps — エージェント向けの指示

T-tech Store で配布する、端末の中で完結する小さな Android アプリのモノレポ（**公開リポジトリ**）。ストア本体は `kawamonn91/ttech-store`。サーバーを持つアプリ・非公開のデータを扱うアプリは、それぞれ自分のリポジトリに置く（ここには入れない）。

## 構成

- アプリ1本 = ルート直下の1フォルダ（`settings.gradle.kts` に include）。パッケージは `com.ttech.<ハイフン除去名>`
- `common/`（テーマ・共有・更新確認）と `track-common/`（走行記録の共通処理）は共通部品
- Gradle はルートで実行（`./gradlew :weight-log:assembleDebug`）。JDK 17・compileSdk 37

## CI（`.github/workflows/ci.yml`、ジョブ `build`）

- PR で変わったアプリだけを単体テスト・ビルドする（`tools/changed-modules.sh`）。`common`・Gradle の設定・CI が変わったら全部
- 公開リポジトリなので、秘密の値・内部情報（IP・トンネル ID など）を入れない。`repo-guard.py` が検査する

## リリース

- 自動: 持ち主の PR で `versionCode` を上げてマージ → `auto-release.yml` → `release-app.yml` が署名済み APK と `auto-publish.json`（検査は ttech-store の `workers/scan`）を Release に置く → raspi1 の `auto-publish-apps.sh`（ttech-store 側）がストアへ公開
- 手動: `アプリ名/v版` のタグを push。初回の登録は T-tech Store の `web/scripts/publish-app.mjs`（手元から）
- 署名鍵は各アプリのフォルダ（Git の対象外）と `G:\マイドライブ\app\<アプリ名>\`。Secrets は `bash tools/set-release-secrets.sh <アプリ名>`

## アプリを足したとき

1. `settings.gradle.kts` に include する
2. 鍵の証明書の SHA-256 を `release-app.yml` の `case` に足す
3. `bash tools/set-release-secrets.sh <アプリ名>`

## ブランチ・PR

- main へ直接 push しない。作業ブランチから PR を作り、CI（`build`）が通ったらマージする
