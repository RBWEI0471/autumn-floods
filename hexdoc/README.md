# 秋水（Autumn Floods）hexdoc 网络书构建

本目录用于通过 [hexdoc](https://hexdoc.hexxy.media/) 将整合包内的帕秋莉手册（`patchouli_books/autumn_floods/`）构建为可部署在 GitHub Pages 上的静态网络书，**不修改原整合包目录结构与手册源文件**。

## 工作原理

- **官方附属插件**：`pyproject.toml` 直接引入与 `manifest.json` 版本对应的 9 个官方 `hexdoc-*` 插件（`hexcasting`、`hexal`、`moreiotas`、`hexflow`、`caduceus`、`hexparse`、`hexcellular`、`hexoverpowered`、`ioticblocks`），自动复用其图案数据、默认译名与预渲染贴图。
- **实时资源整理（`prepare.py`）**：
  - 将 `patchouli_books/autumn_floods/` 暂存到 `.generated/`（仅用于构建，不入库），隐藏空的 `addons` 分类并剥离运行时占位页 `patchouli:everbook_entry` 与自定义键 `autumnfloods:reveal`；
  - 按整合包优先级合并 `resourcepacks/autumn floods/assets`、`秋水核心/.../assets` 与 `kubejs/assets` 中的中文译名与贴图；
  - 自动从 `kubejs/startup_scripts/pattern/name.js`、`ProbeAction.java`、`ReflectAction.java` 提取全部 `homo:*` 图案；
  - 自动从 `kubejs/startup_scripts/pattern/rewrite.js` 与 `kubejs/server_scripts/pattern/tags.js` 提取笔顺改写与 `per_world_pattern` 标签调整；
  - 在隔离的 Node.js VM 沙箱中执行 `kubejs/server_scripts/recipe/recipe.js`，将手册引用的 `minecraft:kjs/*` 合成配方导出为标准原版配方 JSON。
- **轻量适配器（`src/hexdoc_autumn_floods/`）**：
  - 将 `patchouli:pattern` / `manual_pattern` / `manual_pattern_nosig` / `crafting_multi` / `brainsweep` 映射到 `hexdoc-hexcasting` 对应页面类型（同时兼容多态操作复用同一 `op_id`、不同 `anchor` 的写法）；
  - 实现秋水独有的 `patchouli:anvil` 铁砧合成页模板；
  - 在图案加载完成后叠加 `rewrite.js` 与 `tags.js` 的覆写。

## 本地构建与预览

环境要求：[uv](https://docs.astral.sh/uv/)（自动管理 Python 3.12）与 Node.js（用于解析 `recipe.js`）。

```bash
cd hexdoc
uv sync --python 3.12
uv run python prepare.py

# Linux / macOS
GITHUB_REPOSITORY=RBWEI0471/autumn-floods \
GITHUB_SHA=$(git rev-parse HEAD) \
GITHUB_PAGES_URL=http://127.0.0.1:8000 \
uv run hexdoc build --branch main
uv run hexdoc merge

# 启动本地静态服务器预览
python -m http.server 8000 --directory _site/dst/docs
```

Windows PowerShell：

```powershell
cd hexdoc
uv sync --python 3.12
uv run python prepare.py

$env:GITHUB_REPOSITORY = "RBWEI0471/autumn-floods"
$env:GITHUB_SHA = (git rev-parse HEAD)
$env:GITHUB_PAGES_URL = "http://127.0.0.1:8000"
uv run hexdoc build --branch main
uv run hexdoc merge

python -m http.server 8000 --directory _site/dst/docs
```

浏览器打开 `http://127.0.0.1:8000/` 即可查看。

## GitHub Pages 自动部署

仓库已包含 `.github/workflows/hexdoc.yml`。在 GitHub 仓库的 **Settings → Pages → Build and deployment → Source** 中选择 **GitHub Actions** 后，每次推送到 `main` 分支（或手动触发工作流）都会自动构建并发布到 `https://<owner>.github.io/<repo>/`（Fork 仓库同样无需修改任何配置即可直接部署）。
