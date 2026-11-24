# Choosing the interface font

Date: 2026-11-24 · Baseline: SimpleX Chat 7.1.4 · Scope: `apps/multiplatform` (client only)

## 1. Problem statement

The interface font is not a choice: `Typography` (`ui/theme/Type.kt`) hard-codes the bundled `Inter`
family in every Material style, and `SimpleXTheme` hands that object to `MaterialTheme` unconditionally.
Four chat-list previews go further and pass `fontFamily = Inter` inline, so they would ignore any
change made at the theme level. The only text-related preference is `fontScale` (size, not family).

A user who wants a different reading experience — a serif for long text, a monospace for aligned
content, or their own system font instead of the bundled face — has no way to get it, on either
platform.

## 2. Requirements (confirmed with the user)

1. Both Desktop and Android get the setting, at the same place and with the same options.
2. The options are: the bundled `Inter` (default) plus the four system families Compose exposes —
   `SansSerif`, `Serif`, `Monospace`, `Cursive`. No font-file import and no enumeration of installed
   system fonts: the four families are guaranteed to resolve on both platforms, so no option can
   render a missing face.
3. It applies to the whole interface **including chat message text**, so one screen never mixes two
   families.
4. The preference is local to the device and is **not** added to the `AppSettings` export/import
   structure, so the backup format and cross-device compatibility stay unchanged. The default must
   reproduce today's appearance exactly.
5. No Haskell core changes.

## 3. Detailed technical design

### 3.1 Preference

`AppPreferences` (`model/SimpleXAPI.kt`) gets

```kotlin
val interfaceFont: SharedPreference<AppFont> = mkSafeEnumPreference(SHARED_PREFS_INTERFACE_FONT, AppFont.default)
```

using the existing `mkSafeEnumPreference` pattern: a value written by a newer version, or a corrupted
one, falls back to the default instead of throwing, which keeps downgrades and future upgrades safe.

`AppFont` is a plain enum declared next to the other UI enums (`RainbowSpeed`, `TimeFormat`), carrying
its display label the same way (`rainbow_speed_*`): `INTER`, `SANS_SERIF`, `SERIF`, `MONOSPACE`,
`CURSIVE`, with `default = INTER`.

### 3.2 Font family resolution

`AppFont.fontFamily: FontFamily` maps each entry to a Compose family. `INTER` returns the existing
`Inter` expect/actual value, so the default is byte-for-byte the same family as today.

This mapping lives on the enum in `commonMain`; `Inter` itself stays where it is
(`ThemeManager.kt` declares the `expect val`, platform files provide the bundled resources).

### 3.3 Typography

`Type.kt` currently builds a top-level `val Typography`. It becomes

```kotlin
fun typographyFor(font: AppFont): Typography
```

which rebuilds the same eight styles with `font.fontFamily` instead of `Inter`, keeping every
`fontWeight` and `fontSize`. A `@Composable fun appTypography(): Typography` resolves the current
preference and is used by `SimpleXTheme` and `SimpleXThemeOverride` in place of the constant.

Why a function rather than a `staticCompositionLocalOf`: the existing providers in `SimpleXTheme`
already rebuild on preference change (the font scale multiplier does the same), and `AppPreferences`
exposes `.state`, so reading it in the composable body gives recomposition for free.

### 3.4 Inline font family in previews

`ChatPreviewView.kt` (two styles), `ContactConnectionView.kt` and `ContactRequestView.kt` set
`fontFamily = Inter` inside a hand-built `TextStyle`. They are replaced with the resolved family so the
chat list follows the setting like everything else. Their `fontSize`, `color` and `lineHeight` are
left untouched — this is a family change only.

### 3.5 Settings row

`FontScaleSection` (`views/usersettings/Appearance.kt`) already owns the "Font size" section on both
platforms. The family row is added into that same section above the scale control, using the existing
`ExposedDropDownSettingRow` (the same widget as time format and chat layout), with the five options.

Ordering matters: the family row is above the size slider so the two font settings read as one group.

### 3.6 Android native input field

Android's compose field is a platform `EditText` (`platform/PlatformTextField.android.kt`), which sets
`textSize` from the style but never a typeface, so it would keep the default sans face while the rest
of the UI changed. `Typeface` from the resolved family is applied in both the factory and the updater.
Desktop uses `BasicTextField` and inherits the theme style, so it needs no change.

### 3.7 What deliberately does not change

- `EmojiFont` stays as it is: emoji must come from the emoji font regardless of the text family.
- Message **rendering** internals (`INTER_CAP_HEIGHT`, `INTER_LINE_HEIGHT` and the bubble baseline math)
  are not touched. They are layout constants tuned for the bundled face; changing the family only
  changes glyph shapes, and re-tuning bubble metrics for every family is a separate concern. This is
  recorded as a known limitation, not silently ignored.
- Code blocks and monospace spans (`FontFamily.Monospace` in markdown, redeem-code fields) keep their
  explicit monospace, because that is a semantic choice (code), not the interface font.

## 4. Implementation steps

1. Add `AppFont` + `SHARED_PREFS_INTERFACE_FONT` + `interfaceFont` in `model/SimpleXAPI.kt`.
2. Replace the `Typography` constant with `typographyFor()` / `appTypography()` in `ui/theme/Type.kt`.
3. Use `appTypography()` in `SimpleXTheme` / `SimpleXThemeOverride` (`ui/theme/Theme.kt`).
4. Replace the four inline `fontFamily = Inter` occurrences in the chat list previews.
5. Add the dropdown row in `FontScaleSection` (`views/usersettings/Appearance.kt`).
6. Apply the typeface in `platform/PlatformTextField.android.kt`.
7. Strings: `interface_font`, plus one label per option (`interface_font_inter`, `..._sans_serif`,
   `..._serif`, `..._monospace`, `..._cursive`), and a footer explaining the default — base + zh-rCN.
8. Tests: label/default mapping for `AppFont`, fallback of an unknown stored value, and that
   `typographyFor` keeps sizes/weights while switching family.
9. Docs: `spec/services/theme.md` (typography section), `spec/state.md` (preference row),
   `product/views/settings.md` (Appearance table), `product/rules.md` (new rule),
   `product/concepts.md` (new PC), `spec/impact.md`, `product/README.md`.
10. `TODO.md` entry with the Chinese "已实现" notes, then the patch in `diff/`.

## 5. Adversarial self-review

- *Does the default really look identical?* `INTER` maps to the same `Inter` value the styles use today,
  and `typographyFor` copies the same weights/sizes, so yes.
- *Can a bad stored value crash startup?* No: `mkSafeEnumPreference` catches `IllegalArgumentException`
  and returns the default.
- *Does the font survive a device migration?* No, by design — it is excluded from `AppSettings`. This
  matches how `fontScale`, `densityScale` and the theme overrides are already treated, and the
  preference is device-local like them.
- *Could a family be missing on a platform?* The four system families are Compose's generic aliases and
  always resolve to something; that is precisely why font-file import was declined.
- *Do bubble metrics break with a wider face?* The baseline constants are tuned for `Inter`. With a
  wider family, text can wrap differently, but the layout code measures real text and does not assume
  glyph widths; only the first-baseline padding uses the cap-height constant. This is a cosmetic
  approximation, documented as a limitation rather than hidden.
- *Both theme override paths covered?* `SimpleXThemeOverride` also passes typography, otherwise chat
  screens (which use it) would silently revert to `Inter` — the same class of bug the rainbow mode
  section already calls out. Both are updated.