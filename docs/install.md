# 安裝 Quick Blockout

## 1. 安裝 Java 21 以上

確認版本：`java -version`

## 2. 下載 jar

從 [Releases](https://github.com/shellkz/quick-blockout/releases) 下載 `quick-blockout.jar`，放在固定的資料夾，例如 `C:/Tools/quick-blockout/`。

## 3. 登記給 LLM（以 Claude Code 為例）

三種方式擇一。範例中的 `C:/path/to/quick-blockout.jar` 都要換成 jar 的實際路徑（建議用絕對路徑，斜線用 `/`）。

### 方法 A：請 Claude 設定（推薦）

在 Claude Code 貼上以下整段，只需改第一行的 jar 路徑。Claude 會寫好 skill 檔並試跑一次。網頁版 claude.ai 無法寫入本機檔案，請改用方法 B。

````text
幫我安裝 quick-blockout skill，jar 在 C:/path/to/quick-blockout.jar。
把下面的內容寫成檔案，放到我的使用者 skill 目錄 quick-blockout/SKILL.md
（~/.claude/skills/quick-blockout/SKILL.md），並把內容裡的 C:/path/to/quick-blockout.jar
全部換成上面的實際路徑。寫好後執行一次 `java -version` 和 explain，確認可以執行。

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

### 方法 B：手動建立 skill（所有專案都能用）

1. 建立 `~/.claude/skills/quick-blockout/SKILL.md`（Windows：`C:\Users\<你>\.claude\skills\quick-blockout\SKILL.md`）
2. 貼上以下內容，把 `C:/path/to/quick-blockout.jar` 全部換成 jar 的路徑
3. 重開 Claude Code，輸入 `/quick-blockout` 確認有出現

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

### 方法 C：只在單一專案使用

不建 skill，把以下內容貼進該專案的 `CLAUDE.md`，同樣要換掉 jar 路徑。

````markdown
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
