# Home Manager — Design System

> **New design system, decided 30 Nov 2026 (Linear PRO-81).** The redesign uses the **Home Manager design system**, built from the approved Inbox screen: https://claude.ai/artifact/4DhLbtyaE8pNhUz4KbChuX (a copy of its tokens is in `design/system/tokens.json`).
> - **What changes:** DM Sans replaces Figtree. The page becomes cool grey (`#EEF1F5`) with white cards. The default accent becomes the Inbox rose: `#C8324F` fill and `#B8304A` text (`#FF8FA3` in dark). Primary buttons lose the gradient. Radii follow the new scale: 10, 12, 16, 20, 24 and full. The tab bar becomes the iOS 27 Liquid Glass capsule with filled icons (SF Symbols on iOS), and layouts follow the Apple size rules, including the iPhone Duo (PRO-83).
> - **What stays:** IBM Plex Sans Arabic, the status colours, Light/Dark/System, the 8-accent setting and the 20 px gutter.
> - **When:** this page and `src/theme/tokens.ts` move to the new values when the redesign is built. Until then, the app keeps the look below.

Airbnb-inspired: lots of white space, big rounded photo cards, a pill-shaped search bar and one bright accent color. Everything except the accent stays white, gray and near-black, so any accent looks right.

Visual reference: [`design/style-mockup.html`](design/style-mockup.html) (open it in a browser). It shows the Settings › Appearance, Home and Details screens and lets you switch colors and modes.

---

## Appearance settings

- **Accent color:** 8 choices, picked per person in Settings › Appearance and saved to their account. Default: **Coral**.
- **Mode:** System (follows the phone), Light or Dark.

## Neutrals

| Token | Light | Dark | Use |
|---|---|---|---|
| `bg` | `#FFFFFF` | `#121212` | Screen background |
| `ink` | `#222222` | `#F5F5F5` | Main text, active category underline |
| `muted` | `#6A6A6A` | `#A3A3A3` | Secondary text |
| `line` | `#EBEBEB` | `#262626` | Dividers |
| `line-strong` | `#DDDDDD` | `#3A3A3A` | Borders on inputs, search bar, stat boxes |
| `soft` | `#F4F4F4` | `#1F1F1F` | Icon tiles, round buttons |
| `shadow` | `rgba(0,0,0,.12)` | `rgba(0,0,0,.55)` | Floating elements only |

## Accent colors

Each accent has four values. `accent` → `accent-end` is the gradient on primary buttons. `accent-text` is for text and icons on the background (readable contrast). `on-accent` is text on top of the gradient.

| Name | Mode | accent | accent-end | accent-text | on-accent |
|---|---|---|---|---|---|
| **Coral** (default) | Light | `#F2545B` | `#DC2F62` | `#D83A55` | `#FFFFFF` |
| | Dark | `#F2545B` | `#DC2F62` | `#FF6F83` | `#FFFFFF` |
| **Tangerine** | Light | `#EE6C1F` | `#C94A10` | `#B9470C` | `#FFFFFF` |
| | Dark | `#F07A2E` | `#CC5216` | `#FF9A57` | `#FFFFFF` |
| **Green** | Light | `#2C9A5A` | `#1D7745` | `#1C7A45` | `#FFFFFF` |
| | Dark | `#2FA562` | `#1F7F49` | `#57D08A` | `#FFFFFF` |
| **Teal** | Light | `#0F9585` | `#0A6F66` | `#0B7C70` | `#FFFFFF` |
| | Dark | `#12A08F` | `#0B776C` | `#3CCDB8` | `#FFFFFF` |
| **Ocean** | Light | `#2F7CEB` | `#1C5BCB` | `#1F62D1` | `#FFFFFF` |
| | Dark | `#3B86F0` | `#2164D6` | `#78AAFF` | `#FFFFFF` |
| **Indigo** | Light | `#5A5CF0` | `#4136C9` | `#4A45DC` | `#FFFFFF` |
| | Dark | `#6466F3` | `#4A3FD6` | `#9FA1FF` | `#FFFFFF` |
| **Plum** | Light | `#A14FCF` | `#7B2FA6` | `#8A39B8` | `#FFFFFF` |
| | Dark | `#A85AD6` | `#8236AE` | `#CB8CF0` | `#FFFFFF` |
| **Graphite** | Light | `#3D3D3D` | `#1A1A1A` | `#222222` | `#FFFFFF` |
| | Dark | `#EDEDED` | `#BDBDBD` | `#F5F5F5` | `#121212` |

