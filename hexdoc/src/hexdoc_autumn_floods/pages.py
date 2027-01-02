"""Patchouli page types for the Autumn Floods (秋水) modpack book.

Autumn Floods defines its book under the external ``patchouli:autumn_floods``
namespace, so Hex Casting's template page types appear as ``patchouli:pattern``,
``patchouli:manual_pattern``, etc. instead of ``hexcasting:*``. We register
those aliases here, collapse Hexal's 1023 ``patchouli:everbook_entry`` slots,
and provide a native model for the custom ``patchouli:anvil`` template.
"""

from __future__ import annotations

from typing import Any

from hexdoc.minecraft.assets import ItemWithTexture
from hexdoc.minecraft.i18n import LocalizedStr
from hexdoc.patchouli.page import EmptyPage, PageWithText
from hexdoc_hexcasting.book.page.abstract_pages import PageWithOpPattern
from hexdoc_hexcasting.book.page.pages import (
    BrainsweepPage,
    CraftingMultiPage,
    ManualOpPatternPage,
    ManualPatternNosigPage,
    ManualRawPatternPage,
)
from hexdoc_hexcasting.metadata import HexContext
from hexdoc_hexcasting.utils.pattern import PatternInfo
from pydantic import Field, ValidationInfo, field_validator, model_validator


class PatchouliLookupPatternPage(
    PageWithOpPattern,
    type="patchouli:pattern",
    template_type="hexcasting:pattern",
):
    """Like ``hexcasting:pattern``, but allows distinct anchors for polymorphic ops."""

    @property
    def patterns(self) -> list[PatternInfo]:
        return self._patterns

    @model_validator(mode="after")
    def _post_root_lookup(self, info: ValidationInfo):
        hex_ctx = HexContext.of(info)
        pattern = hex_ctx.patterns.get(self.op_id)
        if pattern is None:
            raise ValueError(
                f"Unknown pattern ID (check pattern stubs/plugins): {self.op_id}"
            )
        self._patterns = [pattern]
        return self


class PatchouliManualOpPatternPage(
    ManualOpPatternPage,
    type="patchouli:manual_pattern",
    template_type="hexcasting:manual_pattern",
):
    @field_validator("patterns", mode="before")
    @classmethod
    def _ensure_list(cls, value: Any) -> Any:
        if isinstance(value, dict):
            return [value]
        return value


class PatchouliManualRawPatternPage(
    ManualRawPatternPage,
    type="patchouli:manual_pattern",
    template_type="hexcasting:manual_pattern",
):
    @field_validator("patterns", mode="before")
    @classmethod
    def _ensure_list(cls, value: Any) -> Any:
        if isinstance(value, dict):
            return [value]
        return value


class PatchouliManualPatternNosigPage(
    ManualPatternNosigPage,
    type="patchouli:manual_pattern_nosig",
    template_type="hexcasting:manual_pattern",
):
    @field_validator("patterns", mode="before")
    @classmethod
    def _ensure_list(cls, value: Any) -> Any:
        if isinstance(value, dict):
            return [value]
        return value


class PatchouliCraftingMultiPage(
    CraftingMultiPage,
    type="patchouli:crafting_multi",
    template_type="hexcasting:crafting_multi",
):
    pass


class PatchouliBrainsweepPage(
    BrainsweepPage,
    type="patchouli:brainsweep",
    template_type="hexcasting:brainsweep",
):
    pass


class PatchouliEverbookEntryPage(
    EmptyPage,
    type="patchouli:everbook_entry",
):
    """Collapse Hexal runtime everbook slots in the static web book."""


class PatchouliAnvilPage(
    PageWithText,
    type="patchouli:anvil",
):
    """Custom anvil combining recipe page (templates/anvil.json)."""

    header: LocalizedStr | None = None
    input: ItemWithTexture
    addition: ItemWithTexture
    result: ItemWithTexture
    anvil: ItemWithTexture = Field(default="minecraft:anvil")  # type: ignore[assignment]

    @property
    def title(self) -> LocalizedStr | None:
        return self.header
