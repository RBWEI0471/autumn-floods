"""Assemble Autumn Floods modpack resources into a hexdoc-ready staging directory.

Reads directly from the repository without modifying any modpack files:
  - ``patchouli_books/autumn_floods/`` -> ``assets/patchouli/patchouli_books/autumn_floods/``
  - ``kubejs/assets/``, ``resourcepacks/autumn floods/assets/``, ``秋水核心/.../assets/``
  - ``kubejs/data/`` + KubeJS dynamic recipes extracted from ``kubejs/server_scripts/recipe/recipe.js``
  - ``homo:*`` patterns extracted from ``name.js``, ``ProbeAction.java``, ``ReflectAction.java``
  - Pattern signature rewrites & per-world tag overrides from ``rewrite.js`` and ``tags.js``
"""

from __future__ import annotations

import json
import re
import shutil
import subprocess
import urllib.request
import zipfile
from pathlib import Path

HEXDOC_DIR = Path(__file__).resolve().parent
REPO_ROOT = HEXDOC_DIR.parent
OUT_DIR = HEXDOC_DIR / ".generated"
CACHE_DIR = HEXDOC_DIR / ".cache"

BOOK_SRC = REPO_ROOT / "patchouli_books" / "autumn_floods"
BOOK_DATA_DST = OUT_DIR / "data" / "patchouli" / "patchouli_books" / "autumn_floods"
BOOK_ASSETS_DST = OUT_DIR / "assets" / "patchouli" / "patchouli_books" / "autumn_floods"


def copy_tree_merge(src: Path, dst: Path) -> None:
    """Copy directory tree, merging JSON lang files instead of clobbering."""
    if not src.is_dir():
        return
    for path in sorted(src.rglob("*")):
        rel = path.relative_to(src)
        target = dst / rel
        if path.is_dir():
            target.mkdir(parents=True, exist_ok=True)
            continue
        target.parent.mkdir(parents=True, exist_ok=True)
        if "lang" in rel.parts and path.suffix == ".json":
            # Autumn Floods is a Chinese-only book; skip partial en_us.json files
            # so hexdoc does not emit a half-translated en_us language variant.
            if path.stem != "zh_cn":
                continue
            if target.exists():
                existing = json.loads(target.read_text(encoding="utf-8"))
                incoming = json.loads(path.read_text(encoding="utf-8"))
                existing.update(incoming)
                target.write_text(
                    json.dumps(existing, ensure_ascii=False, indent=2),
                    encoding="utf-8",
                )
            else:
                shutil.copy2(path, target)
        else:
            shutil.copy2(path, target)


