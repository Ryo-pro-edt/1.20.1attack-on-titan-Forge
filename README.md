# 立体機動装置 (odmgear) — Minecraft 1.20.1 / Forge

ワイヤーとガス噴射で飛び回る立体機動装置を追加するMOD。**Forge専用で、Fabricでは動かない。**

## ダウンロード

### [⬇ odmgear-1.1.0.jar をダウンロード](https://github.com/Ryo-pro-edt/1.20.1attack-on-titan-Forge/releases/download/v1.1.0/odmgear-1.1.0.jar)

ほかのバージョンは [Releases](https://github.com/Ryo-pro-edt/1.20.1attack-on-titan-Forge/releases) にある。
緑の「Code」ボタンから落とせるZIPはソースコードなので、`mods` に入れても動かない。

## 入れ方

1. Minecraft 1.20.1 用の [Forge](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html) を入れる(動作確認は 47.4.28)。
2. 上のリンクから `odmgear-1.1.0.jar` をダウンロードする。
3. `mods` フォルダーに、展開せずそのまま入れる。
   - **公式ランチャー(Windows)**: `Win` + `R` を押し、`%APPDATA%\.minecraft` を開く。`mods` フォルダーがなければ作る。
   - **Prism Launcher**: インスタンスを選んで「編集」→「Mod」に、jarをドラッグする。
   - **CurseForge**: プロファイルの「…」→「Open Folder」で開いたフォルダーの `mods` に入れる。
4. Forge 1.20.1 で起動する。クリエイティブの「戦闘」タブに「立体機動装置」があれば成功。

ほかに必要な前提MODはない。更新するときは、古い `odmgear-*.jar` を消してから新しいものを入れる。
マルチプレイでは、サーバーと参加者全員に同じバージョンが必要(マルチプレイは動作未確認)。

**English:** Requires Minecraft 1.20.1 with Forge 47 (not Fabric). Download the jar above and put it in your `mods` folder. No other mods are needed.

## レシピ

- **ガスボンベ(4個)**: 火薬1個の上下左右に鉄インゴット4個
- **立体機動装置**: 上段 = トリップワイヤーフック・革・トリップワイヤーフック / 中段 = 鉄インゴット・ピストン・鉄インゴット / 下段 = ガスボンベ・空き・ガスボンベ

## 操作

脚の防具スロットに装備して使う。
| 操作 | 動作 |
|---|---|
| `Z` / `C` 長押し | 左 / 右ワイヤーを射出し、巻き取って飛ぶ。離すと外れる |
| ワイヤー中に `Shift` | 巻き取りを止めて振り子移動 |
| 空中で `Space` を押し直して長押し | ガス噴射。ワイヤー中はその方向にも加速 |
| ガスボンベを右クリック | 装着中の装置にガスを満タンまで補充 |

ワイヤーはブロックのほか、モブにも刺さる(プレイヤーには刺さらない)。照準をモブに合わせるとモブが優先され、
刺さったワイヤーはモブの動きに付いていく。モブが死ぬと外れる。

照準横のかっこは、灰 = 届かない、緑 = 刺さる、橙 = 接続中。

## 調整

`config/odmgear-common.toml` で射程・巻き取り力・噴射力・最高速度・ガス容量を変更できる。
マルチプレイではサーバーとクライアントの両方に、同じ設定で導入する。

## ビルド(開発者向け)

Prism Launcher が取得済みのファイルだけを使うので、ダウンロードは不要。

- `build.ps1` … `build\libs\odmgear-1.1.0.jar` を作る
- `selftest.ps1 -Work <空のフォルダー>` … 実際のゲームを隔離フォルダーで2つ起動し、自動操作で検証する
- `tools\MakeTextures.java` … テクスチャを描き直す
