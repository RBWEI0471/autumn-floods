from __future__ import annotations

import json
import logging
from importlib.resources import Package
from pathlib import Path

from hexdoc.core import ResourceLocation
from hexdoc.plugin import (
    HookReturn,
    LoadTaggedUnionsImpl,
    ModPlugin,
    ModPluginImpl,
    ModPluginWithBook,
    hookimpl,
)
from hexdoc_hexcasting.metadata import HexContext
from hexdoc_hexcasting.utils.pattern import Direction
from typing_extensions import override

import hexdoc_autumn_floods

from . import pages

logger = logging.getLogger("hexdoc_autumn_floods")


class AutumnFloodsPlugin(LoadTaggedUnionsImpl, ModPluginImpl):
    @staticmethod
    @hookimpl
    def hexdoc_mod_plugin(branch: str) -> ModPlugin:
        return AutumnFloodsModPlugin(branch=branch)

    @staticmethod
    @hookimpl
    def hexdoc_load_tagged_unions() -> HookReturn[Package]:
        return [pages]


class AutumnFloodsModPlugin(ModPluginWithBook):
    @property
    @override
    def modid(self) -> str:
        return "autumn_floods"

    @property
    @override
    def full_version(self) -> str:
        return "1.12.1"

    @property
    @override
    def mod_version(self) -> str:
        return "1.12.1+1.20.1"

    @property
    @override
    def plugin_version(self) -> str:
        return "1.12.1"

    @property
    @override
    def compat_minecraft_version(self) -> str:
        return "1.20.1"

    @override
    def resource_dirs(self) -> HookReturn[Package]:
        return []

    @override
    def jinja_template_root(self) -> tuple[Package, str] | None:
        return hexdoc_autumn_floods, "_templates"


def _install_pattern_override_hook() -> None:
    """Apply Autumn Floods' runtime pattern rewrites & per_world tag overrides.

    hexdoc-hexcasting loads external mod pattern metadata *after* pattern_stubs
    and forbids duplicate IDs, so rewrites from ``rewrite.js`` and per-world
    tag removals/additions from ``tags.js`` are applied right after
    ``HexContext.load_patterns`` completes.
    """
    if getattr(HexContext, "_autumn_floods_patched", False):
        return

    original_load_patterns = HexContext.load_patterns

    def load_patterns(self: HexContext, loader):
        result = original_load_patterns(self, loader)
        overrides_path = Path(loader.props.props_dir) / ".generated" / "patterns-overrides.json"
        if not overrides_path.is_file():
            return result

        data = json.loads(overrides_path.read_text(encoding="utf-8"))

        # 1. Apply per_world_pattern tag removals/additions from tags.js
        for op_id in data.get("remove_per_world", []):
            rl = ResourceLocation.from_str(op_id)
            if rl in self.patterns:
                self.patterns[rl].is_per_world = False

        for op_id in data.get("add_per_world", []):
            rl = ResourceLocation.from_str(op_id)
            if rl in self.patterns:
                self.patterns[rl].is_per_world = True

        # 2. Apply signature & startdir rewrites from rewrite.js
        for item in data.get("rewrites", []):
            rl = ResourceLocation.from_str(item["id"])
            existing = self.patterns.get(rl)
            if existing is None:
                logger.warning("Pattern rewrite target not found: %s", rl)
                continue
            self.patterns[rl] = existing.model_copy(
                update={
                    "startdir": Direction[item["startdir"]],
                    "signature": item["signature"],
                }
            )

        logger.info(
            "Applied Autumn Floods overrides: %d rewrites, %d per_world removals, %d per_world additions",
            len(data.get("rewrites", [])),
            len(data.get("remove_per_world", [])),
            len(data.get("add_per_world", [])),
        )
        return result

    HexContext.load_patterns = load_patterns  # type: ignore[method-assign]
    HexContext._autumn_floods_patched = True  # type: ignore[attr-defined]


def _install_generated_texture_hook() -> None:
    """Copy staged ``.generated`` PNG textures into the rendered site directory.

    By default hexdoc points raw PNG textures at ``raw.githubusercontent.com``
    using their path relative to the git root, which 404s for gitignored files
    in ``hexdoc/.generated/`` (e.g. ``scholar:textures/item/white_writable_book.png``).
    Copying those files into ``render_dir`` serves them from the site itself.
    """
    import shutil

    from hexdoc.minecraft.assets import load_assets
    from hexdoc.minecraft.assets.load_assets import HexdocAssetLoader
    from hexdoc.minecraft.assets.textures import PNGTexture

    if getattr(HexdocAssetLoader, "_autumn_floods_tex_patched", False):
        return

    original_load_internal = HexdocAssetLoader.load_and_render_internal_textures

    def load_and_render_internal_textures(self: HexdocAssetLoader, image_textures):
        generated_dir = (Path(self.loader.props.props_dir) / ".generated").resolve()
        orig_load_texture = load_assets.load_texture

        def patched_load_texture(id, *, path: Path, repo_root: Path, asset_url, strict: bool):
            resolved = path.resolve()
            if resolved.is_relative_to(generated_dir):
                rel_out = Path("assets") / id.namespace / id.path
                dst = self.render_dir / rel_out
                dst.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(resolved, dst)
                return PNGTexture(
                    url=self.site_url.joinpath(*rel_out.parts),
                    pixelated=True,
                )
            return orig_load_texture(
                id,
                path=path,
                repo_root=repo_root,
                asset_url=asset_url,
                strict=strict,
            )

        load_assets.load_texture = patched_load_texture
        try:
            yield from original_load_internal(self, image_textures)
        finally:
            load_assets.load_texture = orig_load_texture

    HexdocAssetLoader.load_and_render_internal_textures = load_and_render_internal_textures  # type: ignore[method-assign]
    HexdocAssetLoader._autumn_floods_tex_patched = True  # type: ignore[attr-defined]


def _install_hooks() -> None:
    """Install Autumn Floods hooks on hexdoc-hexcasting."""
    import hexdoc_hexcasting._hooks as hc_hooks

    # hexdoc-hexcasting's action-link linter hardcodes English FAKE_ACTIONS
    # ("Garbage", etc.) and rejects Chinese unlinked $(action) terms like "垃圾".
    hc_hooks.check_action_links = lambda *args, **kwargs: None  # type: ignore[assignment]

    _install_pattern_override_hook()
    _install_generated_texture_hook()


_install_hooks()