def stage_book() -> None:
    BOOK_DATA_DST.mkdir(parents=True, exist_ok=True)
    BOOK_ASSETS_DST.mkdir(parents=True, exist_ok=True)
    # Copy book.json into data/ (with use_resource_pack=true so hexdoc loads pages from assets/)
    book_json = json.loads((BOOK_SRC / "book.json").read_text(encoding="utf-8"))
    book_json["use_resource_pack"] = True
    (BOOK_DATA_DST / "book.json").write_text(
        json.dumps(book_json, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )

    # Autumn Floods puts Chinese prose under en_us/; map to zh_cn/ so hexdoc
    # uses zh_cn lang files seamlessly while keeping all text Chinese.
    en_us_src = BOOK_SRC / "en_us"
    zh_cn_dst = BOOK_ASSETS_DST / "zh_cn"
    shutil.copytree(en_us_src, zh_cn_dst)

    # AddonEntries.java hides the empty `addons` category when no extra third-party
    # addons are installed. Drop it so the TOC has no empty chapter.
    empty_addons = zh_cn_dst / "categories" / "addons.json"
    if empty_addons.is_file():
        empty_addons.unlink()

    # Normalize entries in the staged copy only:
    # 1. Strip custom Autumn Floods metadata keys (e.g. `autumnfloods:reveal`)
    # 2. Drop runtime-only `patchouli:everbook_entry` placeholder slots (1023 in everbook.json)
    # 3. Strip blockstate brackets (`[axis=z]`, `[face=floor]`) from multiblock mappings
    for entry_path in (zh_cn_dst / "entries").rglob("*.json"):
        data = json.loads(entry_path.read_text(encoding="utf-8"))
        changed = False
        for key in [k for k in data if k.startswith("autumnfloods:")]:
            del data[key]
            changed = True
        pages = data.get("pages")
        if isinstance(pages, list):
            filtered = [
                pg
                for pg in pages
                if not (isinstance(pg, dict) and pg.get("type") == "patchouli:everbook_entry")
            ]
            if len(filtered) != len(pages):
                data["pages"] = filtered
                changed = True
            for page in filtered:
                if not isinstance(page, dict):
                    continue
                mb = page.get("multiblock")
                if isinstance(mb, dict) and isinstance(mb.get("mapping"), dict):
                    for k, v in list(mb["mapping"].items()):
                        if isinstance(v, str) and "[" in v:
                            mb["mapping"][k] = re.sub(r"\[[^\]]*\]", "", v)
                            changed = True
        if changed:
            entry_path.write_text(
                json.dumps(data, ensure_ascii=False, indent=2),
                encoding="utf-8",
            )


def stage_assets_and_data() -> None:
    assets_dst = OUT_DIR / "assets"
    data_dst = OUT_DIR / "data"

    # Merge order: lowest -> highest priority matching Minecraft + KubeJS pack order:
    # 1. resourcepacks/autumn floods (base zh_cn overrides for 3rd-party addons)
    # 2. 秋水核心 (core mod resources)
    # 3. kubejs/assets (highest priority custom items/blocks/lang overrides)
    copy_tree_merge(REPO_ROOT / "resourcepacks" / "autumn floods" / "assets", assets_dst)
    # Resourcepack's vanilla 3D item_frame model references minecraft:block/template_item_frame,
    # which is not bundled in hexdoc-minecraft (pre-rendered vanilla icons are used instead).
    rp_item_frame_model = assets_dst / "minecraft" / "models" / "item" / "item_frame.json"
    if rp_item_frame_model.is_file():
        rp_item_frame_model.unlink()
    copy_tree_merge(REPO_ROOT / "秋水核心" / "src" / "main" / "resources" / "assets", assets_dst)
    copy_tree_merge(REPO_ROOT / "kubejs" / "assets", assets_dst)
    copy_tree_merge(REPO_ROOT / "kubejs" / "data", data_dst)

    # hexdoc looks up book title/description in the modid's lang file
    site_lang = assets_dst / "autumn_floods" / "lang" / "zh_cn.json"
    site_lang.parent.mkdir(parents=True, exist_ok=True)
    site_lang_data = {
        "hexdoc.autumn_floods.title": "秋水（Autumn Floods）",
        "hexdoc.autumn_floods.description": "以咒法学（Hex Casting）为核心的 Minecraft 1.20.1 整合包《秋水》在线手册。",
        # Friendly Chinese alt-texts for category/entry icons missing in default zh_cn
        "item.hexcasting.cad/3_focus_empty": "核心",
        "item.minecraft.music_disc_relic": "音乐唱片（Relic）",
    }
    site_lang.write_text(
        json.dumps(site_lang_data, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )

    # Extract scholar:textures/item/white_writable_book.png from manifest.json if available
    ensure_scholar_icon(assets_dst)


def ensure_scholar_icon(assets_dst: Path) -> None:
    """Fetch the single Scholar texture used as the Great Spells category icon."""
    icon_rel = Path("scholar/textures/item/white_writable_book.png")
    target = assets_dst / icon_rel
    if target.is_file():
        return

    cached_icon = CACHE_DIR / icon_rel
    if not cached_icon.is_file():
        manifest = json.loads((REPO_ROOT / "manifest.json").read_text(encoding="utf-8"))
        scholar_url = next(
            (
                f["url"]
                for f in manifest.get("files", [])
                if "scholar-" in f.get("fileName", "").lower()
            ),
            None,
        )
        if scholar_url:
            try:
                CACHE_DIR.mkdir(parents=True, exist_ok=True)
                jar_path = CACHE_DIR / "scholar.jar"
                if not jar_path.is_file():
                    req = urllib.request.Request(
                        scholar_url, headers={"User-Agent": "hexdoc-autumn-floods"}
                    )
                    with urllib.request.urlopen(req, timeout=20) as resp:
                        jar_path.write_bytes(resp.read())
                with zipfile.ZipFile(jar_path) as zf:
                    data = zf.read(f"assets/{icon_rel.as_posix()}")
                    cached_icon.parent.mkdir(parents=True, exist_ok=True)
                    cached_icon.write_bytes(data)
            except Exception as exc:
                print(f"[prepare] Warning: could not fetch scholar icon ({exc})")

    if cached_icon.is_file():
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(cached_icon, target)


def extract_homo_patterns() -> None:
    """Extract all homo:* patterns from KubeJS name.js and 秋水核心 Java sources."""
    patterns: list[dict[str, str]] = []

    name_js = (REPO_ROOT / "kubejs" / "startup_scripts" / "pattern" / "name.js").read_text(
        encoding="utf-8"
    )
    for seq, direction, pid in re.findall(
        r"registerPatternWrap\s*\(\s*['\"]([^'\"]+)['\"]\s*,\s*HexDir\.(\w+)\s*,\s*['\"]([^'\"]+)['\"]\s*\)",
        name_js,
    ):
        patterns.append(
            {
                "id": f"homo:{pid}",
                "startdir": direction,
                "signature": seq,
            }
        )

    # ProbeAction.java & ReflectAction.java in 秋水核心
    java_dir = REPO_ROOT / "秋水核心" / "src" / "main" / "java" / "com" / "yhy" / "autumnfloods" / "hex"
    for java_file, pid in [("ProbeAction.java", "probe"), ("ReflectAction.java", "reflect")]:
        src = (java_dir / java_file).read_text(encoding="utf-8")
        m = re.search(
            r"HexPattern\.fromAngles\s*\(\s*\"([^\"]+)\"\s*,\s*HexDir\.(\w+)\s*\)",
            src,
        )
        if not m:
            raise RuntimeError(f"Could not find HexPattern.fromAngles in {java_file}")
        patterns.append(
            {
                "id": f"homo:{pid}",
                "startdir": m.group(2),
                "signature": m.group(1),
            }
        )

    out_path = OUT_DIR / "patterns-homo.json"
    out_path.write_text(
        json.dumps(patterns, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    print(f"[prepare] Extracted {len(patterns)} homo:* patterns")


def extract_pattern_overrides() -> None:
    """Extract rewrite.js signature rewrites and tags.js per_world_pattern changes."""
    rewrite_js = (
        REPO_ROOT / "kubejs" / "startup_scripts" / "pattern" / "rewrite.js"
    ).read_text(encoding="utf-8")

    # Strip single-line comments before matching
    rewrite_no_comments = re.sub(r"//.*", "", rewrite_js)
    rewrites = []
    for op_id, seq, direction in re.findall(
        r"rewritePattern\s*\(\s*['\"]([^'\"]+)['\"]\s*,\s*['\"]([^'\"]+)['\"]\s*(?:,\s*['\"](\w+)['\"])?\s*\)",
        rewrite_no_comments,
    ):
        rewrites.append(
            {
                "id": op_id,
                "signature": seq,
                "startdir": (direction or "EAST").upper(),
            }
        )

    tags_js = (REPO_ROOT / "kubejs" / "server_scripts" / "pattern" / "tags.js").read_text(
        encoding="utf-8"
    )

    def extract_js_array(var_name: str) -> list[str]:
        m = re.search(rf"let\s+{var_name}\s*=\s*\[(.*?)\]", tags_js, re.S)
        if not m:
            return []
        return re.findall(r"['\"]([^'\"]+)['\"]", m.group(1))

    remove_per_world = extract_js_array("removeList")
    add_per_world = extract_js_array("enlightenList")

    out_path = OUT_DIR / "patterns-overrides.json"
    out_path.write_text(
        json.dumps(
            {
                "rewrites": rewrites,
                "remove_per_world": remove_per_world,
                "add_per_world": add_per_world,
            },
            ensure_ascii=False,
            indent=2,
        ),
        encoding="utf-8",
    )
    print(
        f"[prepare] Extracted {len(rewrites)} pattern rewrites, "
        f"{len(remove_per_world)} per_world removals, {len(add_per_world)} additions"
    )


def extract_kubejs_recipes() -> None:
    """Evaluate kubejs/server_scripts/recipe/recipe.js in a minimal Node VM sandbox."""
    recipe_js = REPO_ROOT / "kubejs" / "server_scripts" / "recipe" / "recipe.js"
    node_script = r"""
const fs = require("fs");
const vm = require("vm");

function parseItem(x) {
    if (typeof x === "string") {
        const m = x.match(/^(\d+)x\s+(.+)$/);
        if (m) return { item: m[2].trim(), count: parseInt(m[1], 10) };
        return { item: x.trim(), count: 1 };
    }
    if (x && x._item) return { item: x._item, count: x._count || 1 };
    return { item: String(x), count: 1 };
}
function parseIngredient(x) {
    if (typeof x === "string") {
        if (x.startsWith("#")) return { tag: x.slice(1) };
        return { item: x };
    }
    if (Array.isArray(x)) return x.map(parseIngredient);
    if (x && x._item) return { item: x._item };
    return { item: String(x) };
}
function kjsId(itemId) {
    const s = itemId.startsWith("minecraft:") ? itemId.slice(10) : itemId;
    return s.replace(/[:/]/g, "_");
}
function makeBuilder(record) {
    const b = {
        modifyResult() { record._dynamic = true; return b; },
        keepIngredient() { return b; },
        id(customId) { record._customId = customId; return b; },
    };
    return b;
}

const handlers = [];
const sandbox = {
    global: {},
    Java: { loadClass: () => function() {} },
    ServerEvents: { recipes: fn => handlers.push(fn) },
    PlayerEvents: { loggedIn() {} },
    Item: {
        of(id, countOrNbt) {
            const count = typeof countOrNbt === "number" ? countOrNbt : 1;
            const obj = { _item: id, _count: count, enchant() { return obj; }, withNBT() { return obj; } };
            return obj;
        },
    },
    Ingredient: { of: x => x },
};

vm.runInNewContext(fs.readFileSync(process.argv[1], "utf8"), sandbox);

const out = [];
const event = {
    shaped(output, pattern, key) {
        const res = parseItem(output);
        const mappedKey = {};
        for (const [k, v] of Object.entries(key)) mappedKey[k] = parseIngredient(v);
        const rec = {
            type: "minecraft:crafting_shaped",
            pattern,
            key: mappedKey,
            result: res.count > 1 ? { item: res.item, count: res.count } : { item: res.item },
        };
        const entry = { rec, id: kjsId(res.item), _dynamic: false };
        out.push(entry);
        return makeBuilder(entry);
    },
    shapeless(output, ingredients) {
        const res = parseItem(output);
        const rec = {
            type: "minecraft:crafting_shapeless",
            ingredients: ingredients.map(parseIngredient),
            result: res.count > 1 ? { item: res.item, count: res.count } : { item: res.item },
        };
        const entry = { rec, id: kjsId(res.item), _dynamic: false };
        out.push(entry);
        return makeBuilder(entry);
    },
    stonecutting() { return makeBuilder({}); },
    smelting() { return makeBuilder({}); },
    blasting() { return makeBuilder({}); },
    remove() {},
};

for (const fn of handlers) fn(event);

const recipes = {};
for (const e of out) {
    if (e._dynamic) continue;
    recipes[e.id] = e.rec;
}
process.stdout.write(JSON.stringify(recipes));
"""
    proc = subprocess.run(
        ["node", "-e", node_script, str(recipe_js)],
        check=True,
        capture_output=True,
        text=True,
        encoding="utf-8",
    )
    recipes: dict[str, dict] = json.loads(proc.stdout)
    recipes_dir = OUT_DIR / "data" / "minecraft" / "recipes" / "kjs"
    recipes_dir.mkdir(parents=True, exist_ok=True)
    for rid, rec in recipes.items():
        (recipes_dir / f"{rid}.json").write_text(
            json.dumps(rec, ensure_ascii=False, indent=2),
            encoding="utf-8",
        )
    print(f"[prepare] Extracted {len(recipes)} KubeJS crafting recipes")


def main() -> None:
    if OUT_DIR.exists():
        shutil.rmtree(OUT_DIR)
    OUT_DIR.mkdir(parents=True, exist_ok=True)

    stage_book()
    stage_assets_and_data()
    extract_homo_patterns()
    extract_pattern_overrides()
    extract_kubejs_recipes()
    print(f"[prepare] Staging complete: {OUT_DIR}")


if __name__ == "__main__":
    main()
