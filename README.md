# Quick Blockout

https://github.com/user-attachments/assets/2703af24-650f-41fe-aa04-d260cf9e008b

`quick-blockout` 是一個 CLI 程式，把描述物品形狀的 JSON 轉換成 3D 模型、渲染圖和遊戲引擎用的貼圖。

授權 LLM 執行它，就能當成「文字轉多媒體」的工具使用，適合產生遊戲素材、建構原型場景。

# 安裝

1. 安裝 Java 21 以上
2. 下載 jar
3. 登記給 LLM（以 Claude Code 為例）

詳細步驟見 [docs/install.md](docs/install.md)。

# 使用方式

1. 使用者用口語要 LLM 產生特定物品。

    例如：

    ```text
    用 quick-blockout 在 C:/Game/assets/props 產生三個紙箱，
    一個疊在另外兩個上面，稍微有些水平位置和旋轉偏移。
    ```

2. LLM 透過 `quick-blockout` 產生該物品的 3D 模型或渲染圖。

    <img src="docs/images/cardboard_boxes.png" width="720" alt="three cardboard boxes">

3. LLM 提供預覽圖，使用者反覆修改到滿意為止。

    例如：

    ```text
    把上面那個箱子打開。
    ```

    <img src="docs/images/cardboard_boxes_edited.png" width="720" alt="the top box opened">

# 運作方式

1. LLM 透過 CLI 執行 `quick-blockout`。
2. 使用者用口語要 LLM 產生特定物品。
3. LLM 依照 `quick-blockout` 提供的規則描述物品的形狀，存成 JSON。

    形狀由基本形狀（`box`、`cylinder`、`frustum`、`sphere`）和形狀操作（`union`、`subtract`、`paint`、`group`、`mirror`）組成。

    ```json
    { "sprite": { "size": 64, "pitch": 30, "directions": 8, "edges": true },
      "solid": { "union": [
        { "sphere": { "radius": 0.35, "at": [0, 0.35, 0], "color": "#ebf0f5" } },
        { "subtract": [ { "box": { "size": [1, 1, 1] } },
                        { "cylinder": { "radius": 0.3, "height": 2, "rotate": [0, 0, 90] } } ] }
      ] } }
    ```

4. LLM 透過 `quick-blockout` 把 JSON 輸出成不同格式的媒體。

    例如：3D 模型檔（`glTF`、`obj`）、渲染圖、遊戲引擎用貼圖（法向量貼圖 normal map、材質貼圖 ID map）。



# 特色功能

## 1. 直接渲染

<p>
  <img src="docs/images/zaisu_render.png" width="1080" alt="zaisu render">
</p>

## 2. 動態光影（normal map）

<p>
  <img src="docs/images/zaisu_normal.png" width="1080" alt="zaisu normal map">
</p>

https://github.com/user-attachments/assets/46eae5eb-1b30-4b3c-8176-78e3a03461ae

## 3. 動態替換材質（ID map）

<p>
  <img src="docs/images/idmap.png" alt="ID map">
</p>

# 類似產品比較
| | quick-blockout（llm + CLI） | 專用 3D 生成服務 |
|---|---|---|
| **每個模型花多少錢** | Opus 計費：約 3 台幣<br>Sonnet 計費：約 1.5 台幣 | 約 3 台幣<br>（每月 600 台幣，約 200 個模型） |
| **花多少 token** | 每模型約7k tokens | 用 credits 計費 |
| **修改花費** | **低**：只改 JSON，一個變體約 2k 新 token | **高**：重新生成通常要再扣一次 credits |
| **精細度** | 低：基本形狀組成的 blockout | 高：細緻網格和貼圖 |

適合：需要反覆修改、做很多變體、接入自動化流程、對模型完成度要求不高的情境。