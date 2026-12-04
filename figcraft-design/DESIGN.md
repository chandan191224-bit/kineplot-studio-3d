# KinePlot — 2D & 3D Board Studio Design System

## Brand & Visual Philosophy
**KinePlot** is a professional mobile-first 2D & 3D documentary, investigation, and explainer board motion studio for Android. Its aesthetic is **Quiet Luxury Editorial Obsidian**: razor-sharp high-contrast dark surfaces (`#07080B` to `#1C212C`), ultra-subtle translucent hairlines (`rgba(255,255,255,0.08)`), tactile pill switches, non-occluding split-deck editing panels, and calibrated semantic accents (Editorial Crimson `#E5383B` for primary CTAs & playhead, Studio Cyan `#4CC2FF` for active controls/keyframes/sliders, Cinema Amber `#E9A84C` for 3D mode & grouping, Emerald `#22C55E` for voiceover/optimization, and Violet `#A855F7` for music tracks).

---

## Color Palette & Theme Tokens

### Quiet Luxury Editorial Dark (Default)
| Token | Hex / Value | Usage |
|---|---|---|
| `--bg` / `--bg-0` | `#090A0D` / `#07080B` | Root canvas, topbar, timeline track bed, stage surround |
| `--surface-1` / `--bg-1` | `#111318` / `#0D0F14` | Cards, panels, timeline header, split-deck surface, bottom sheets |
| `--surface-2` / `--bg-2` | `#181B22` / `#141820` | Elevated buttons, secondary chips, asset tile bases, list items |
| `--surface-3` / `--bg-3` | `#222630` / `#1C212C` | Active segmented tabs, hover surfaces, nested inputs |
| `--border` | `rgba(255, 255, 255, 0.08)` | Subtle 1px structural dividers & card borders |
| `--border-hi` | `rgba(255, 255, 255, 0.16)` | Interactive borders, inputs, active deck headers |
| `--text` / `--text-0` | `#F5F6F8` / `#F4F6FA` | Primary headlines, labels, active icons |
| `--text-2` / `--text-1` | `#969EAD` / `#9DA6B8` | Secondary descriptions, inactive tabs, inspector labels |
| `--text-3` / `--text-2` | `#5D6575` / `#646D80` | Metadata captions, section micro-headers, ruler ticks |
| `--accent` (Crimson) | `#E5383B` (`#F24C4F` hi) | Primary CTA ("Create & Open Studio", "Render & Save"), playhead needle, red yarn |
| `--cyan` (Studio Cyan) | `#4CC2FF` | Active range sliders, toggle switches, camera keyframes, 2D badge, inspector values |
| `--amber` (Cinema Amber) | `#E9A84C` | 3D mode badge, Group/Split controls, element keyframes |
| `--green` (Emerald) | `#22C55E` | Hardware-ready badge, voiceover track waveforms |
| `--purple` (Violet) | `#A855F7` | Multi-track music strips & music keyframe diamonds |
| `--invert-bg` / `--invert-fg` | `#F5F6F8` / `#090A0D` | High-contrast white pills ("Export ↑", active sub-tabs, floating "+" CTA, play button) |

### Quiet Luxury Editorial Light (Hub Alternate Theme)
| Token | Hex / Value | Usage |
|---|---|---|
| `--bg` | `#F4F4F6` | Light app canvas |
| `--surface-1` | `#FFFFFF` | Cards, sheets, floating dock |
| `--surface-2` | `#ECEEF2` | Secondary controls & chips |
| `--text` | `#0E1015` | Primary ink |
| `--text-2` | `#525B6B` | Secondary copy |
| `--accent` | `#D62828` | Editorial crimson accent |

---

## Typography
- **Display / Headings:** `Plus Jakarta Sans` (Weights `600`, `700`, `800`), tight tracking (`-0.02em` to `-0.03em`)
  - Hero Headline: `24px / 800`
  - Sheet / Deck Title: `13px–18px / 700–800`
  - Brand Wordmark (`KinePlot`): `17px / 800` (`Kine` white, `Plot` crimson `#E5383B`)
- **UI Body & Controls:** `Inter` (Weights `400`, `500`, `600`, `700`)
  - Hub Body: `12px–13px / 400–600`
  - Studio Controls & Inspector: `10px–11.5px / 600`
- **Technical / Timecode / Badges:** `JetBrains Mono` (Weights `500`, `600`, `700`)
  - Timecode (`00:03.00`), Resolution/FPS specs (`16:9 · 1080p · 3D`), uppercase micro-headers (`9px–9.5px`, `letter-spacing: 0.08em`)

---

## Layout, Spacing & Geometry
- **Mobile Viewport Frame:** `392 × 850 px` (Portrait) & `850 × 392 px` (Studio Landscape)
- **Corner Radii:**
  - Cards & Modals: `16px–22px`
  - Buttons & Inputs: `8px–10px`
  - Timeline Bars & Micro Chips: `5px–7px`
  - Pill Switches, Sub-Tabs, Floating Dock, Play Button: `999px` (full pill)
- **Studio Split-Deck Architecture:**
  - Top Bar (`44px`): Back button, editable project title + mono meta subtitle, 2D/3D segmented toggle, Undo/Redo icon buttons, white `Export ↑` CTA.
  - Center Stage (`flex: 1`): Always visible live 2D/3D canvas with floating top HUD pills (`Cam View`, `2D Lock`, `Guides`, `Multi` | `Select`, `Pan`, `Yarn`, `Orbit`, `Lasso`) and bottom HUD pills (`◆ Cam`, `◆ El`, `● Auto`, `Cam Quick`, `Focus`).
  - Lower Workspace: Swaps cleanly between Multi-Track NLE Timeline (Transport bar `36px`, Icon Action Ribbon `32px`, Scrollable Track Grid `156px`) and Non-Occluding Split-Deck (`344px` height, drag handle, inline play/timecode pill, horizontal sub-tab pills).
  - Bottom Studio Dock (`54px`): 6 icon+label tabs (`Add`, `Edit`, `Board FX`, `Camera`, `Layers`, `Project`).

---

## Core Components
1. **Floating Bottom Navigation Dock (Hub):** Rounded translucent pill bar with 4 navigation tabs (`Home`, `Templates`, `Projects`, `Settings`) flanking a centered circular white `+` creation FAB.
2. **Filled-Track NLE Sliders:** `5px` rounded track with `#4CC2FF` cyan progress fill and `16px` white circular thumb with dark stroke & shadow.
3. **Pill Toggle Switches:** `34×19px` capsule track (`#4CC2FF` or `#E5383B` when active) with smooth sliding circular knob.
4. **Segmented Control Pills:** `#0A0C10` inset container (`10px` radius, `3px` padding) with elevated active segment (`#1C212C` or cyan-soft tint).
5. **Asset Tiles (3-Column Grid):** Subtle vertical dark gradient (`#161A24` → `#10131B`), `30×30px` tinted icon badge (Cyan, Crimson, Amber, Emerald), bold title + muted subtitle.
6. **Multi-Track Timeline Clips & Keyframes:** Color-coded gradient bars (Red evidence, Orange connectors, Violet video/music, Amber groups, Emerald voiceover) with rotated `45°` keyframe diamonds (Cyan camera, Amber element, Magenta music) and `#F24C4F` vertical playhead needle with top triangle cap.
