## 6. 能不能看懂程式碼（準備要點）

- sealed / permits / non-sealed：為什麼節點封閉、形狀開放
- 抽象類別 vs 介面：package-private 方法只能放在類別
- package-private 的範圍：只有同一個 package，子 package 也不算
- `Primitive.withStateOf`：存取另一個物件的 private 欄位，要透過 `Primitive` 型別的參照，不能透過型別變數 `T`
- covariant return：`Box.copy()` 回傳 `Box`
- 不可變的值（Transform、Color、Mesh）放在可變的物件裡
- `FaceList`：合併重複角點、Newell 法線、丟掉沒有面積的面
- `Csg`：面 → JCSG Polygon、顏色存在 `PropertyStorage`、最後扇形三角化
- 為什麼需要 JavaFX：JCSG 的 `PropertyStorage` 載入 `javafx.scene.paint.Color`
- `SpriteExporter` 的渲染步驟（投影、剔除、z-buffer、光照、邊線、超取樣）
- `Json`：遞迴下降 parser
- `Fields` / `SolidJson`：如何產生帶 JSON 路徑的錯誤訊息

## 7. 對程式的把握和理解（準備要點）

設計決策與取捨：

- 拿掉 MeshBuilder 介面：只有一種實作，沒有更換需求（YAGNI）；JCSG 仍封裝在 package-private 程式碼中
- 「節點自己計算」vs「外部 switch」：加節點種類容易 vs 加新處理容易（expression problem）
- 可變的場景物件 vs 不可變的值物件：何時會出錯、`copy()` 的用途
- n 邊形進 CSG vs 三角化後進 CSG：碎片數量的差異
- CLI 取代 MCP：核心（JSON → Solid）相同，CLI 不需協定與額外依賴

已知限制：

- 沒有旋轉，形狀只能沿 X / Y / Z 擺放
- BSP CSG 在共平面時的數值穩定性有限，以建模規則（重疊、凸出表面）避開
- 依賴 JavaFX（只用到 `Color` 類別）
- glTF 輸出尚未完成
- `Transform` 隱藏後沒有公開的縮放操作

之後的方向：glTF 輸出、Transform 加旋轉、`setBottom(y)` 等以自身幾何定位的操作、遊戲引擎（Godot）資源輸出。
