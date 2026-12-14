# 動機

<img src="images/introduction.png" alt="introduction">


# Quick Blockout

`quick-blockout` 是一個 CLI 程式，把描述物品形狀的 JSON 轉換成 3D 模型、渲染圖和遊戲引擎用的貼圖。

授權 LLM 執行它，就能當成「文字轉多媒體」的工具使用，適合產生遊戲素材、建構原型場景。


# 使用方式

1. 使用者用口語要 LLM 產生特定物品。

    例如：

    ```text
    用 quick-blockout 在 C:/Game/assets/props 產生三個紙箱，
    一個疊在另外兩個上面，稍微有些水平位置和旋轉偏移。
    ```

2. LLM 透過 `quick-blockout` 產生該物品的 3D 模型或渲染圖。

    <img src="images/cardboard_boxes.png" width="720" alt="three cardboard boxes">

3. LLM 提供預覽圖，使用者反覆修改到滿意為止。

    例如：

    ```text
    把上面那個箱子打開。
    ```

    <img src="images/cardboard_boxes_edited.png" width="720" alt="the top box opened">

# 展示場景

https://github.com/user-attachments/assets/2703af24-650f-41fe-aa04-d260cf9e008b


# 運作方式

1. LLM 透過 CLI 執行 `quick-blockout`。
2. 使用者用口語要 LLM 產生特定物品。
3. LLM 依照 `quick-blockout` 提供的規則描述物品的形狀，存成 JSON。

    形狀由基本形狀（`box`、`cylinder`、`frustum`、`sphere`）和形狀操作（`union`、`subtract`、`paint`、`group`、`mirror`）組成。

    例如一個雪人：

    ```text
    雪人.json
      union
        圓錐（最上面）      // 鼻子
        union
          小球（上面）      // 上半身
          大球（下面）      // 下半身
    ```

4. LLM 透過 `quick-blockout` 把 JSON 輸出成不同格式的媒體。

    例如：3D 模型檔（`glTF`、`obj`）、渲染圖、遊戲引擎用貼圖（法向量貼圖 normal map、材質貼圖 ID map）。


# 特色功能

## 1. 直接渲染

<p>
  <img src="images/zaisu_render.png" width="1080" alt="zaisu render">
</p>

## 2. 動態光影（normal map）

<p>
  <img src="images/zaisu_normal.png" width="1080" alt="zaisu normal map">
</p>

https://github.com/user-attachments/assets/46eae5eb-1b30-4b3c-8176-78e3a03461ae

## 3. 動態替換材質（ID map）

<p>
  <img src="images/idmap.png" alt="ID map">
</p>




# 物件的組成：以Solid 樹描述3D模型

模型以一棵 Solid 樹描述。Solid 分成兩種：

- **基本形狀（Primitive）**：定義一個形狀，是樹的葉節點。
- **計算（Union、Subtract）**：組合兩個 Solid，是樹的內部節點；左右子節點可以是基本形狀，也可以是另一個計算。

```
Solid（sealed 抽象類別）
├── Primitive（抽象，non-sealed）：定義基本形狀、擺放、顏色
│   ├── Box        方塊
│   ├── Cylinder   圓柱
│   ├── Frustum    台狀（斜坡、屋頂、角錐）
│   └── Sphere     球體
├── Union          計算：左右兩個 Solid 的聯集
└── Subtract       計算：左邊的 Solid 減去右邊的 Solid
```

設計重點：

- **sealed**：Solid 的種類固定為 Primitive、Union、Subtract 三種；形狀種類則以 `non-sealed` 的 Primitive 開放擴充。
- **抽象類別而非介面**：介面方法一定是 public，用抽象類別才能讓計算形狀用的方法保持 package-private，計算方式不出現在公開 API。
- **封裝**：各種 Primitive 有各自的形狀參數（尺寸為正、半徑不能都是 0），只能透過 Primitive 各自提供的建構子與 setter 修改，參數會被檢查，避免資料被改壞；擺放方式也藏在 Primitive 內部，外部只能用 `translate`、`setPosition` 操作。



