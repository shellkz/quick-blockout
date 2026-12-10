

# 實用性
- [x] 可打側面光，不然圓柱從背面打光都是黑的
- [x] 渲染統一尺度(ppu/fill mode)：Solid用公尺定義，根據設定的PPU，決定繪製出物件的大小。
- [x] SpriteExporter可以輸出sprite sheet
# 建模表現力
- [ ] transform旋轉 比如直立橫躺圓柱
- [ ] 斜面上往內縮再extrude(車窗之類的)

	或者說不挖除 只改變重疊體積的類型(像是長方體刺進斜面，呈現車窗)


# 遊戲引擎整合
- [ ] suface normal
- [ ] id map for multiple albedo texture
- [ ] 幫助斜的sprite處理y sort

# 開發自動化
- [x] 自動更新skilil.md和explain：讓commaand持有屬性和flag的描述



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


# 要討論	
- [ ] 用現成的渲染工具(或遊戲引擎)