### Status colors

Separate from the accent, so "overdue" looks the same whatever color a person picks.

| Token | Light | Dark | Use |
|---|---|---|---|
| `danger` / `dangerSoft` | `#C62F2F` / `#FDE8E8` | `#FF7A7A` / `#3A1C1C` | Unpaid, expired, within 30 days |
| `warning` / `warningSoft` | `#9A5800` / `#FDF0DC` | `#F2B24C` / `#3A2C14` | Within 90 days, loan balance left |
| `success` / `successSoft` | `#1E7B45` / `#E3F4EA` | `#4CC38A` / `#173226` | Paid, valid, raises |

## Typography

- **Font:** [Figtree](https://fonts.google.com/specimen/Figtree) (free, Google Fonts). Airbnb's own font can't be used in other apps; Figtree has the same friendly, rounded feel.
- **Arabic:** [IBM Plex Sans Arabic](https://fonts.google.com/specimen/IBM+Plex+Sans+Arabic). On the web one font stack covers both scripts; on phones the app switches family by language.
- Dates use the Gregorian calendar with Latin digits in both languages; iqama expiry also shows the Hijri date.

| Role | Size | Weight |
|---|---|---|
| Screen title | 28 | 800 |
| Detail title | 24 | 800 |
| Section heading | 18 | 700 |
| Body / list title | 14 | 700 |
| Body / secondary | 13.5 | 400–500 |
| Caption, badges | 12 / 11.5 | 600–700 |
| Tab labels | 10.5 | 600 |

Numbers that line up in columns (amounts, dates) use tabular figures.

## Shape and spacing

| Element | Radius |
|---|---|
| Photos and photo cards | 14 |
| Stat boxes, preview cards | 14 |
| Icon tiles | 12 |
| Primary buttons | 10 |
| Bottom sheet over a photo | 24 (top corners) |
| Search bar, badges, chips, round buttons | fully round |

- Screen side padding: 20.
- Spacing on a 4-point scale (4, 8, 12, 16, 20, 24…).
- **Shadows only on things that float:** search bar, buttons over photos, badges, floating action buttons.

## Components

- **Search bar:** full-width pill with search icon, a bold line ("Find anything") and a gray line (scope), plus a round filter button.
- **Location switcher:** a pill in the screen header, next to the profile picture on Home (swap icon, current property, chevron). Tapping it opens a dropdown of All properties and each property, with a check on the current one and "Add property" for Admins. It is hidden when there is only one property. The choice applies to every screen.
- **Category row:** icon above label; the active one is in `ink` with a 2px underline; a full-width divider sits under the row.
- **Photo card:** square-ish photo (14 radius) with a white badge top-left (e.g. "Overdue") and an action icon top-right; title, gray subtitle and a status line below. Cards scroll sideways.
- **List row:** 46×46 icon tile on `soft`, title and gray subtitle, value on the right (amounts in bold, paid amounts in gray).
- **Section header:** 18/700 heading with a small round arrow button on the right.
- **Detail screen:** full-bleed photo (about 310 tall) with round white back / share / save buttons and a "1 / 4" photo counter; content sheet with rounded top corners overlapping the photo; centered title; a 3-column stat box; "serviced by" row with avatar; feature list with icons.
- **Bottom action bar:** key info on the left (bold value + underlined gray label), primary gradient button on the right.
- **Primary button:** `accent` → `accent-end` horizontal gradient, `on-accent` text, 10 radius, bold 15.
- **Tab bar:** 5 tabs, icon over label; active tab in `accent-text`.
- **Appearance settings:** three mode cards with mini previews (System / Light / Dark); a 4×2 grid of round color swatches with a check on the selected one; a live preview card (switch + primary button).

## Photos

Real photos of rooms, appliances, cars and people are central to the look. Every record that can have a photo should show one; use a soft placeholder with an icon when there is none.

- **Asset card:** the cover photo (first photo) fills the card; the badge sits on top as usual.
- **Asset page:** full-width photos you can swipe, with a "1 / 3" counter bottom-right and a round camera button next to Edit. A Photos section shows 96×96 thumbnails (cover outlined in `ink`, "Make cover" under the others, a small round × to remove).
- **People:** round profile photo; the colored initials circle when there is none.
- **Document page:** details at the top, the photo (or a PDF tile) below, "Open file" as the main button.