# 物件的關係：Solid各自的職責

```mermaid
classDiagram
    class Solid {
        <<abstract>>
        +union(Solid other) Solid
        +subtract(Solid other) Solid
        +toMesh() Mesh
    }
    class Primitive {
        <<abstract>>
        -Transform transform
        -color
        +translate(dx, dy, dz) Primitive
        +setPosition(x, y, z) Primitive
        +setColor(Color) Primitive
        ~toLocalMesh()* 本地座標的形狀
        +toMesh() 套用transform由本地座標轉世界座標
    }
    class Union {
        -Solid left
        -Solid right
        +toMesh() 聯集左右兩邊的mesh
    }
    class Subtract {
        -Solid left
        -Solid right
        +toMesh() 左邊的mesh減去右邊的mesh
    }
    class Box {
        ~toLocalMesh() 本地座標的方塊
    }
    class Cylinder {
        ~toLocalMesh() 本地座標的圓柱
    }
    class Frustum {
        ~toLocalMesh() 本地座標的台型
    }
    class Sphere {
        ~toLocalMesh() 本地座標的球
    }
  
    class Mesh

    Solid <|-- Primitive
    Solid <|-- Union
    Solid <|-- Subtract
    Primitive <|-- Box
    Primitive <|-- Cylinder
    Primitive <|-- Frustum
    Primitive <|-- Sphere
    Solid ..> Mesh : toMesh() 產生
```

- **繼承**：所有節點都是 Solid；四種基本形狀繼承 Primitive，共用擺放與顏色，只各自定義本地形狀。
- **組合（has-a）**：Union、Subtract 各持有左右兩個 Solid。因為持有的是 Solid 而不是特定的Primtive，計算可以再套計算，組出任意深的樹（Composite pattern）。
- **依賴**：Solid 產生 Mesh，Mesh 是描述3D模型的資料。
- **多型**：新增形狀只要寫一個新的 Primitive 子類別；新增計算只要寫一個新的 Solid 子類別，處理左右子 Solid 的形狀運算。



# 物件的交互：把Solid樹轉3D模型

以雪人為例（簡化）：

```
root: Union
├── 鼻子: Cylinder（圓錐）
└── 身體: Union
    ├── 頭: Sphere（小）
    └── 下半身: Sphere（大）
```

```mermaid
sequenceDiagram
    participant U as 使用者
    participant R as root: Union
    participant N as 鼻子: Cylinder
    participant B as 身體: Union
    participant H as 頭: Sphere
    participant L as 下半身: Sphere

    U->>R: toMesh()
    R->>N: 取得形狀
    N-->>R: 基本形狀（圓錐）
    R->>B: 取得形狀
    B->>H: 取得形狀
    H-->>B: 基本形狀（小球）
    B->>L: 取得形狀
    L-->>B: 基本形狀（大球）
    Note over B: 兩個子形狀都到齊，計算聯集
    B-->>R: 身體的形狀
    Note over R: 兩個子形狀都到齊，計算聯集
    R-->>U: 整個雪人的 Mesh
```



# 交互如何變成成品
```mermaid
flowchart LR
    U[使用者] --> J["JSON + 指令"]
    L[llm] --> J
    J --> C{cli}
    C -->|explain| E[規則與範例]
    C -->|build| S[Solid]
    S -->|"toMesh()"| M[Mesh]
    M -->|"Exporter.export(mesh)"| O[模型或渲染圖]
```


# 未來方向
1. 引用模板

  比如：生成各種輪胎，存在素材庫。生成車的時候，可以讓llm從素材庫挑。透過引用id而非load整坨json，可以減少輸入token。
  
2. 能引用使用者提供的3D模型

  比如：先把各種葉子的模型建好，讓llm直接引用，而非自己推理怎麼設定曲面。


3. 遊戲引擎整合

  比如：寫遊戲引擎的插件，能把quick-blockout產生的結果，設定成可以立刻用的遊戲物件
