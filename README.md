# Morning Digest（毎朝6時のパーソナル朝刊アプリ）

毎朝6時に以下の情報を自動収集・AI要約し、Androidアプリへ通知＆配信する完全無料構成のプロジェクトです。

- **ニュース（5ジャンル・各3〜5件）**：国内 / 国際 / スポーツ / 経済 / AI
- **note（毎日3件・各1件ずつ）**：学び / AI活用 / 今人気のある記事
- **トレンド**：Google トレンド（日本）

---

## 全体構成（維持費ゼロ・完全無料）

1. **GitHub Actions**（`.github/workflows/daily_digest.yml`）
   - 毎日 **5:30 JST** に `collector/generate_digest.py` を自動実行し、RSSから最新記事を取得。
   - **Gemini API 無料枠**（`gemini-helium`）で各ジャンルの記事を厳選＆日本語要約し、`docs/daily_digest.json` を更新してリポジトリにコミット。
2. **GitHub Pages**（`docs/`）
   - `https://<ユーザー名>.github.io/<リポジトリ名>/daily_digest.json` として無料配信。
3. **Androidアプリ**（`android/`）
   - Kotlin + Jetpack Compose + Material 3。
   - **WorkManager** により毎日 **朝6:00** に自動取得＆ローカル通知を配信（設定画面から時刻変更・テスト通知送信も可能）。

---

## セットアップ手順

### 1. GitHub リポジトリにプッシュ＆自動配信を有効化

1. このフォルダを GitHub の公開（Public）リポジトリにプッシュします。
2. **（任意・おすすめ）AI要約を有効化**
   - [Google AI Studio](https://aistudio.google.com/apikey) で無料の `GEMINI_API_KEY` を発行します。
   - GitHub リポジトリの **Settings > Secrets and variables > Actions > New repository secret** で `GEMINI_API_KEY` を登録します。
   - ※ APIキー未設定でも RSS の生テキストから自動生成されます。
3. **GitHub Pages を有効化**
   - リポジトリの **Settings > Pages** で Source を **Deploy from a branch**、Branch を `main` / `/docs` に設定して保存します。
   - 数分後、`https://<ユーザー名>.github.io/<リポジトリ名>/daily_digest.json` にアクセスできるようになります。
4. **初回テスト実行**
   - GitHub の **Actions** タブから `Generate Daily Morning Digest` を選び **Run workflow** を押すと、今すぐ最新データで `docs/daily_digest.json` が生成されます。

### 2. Android アプリのビルド＆実行

1. [Android Studio](https://developer.android.com/studio) で `android/` フォルダを開きます。
2. Gradle Sync 完了後、AndroidエミュレータまたはUSB接続した実機で **Run** します。
3. アプリ起動後、右上の **設定アイコン（歯車）** を開き、手順1で公開した `daily_digest.json` の URL を入力して保存します。
   - 通知時刻はデフォルトで **06:00** に設定されています。
   - 設定画面の **「今すぐテスト通知を送る」** から通知の動作確認ができます。
   - （固定URLを埋め込みたい場合は `android/app/build.gradle.kts` の `DEFAULT_DIGEST_URL` に設定してください）

---

## ディレクトリ構成

```text
morning-digest/
├── .github/workflows/daily_digest.yml  # 毎日朝5:30 JST 自動収集ワークフロー
├── collector/
│   ├── generate_digest.py              # RSS収集 + Gemini API 厳選・要約スクリプト
│   └── requirements.txt
├── docs/
│   ├── daily_digest.json               # 配信用JSON（GitHub Pagesで公開）
│   └── index.html                      # ブラウザ確認用プレビューページ
└── android/                            # Android Studio プロジェクト (Kotlin / Compose)
```
