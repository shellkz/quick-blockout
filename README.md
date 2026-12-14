# Quick Blockout



https://github.com/user-attachments/assets/2703af24-650f-41fe-aa04-d260cf9e008b


1. 用json描述檔，以基本形狀（Box、Cylinder、Frustum、Sphere…），透過 union / subtract / paint / group / mirror 組合出3D模型。

2. 輸出`glTF`、渲染圖、遊戲引擎用貼圖(法向量、idmap)。

3. 包裝成`cli`，適用於結合`llm`快速產生媒體素材。比如：遊戲的資材、影片示意圖。


# 特色功能
## 1. 直接渲染
<p>
  <img src="docs/images/zaisu_render.png" width="1080" alt="zaisu">
</p>

## 2. 動態光影
<p>
  <img src="docs/images/zaisu_normal.png" width="1080" alt="zaisu normal map">
</p>


https://github.com/user-attachments/assets/46eae5eb-1b30-4b3c-8176-78e3a03461ae


## 3. 動態替換材質
<p>
  <img src="docs/images/idmap.png" alt="id map">
</p>

# 使用步驟
## 1. 用json定義形狀
  ```json
  { "sprite": { "size": 64, "pitch": 30, "directions": 8, "edges": true },
    "solid": { "union": [
      { "sphere": { "radius": 0.35, "at": [0, 0.35, 0], "color": "#ebf0f5" } },
      { "subtract": [ { "box": { "size": [1, 1, 1] } },
                      { "cylinder": { "radius": 0.3, "height": 2, "rotate": [0, 0, 90] } } ] }
    ] } }
  ```
## 2. 透過cli存取

  - `quick-blockout explain`：輸出規則、完整範例，以及所有指令和選項的說明，給`llm`的解釋
  - `quick-blockout build <sprite|obj|gltf> <json> [out] [選項]`：輸入json，輸出不同格式檔案(主要是模型和sprite)，完整選項見`explain`


## 3. 讓LLM存取cli

1. release下載`jar`，放在知道路徑的目錄
2. 登記給`LLM`，以claude為範例：
    1. 專案內可用，寫 `CLAUDE.md`
    2. 跨專案可用，寫`SKILL.md`

### `SKILL.md` 範例

放在 `~/.claude/skills/quick-blockout/SKILL.md`（Windows：`C:\Users\<你>\.claude\skills\quick-blockout\SKILL.md`）。

> ⚠️ 把範例中的 `C:/path/to/quick-blockout.jar` 全部改成你自己放 jar 的路徑（建議用絕對路徑，斜線用 `/`）。

````markdown
---
name: quick-blockout
description: Build simple 3D blockout models (props, vehicles, buildings, characters made of basic shapes) and render them as pixel-art sprite PNGs from several angles, or export an OBJ mesh. Use when the user wants a sprite, a blockout, or a low-poly placeholder model made from boxes, cylinders, frustums and spheres, or a variant of a model made this way before.
---

# quick-blockout

A command-line tool (Java 21 fat jar). Run it as:

```
java -jar C:/path/to/quick-blockout.jar <command>
```

Relative paths in the arguments are resolved from the current directory.

## Steps

1. Run `explain` first, once per conversation, and follow its rules and examples:
   `java -jar C:/path/to/quick-blockout.jar explain`
2. Write the model as a JSON file in its own folder, named after the model, such as
   `dumpster/dumpster.json`. build writes next to it: `sprites/<name>_yaw045_pitch030.png`
   and so on for sprites (plus `<name>_meta.json`, and normal or material maps when
   they are turned on), `<name>.obj` for a mesh. Keep the JSON there so it can be
   edited and rebuilt later.
3. Build:
   - sprites: `java -jar C:/path/to/quick-blockout.jar build sprite <model.json> --preview <temp>/<name>_preview.png`
   - mesh: `java -jar C:/path/to/quick-blockout.jar build obj <model.json> --preview <temp>/<name>_preview.png`
   - `<temp>` is your own scratch folder (such as a scratchpad), or else the system
     temp folder. Keep previews out of the game project, so the engine does not
     import them.
   - Other options, such as `--sheet` for a sprite sheet, `--ppu`, or `--normal` and
     `--unlit` for an engine with its own lighting, are listed with what they do in the
     COMMANDS section of `explain`; use them as it says. When build prints something
     for the user (a frame order, an anchor pixel), pass it on.
4. If the exit code is not 0, read the error: it starts with the JSON path of the problem
   (for example `solid.union[2].cylinder.radius`). Fix that spot and build again.
   Exit code 1 means an invalid model file, 2 a wrong command line.
5. Do not open the images yourself. The preview (front, 45 degrees and side views) is
   the file given to `--preview`. If you have a tool that sends a file to the user,
   send the preview with it; otherwise report its path as a link, so the user can check the shape.
   Look at it only if the user says something is wrong.

## Scale

Sprites for one game should share one scale, in pixels per meter (ppu).
1. Find the project's ppu: a "quick-blockout ppu" line in the project's CLAUDE.md,
   or "ppu" in model JSON files built earlier in this project.
2. If there is none, ask the user once: what ppu to use (tile pixels / tile meters,
   e.g. 48 px tiles of 1 m -> 48), or whether to fit each model to a fixed size
   instead. Write the answer into the project's CLAUDE.md, such as
   `quick-blockout ppu: 48` or `quick-blockout ppu: none (fit to size)`.
3. Put it in the model file as "sprite": {"ppu": 48} (no "size"), so rebuilds and
   variants keep the same scale. build prints the anchor pixel: tell the user, it is
   the sprite's pivot for the game engine.

## Variants

When the user asks for a variant of an existing model (for example "the signpost, but
with a square sign"), copy its JSON into a new folder named after the variant (such as
`square_signpost/square_signpost.json`), change only the parts asked for, and build it
there. Leave the original JSON
and its sprites as they are, unless the user asks to change the original.

Put the model's folder where the user asks; in a game project, usually its asset folder,
such as `assets/sprites/<model>/`. If unsure, ask.
````

寫在 `CLAUDE.md` 時，不需要開頭 `---` 之間的那段，其餘內容照貼即可（同樣要改 jar 路徑）。
