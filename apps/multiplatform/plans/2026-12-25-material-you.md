# Material You dynamic colors

## Goal

Add a Material You switch to Appearance settings. When turned on (Android 12+), the app uses the
wallpaper-derived system palette for every color instead of the selected theme, custom colors and
wallpapers.

## Decisions taken with the user

- **Material You fully takes over all colors.** While enabled, the saved theme colors, per-user and
  per-chat overrides and wallpaper preset colors are ignored; the light/dark mode still follows the
  current theme setting. Turning the switch off restores them (nothing is deleted).
- **Switch only on Android 12+.** Desktop and older Android devices do not show it.
- The preference is local to the device (like rainbow mode) and is not exported in `AppSettings`.

## Implementation

1. `common/.../ui/theme/MaterialYou.kt` — `MaterialYouTonalPalette` (tone -> color maps for the five
   system tonal palettes), `MaterialYouColors(colors, appColors)`, the pure `materialYouColors(palette,
   dark)` mapper implementing the Material 3 dynamic scheme role mapping (missing tones derived by
   CieLab luminance), and the `expect` platform contract.
   - `MaterialYou.android.kt` reads `android.R.color.system_accent1/2/3_*` and
     `system_neutral1/2_*` (API 31+), guarded by `Build.VERSION.SDK_INT >= S`; returns null on error.
   - `MaterialYou.desktop.kt` reports unsupported.
2. `model/SimpleXAPI.kt` — `AppPreferences.materialYou` (`"MaterialYou"`, default false), kept out of
   `AppSettings`.
3. `ui/theme/ThemeManager.kt` — `currentColors()` returns an `ActiveTheme` built from
   `systemMaterialYouColors(dark)` before the normal cascade when the switch is on and colors are
   available: base is `LIGHT`/`DARK` (chosen from the current theme/system mode), `AppWallpaper()` is
   empty (wallpaper color/image overrides ignored while on).
4. `ui/theme/Theme.kt` — light theme cards use the dynamic `surface` instead of hard-coded white while
   Material You is active.
5. `views/usersettings/Appearance.kt` — `MaterialYouSection()` inside `ThemesSection` (only rendered
   when `materialYouSupported`): section title "Material You", "Use wallpaper colors" switch bound to
   `appPrefs.materialYou`, footer explaining ignored custom colors; toggling calls
   `ThemeManager.applyTheme(...)` so `CurrentColors` and the system bars update immediately.
6. Strings `appearance_material_you`, `material_you_use_wallpaper_colors`, `material_you_footer` in
   base and zh-rCN. Test: `MaterialYouTest`.

## Test plan

- `MaterialYouTest`: light/dark primary and sent-bubble tones; surfaces come from `neutral2`; quotes
  are derived from the bubbles but distinct.
- `./gradlew :common:desktopTest` (desktop tests), `:common:compileKotlinDesktop`,
  `:common:compileDebugKotlinAndroid`, `:android:compileFossDebugKotlin`.

## Limits

- Material You requires Android 12+ (API 31); the palette is read from the system tonal resources and
  follows the device wallpaper when the app (re)applies the theme.
- Rainbow mode still applies its display-only hue rotation on top of the dynamic colors.
- `AppSettings` import/export and the core are unchanged.

## Affected documentation

- `spec/services/theme.md` (Material You section and source rows), `spec/state.md` (`materialYou`),
  `spec/architecture.md` if needed, `spec/impact.md` (PC53 and new rows),
  `product/concepts.md` (PC53), `product/rules.md` (RULE-37),
  `product/views/settings.md` (Appearance table), `product/README.md` (Customization row), `TODO.md`.
