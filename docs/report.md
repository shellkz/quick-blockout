# 動機

<img src="images/introduction.png" alt="introduction">

<!--
分鏡稿：
我想做一個公車站的場景，需要公車亭、站牌、板凳。
打開blender，sweating gamer
半小時候
blender只有一個方塊，void eye 
有了quick-blockout
詠唱咒語"小鐵皮屋的公車站、日本鄉下那種"，流口水智障
拿到模型和渲染圖，開心倉鼠
-->


## 運作
0. quick-blockout是一支cli，下載登記後llm就能直接存取。

1. llm根據使用者指示，用文字描述3D模型，存在json。

    比如(簡化示意)：
    ```
    雪人.json
      union
        圓錐 最上面     //鼻子
        union
          球 小顆 上面  //上半身
          球 大顆 下面  //下半身
    ```

2. llm呼叫quick-blockout，把json轉換成 3D 模型，輸出到使用者指定的目錄。


# 跟市面上常見的3D模型生成服務有什麼差別?
| | quick-blockout（agent + CLI） | 專用 3D 生成服務 |
|---|---|---|
| **每個模型花多少錢** | Opus 計費：約 3 台幣<br>Sonnet 計費：約 1.5 台幣 | 約 3 台幣<br>（每月 600 台幣，約 200 個模型） |
| **花多少 token** | 每模型約7k tokens | 用 credits 計費 |
| **修改花費** | **低**：只改 JSON，一個變體約 2k 新 token | **高**：重新生成通常要再扣一次 credits |
| **精細度** | 低：基本形狀組成的 blockout，沒有貼圖，適合當原型素材 | 高：細緻網格和貼圖，可以直接商用 |
| **接入方式** | 不用專門的生成模型，通用的 agent 就能用；打包成二進位執行檔案，可以不用安裝jre | 要註冊帳號、設定 API key 或 MCP |
| **自動化** | 容易：純 CLI 加 JSON，可以放進腳本，結果每次一樣 | 可以透過 API 或 MCP，但結果不固定 |
| **控制與重用** | 尺寸和位置都能精確指定；可以組合之前生成過的 JSON | 只能靠提示詞或圖片間接控制 |

適合：需要反覆修改、做很多變體、接入自動化流程、對模型完成度要求不高的情境。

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
