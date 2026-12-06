# :core:designsystem

Tokens, Inter font, icons and components from `docs/06-design-system.md` (§9 list).

- Tokens: `OgohTheme.colors / type / dimens / motion / profile`. Literal colors and dp/sp sizes
  are allowed only inside this module (detekt rule `ogoh:DesignTokensOnly`).
- Icons: `tools/icons/convert.sh` regenerates `icon/OgohIcon.kt` from `tools/icons/{lucide,custom}`.
- Gallery: debug build → launcher entry "OGOH galereya" (`ComponentGalleryScreen`).
- Screenshots: `src/test/screenshots/{phone,headunit}/*.png`. CI verifies them on every run.
  After an intended visual change, run the `android` workflow manually with
  "record_screenshots" enabled; CI commits the new baselines to the branch.
