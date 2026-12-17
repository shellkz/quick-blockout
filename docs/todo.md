

# 實用性
- [x] 可打側面光，不然圓柱從背面打光都是黑的
- [x] 渲染統一尺度(ppu/fill mode)：Solid用公尺定義，根據設定的PPU，決定繪製出物件的大小。
- [x] SpriteExporter可以輸出sprite sheet

# 建模表現力
- [x] transform旋轉 比如直立橫躺圓柱：目前從局部原點中心旋轉不好用，而且union/substract也不能旋轉。
- [x] paint呈現車窗：`{"paint": {"body": node, "region": node, "color": "#203040"}}`，把 body 落在 region 裡的部分塗成 color（車窗、車燈、條紋）。也是透過intersect達成。
- [x] from / to：用半徑+起點+終點，定義圓柱和box，簡化複雜的旋轉處理（斜撐的梯子、柱子、管線）
- [x] group：有transform，可容納一群結點，可以一起平移旋轉縮放

- [x] mirror：	mirror(node, axis) = union(node, group(node) with minus scale)

# 開發自動化
- [x] 自動更新skilil.md和explain：讓commaand持有屬性和flag的描述


# 遊戲引擎整合
- [x] DataSpriteExpoter
    - suface normal(先固定用Godot期望的法向量座標系)
	- albedo with no lighting(只保留edge其他先不做)
- [x] id map：multiple albedo texture
- [x] position + normal：that can wrap texture base on surface
- [x] material based detail normal
- [ ] 處理物件放在容器的遮擋問題。比如：切前後兩層、depth pass + 3D quad

- [ ] percedure generator for floor/wall/pipe(seamless)(modular)

# 進階
- [ ] 引用模板

	比如：生成各種輪胎，存在素材庫
	生成車的時候可以讓他從素材庫挑


- [ ] 能引用使用者的3d模型

	比如草比較難呈現 可以放各種草
	但她就比較難用json呈現 可能要用路徑之類的

- [ ] 基礎素材庫（Built-in Asset Library）。

	我預先生好各種常用物品呢
	比如剛才的輪胎
	窗戶
	門框
	門板
	不同knob


# 不影響整體的小瑕疵
- [ ] 內部色塊邊緣模糊

# 沒急迫性
- [ ] intersect：
	union(substract(carbody, windowcut), intersect(carbody, windowcut))


- [ ] 幫助斜的sprite處理y sort

# 要討論	
- [ ] 用現成的渲染工具(或遊戲引擎)，因為目前場景和渲染基本上都是遊戲引擎的手刻糟糕版本，不如直接在遊戲引擎做，只不過遊戲引擎的程式通常不能run headless，可能要改成mcp
