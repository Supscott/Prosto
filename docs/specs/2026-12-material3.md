# Material 3 look (PRO-442): rules for every screen

Decisions are in `../tracker/issues/PRO-442.md`; sizes and placement come from the two approved mocks
(`../tracker/attachments/material3-dock-mock.html`, `material3-screens-mock.html`). Mock texts are
placeholders: app strings do not change.

## Already in place
- `JestkBrowserTheme` builds `MaterialTheme.colorScheme` from the workspace colour or the wallpaper
  (`ui/theme/WorkspaceScheme.kt`). The incognito dock gets a dark violet scheme from `DockTheme`.
- `ui/components/TonalKit.kt`: `groupedShape`, `GroupedRow`, `GroupedListGap`, `MenuGroupGap`, `BottomCapsule`.
- `ui/components/ColorSwatchGrid.kt` (workspace and folder colours), `ProstoToggleSwitch` (M3 switch).

## Colour roles (mock variable → role)
| Mock | Use | Role |
|---|---|---|
| `--bg` | screen, dialog, sheet background | `surface` |
| `--card` | cards, list rows, menu groups, inputs, secondary buttons | `surfaceContainerHigh` |
| `--box` | dock and bottom capsules, leading icon circles, selected menu row | `primaryContainer` / `onPrimaryContainer` |
| `--pill` | active tab pill, field inside a capsule, circles inside a card | `surfaceContainerLowest` |
| `--primary` | filled button, selected state, section labels, accent | `primary` / `onPrimary` |
| `--on`, `--dim` | text, secondary text and icons | `onSurface`, `onSurfaceVariant` |
| red | destructive button, delete row, failure text | `error` / `onError` |

## Rules
- Colours come from `MaterialTheme.colorScheme` only: no `Color(0x…)`, `Color.White`, `if (isDark) A else B`
  or `Prosto*`/`Dark*` tokens in the files you restyle. Exceptions: content colours (site icons, letter
  tiles, folder colours, file-type tiles), scrims, video player, festive theme, tutorial scenes.
- Flat: no translucent surfaces, rim borders (`ProstoBorders`), shadows, gradients or
  `prostoFloatingSurface`/`prostoSolidSurface`. A floating menu or pill over a web page may keep a shadow
  only if it would be invisible without one.
- Screen titles: `MaterialTheme.typography.headlineLarge`, left-aligned. Section label: 13 sp semibold `primary`.
- Buttons are 48 dp (56 dp for the single main button of a sheet), fully round.
- Keep test tags, content descriptions, strings, behaviour and animations unless a decision changes them.
- Text must not clip at fontScale 1.3: use `heightIn`, not fixed heights, around text.
