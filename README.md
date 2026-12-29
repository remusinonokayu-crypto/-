# Chat Trigger (Fabric 1.20.4)

Minecraft 1.20.4 (Fabric) 向けのチャット連動アクションMODです。
`.github/workflows/build.yml` を同梱しているため、**ローカルに Java / Gradle を入れなくても GitHub Actions 上で `.jar` を自動ビルドしてダウンロードできます。**

## GitHub Actions で `.jar` を作る手順

1. GitHub で新しい空のリポジトリを作成します（Public / Private どちらでも可）。
2. このZIPを展開した中身（`.github` フォルダを含むすべて）をリポジトリにアップロード（push）します。
   - ブラウザからアップロードする場合は、隠しフォルダ `.github` が含まれるよう注意してください。
3. GitHub 上の **Actions** タブを開くと、`Build Fabric Mod` が自動で実行されます。
4. 完了後（緑のチェックマーク）、そのワークフローをクリックし、下部の **Artifacts** から `chattrigger-1.20.4-jar` をダウンロードします。
5. ダウンロードしたZIPを展開し、中の `chattrigger-1.0.0.jar` を `.minecraft/mods/` に入れて起動します。

## 使い方
- ゲーム内で `O` キー（キー設定から変更可能）を押すと設定画面が開きます。
- `+ 行を追加` でルールを追加し、検知テキスト・待機秒数・ホットバー番号（1〜9）・長押し秒数・アクション（RIGHT / LEFT / KEY）・元スロット復帰・キーバインド自動認識を設定できます。
- 保存先は `config/chat_trigger_rules.json` です。
