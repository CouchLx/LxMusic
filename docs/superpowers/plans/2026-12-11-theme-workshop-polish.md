# Theme Workshop and Appearance Polish Implementation Plan

> **For agentic workers:** Implement inline with review checkpoints; preserve the pre-fix backup.

**Goal:** Make theme-pack state reliable, repair color picker dragging, add higher-control palette presets, and clarify the workshop preview without changing the existing native/modern visual contracts beyond explicitly requested fixes.

**Architecture:** Keep `SettingsRepository` as the single source for pack and dynamic-color state. Make pack application use one path for select/import/JSON/studio save. Preserve existing pack IDs while editing and generate collision-safe IDs for new packs. Keep native tuning global and visibly separate from pack draft values.

**Tech Stack:** Kotlin, Jetpack Compose Material3, Android SharedPreferences, existing Lx palette/ThemePackStore.

---

### Task 1: Repair state synchronization and pack identity

**Files:**
- Modify `app/src/main/java/com/example/lxmusic/MainActivity.kt`
- Modify `app/src/main/java/com/example/lxmusic/ui/pages/SettingsPage.kt`
- Modify `app/src/main/java/com/example/lxmusic/ui/settings/ThemePackSection.kt`
- Modify `app/src/main/java/com/example/lxmusic/ui/settings/ThemePackStudio.kt`

- [ ] Make the theme root read `settingsRepository.dynamicColor` or synchronize the local snapshot with a keyed `LaunchedEffect`.
- [ ] Key `effectiveSeedHex` on `themePackId`, `themeSeedColor`, and `ThemePackStore.revision`.
- [ ] Centralize select/import/JSON/studio save through `applyPack(pack)` so `themePackId`, dynamic color, and `PackSkin` are applied consistently.
- [ ] Add an edit mode ID parameter to `ThemePackStudio`; preserve `initial.id` when editing user packs.
- [ ] Generate a collision-safe ID for new packs instead of turning every Chinese name into `studio-theme`.
- [ ] Add overwrite/duplicate protection before installing a pack with an existing user ID.

### Task 2: Fix palette interaction and expand color choices

**Files:**
- Modify `app/src/main/java/com/example/lxmusic/ui/settings/ModernAppearance.kt`
- Modify `app/src/main/java/com/example/lxmusic/ui/settings/ThemePackStudio.kt`
- Modify `app/src/main/java/com/example/lxmusic/ui/design/LxPalette.kt` only if a conversion helper is needed

- [ ] Move hue gesture handling to a 48dp touch container while keeping the visual track at 12dp.
- [ ] Map finger x to the same usable range used by the thumb (`(x - thumb/2) / usable`).
- [ ] Show the current hex/hue/chroma value beside the custom picker.
- [ ] Add more curated OKLCH presets and chroma/lightness options while keeping contrast-safe defaults.
- [ ] Keep preset selection, custom hue, chroma, and lightness interactions mutually clear.

### Task 3: Make workshop preview honest and understandable

**Files:**
- Modify `app/src/main/java/com/example/lxmusic/ui/settings/ThemePackStudio.kt`

- [ ] Add explicit preview skin state and render distinct native vs modern chrome.
- [ ] Add preview target labels for list, player, home, and mine; if a target is only schematic, label it as such.
- [ ] Make material visibly affect surface, border, shadow, and bottom/player chrome in the preview.
- [ ] Make rounded/vinyl/default cover styles and all tag styles visually distinct.
- [ ] Add impact helper text under material, shape, component, and native tuning sections.
- [ ] Keep native tuning visibly marked as global/immediate and not part of exported pack draft.

### Task 4: Validate and install

**Files:**
- No source changes unless compilation exposes a direct issue.

- [ ] Run `:app:compileDebugKotlin --offline --console=plain`.
- [ ] Build `:app:assembleDebug --offline --console=plain`.
- [ ] Install the resulting debug APK on `emulator-5554`.
- [ ] Launch the app and leave the emulator open on the workshop/appearance screen for user review.
- [ ] Do not make additional visual changes after installation without user feedback; retain the backup for rollback.

---

## Verification evidence

- Build output must contain `BUILD SUCCESSFUL`.
- APK install must report `Success`.
- Emulator must show the updated app after launch.
- User will perform final visual acceptance and request further changes or rollback if needed.

## Scope exclusions

- No creative-workshop backend/catalog implementation in this pass.
- No broad redesign of the native theme.
- No automatic deletion of existing duplicate user packs.
- No source rollback unless the user requests it.
"}                                                    -cmpr