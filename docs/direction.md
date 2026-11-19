# Relic Home-Screen Revamp Direction

Status: implementation direction only  
Scope: Home screen visual alignment  
Reference: `concept-theme/home-concept.png`

## Purpose

The current Home screen contains most of the required resources, but it treats them too uniformly. The concept relies on deliberate, theme-specific composition: different image placement, dedicated card palettes, controlled proportions, and individually staged shortcut illustrations.

This should be implemented as a controlled Home-screen rebuild rather than a series of unrelated padding adjustments.

The intended visual order is:

1. Illustrated header with the Relic wordmark and Settings control.
2. Current Expedition as the dominant interactive object.
3. Daily Dig and Museum as equal secondary destinations.
4. Decorative pathway grounding the bottom of the scene.

---

## 1. Reference proportions

Each panel in the supplied concept is approximately `644 x 1199 px`. The following measurements should be treated as normalized composition targets, not hardcoded pixels.

| Region | Approximate concept bounds | Target behavior |
|---|---:|---|
| Illustrated header zone | `y 0-325` | Roughly 27% of concept height |
| Current Expedition card | `x 20-624`, `y 323-740` | About 94% of screen width |
| Shortcut cards | `y 770-1058` | Equal width and approximately square |
| Decorative footer/path | `y 1040-1199` | Behind content and anchored to the bottom |
| Horizontal outer margin | `20-26 px` | About 4% of reference width |
| Shortcut gap | `16-20 px` | About 3% of reference width |

Reference component proportions:

- Hero card width-to-height: approximately `1.45:1`.
- Shortcut card width-to-height: approximately `1:1`.
- Logo width: approximately 52-56% of screen width.
- Current-expedition artwork: approximately 40-43% of card content width.
- Settings control: approximately 7-8% of screen width, with a 48dp touch target.

---

## 2. Current structural mismatches

The largest differences between the current implementation and the concept are:

1. Both header paintings use one rendering policy even though their subject placement differs.
2. The wordmark uses a fixed height rather than responsive width-based sizing.
3. The Current Expedition card shows `ExpeditionMapPreview` rather than a clean artwork presentation.
4. The hero and shortcut cards rely on generic Material surfaces and controls instead of dedicated Home treatments.
5. Daily Dig and Museum use identical image fitting despite very different transparent asset bounds.
6. Default Android typography cannot reproduce the concept's serif-led hierarchy.
7. One `sceneGround` color currently performs too many jobs: header transition, page body, and pathway ground.
8. The non-scrolling layout and weighted spacer are brittle on short screens and at larger font scales.

These should be fixed at the composition and component levels. Repeatedly changing local padding will not solve them reliably.

---

## 3. Header direction

### Source geometry

| Asset | Size | Aspect ratio |
|---|---:|---:|
| `header_home_light.webp` | `1419 x 921` | 1.54 |
| `header_home_dark.webp` | `1199 x 760` | 1.58 |

Although their aspect ratios are similar, the painted subjects are not placed identically. Matching container dimensions therefore does not produce matching composition.

### Dark theme

The dark header is already correctly placed and must be treated as the regression baseline:

- Scale: `1.0`.
- Offset: `0`.
- Preserve bottom-center alignment.
- Do not change shared header behavior in a way that moves the dark painting.

### Light theme

The light painting needs a modest zoom and downward adjustment.

Recommended initial tuning range:

- Scale: `1.08-1.12`.
- Vertical translation: approximately `+8dp` to `+14dp`.
- Initial implementation target: scale `1.09`, offset `+10dp`.
- Transform around bottom-center or another explicitly defined focal point.
- A small intentional side crop is acceptable.

Final values must be selected by screenshot overlay, not by repeatedly guessing during implementation.

### Placement model

Keep source files intact and express presentation differences in UI configuration:

```text
HomeScenePlacement
- scale
- offsetX
- offsetY
- alignment
```

Dark and light should have separate placement values while sharing one rendering component.

If `SceneryHeader` is extended, all new placement parameters must have defaults so other screens remain unchanged.

### Wordmark

The current fixed `104.dp` height is too rigid.

Direction:

- Size primarily by width, around 54% of available screen width.
- Preserve the asset's intrinsic aspect ratio.
- Apply sensible minimum and maximum constraints.
- Position independently from the scenery transform.
- Do not resize the logo merely because the light scenery is zoomed.

### Settings control

- Keep the opaque circular control treatment.
- Use a 48dp interactive target.
- The visible circle may remain approximately 44-48dp.
- Use approximately 16-20dp horizontal inset.
- Handle status-bar inset separately.
- Keep placement stable across themes.

---

## 4. Home background and scenery transition

### Current issue

`sceneGround` currently acts as:

- Header fade destination.
- Entire page background.
- Pathway background match.

This creates a flatter and more saturated page than the concept, especially in light mode.

### Direction

Separate the Home background responsibilities into semantic values:

1. `homeHeaderFade`.
2. `homeBodySurface`.
3. `homeFooterGround`.

Use a restrained vertical transition between them.

The target appearance is:

- Light: pale warm parchment beneath a bright illustrated sky.
- Dark: deep teal beneath the midnight scenery.
- No hard seam between the header, body, and footer.
- No requirement that the entire screen use one sampled edge color.

### Pathway

Keep the pathway:

- Behind interactive content.
- Anchored to the bottom.
- Rendered at intrinsic aspect ratio.
- Allowed beneath the navigation or gesture inset.

Its transparent upper edge should blend into `homeFooterGround`. It should not dictate the color of the whole page.

---

## 5. Current Expedition card

This component needs a structural rebuild rather than another styling pass.

### Target structure

```text
CurrentExpeditionCard
├── Overlapping expedition ribbon
├── Framed content region
│   ├── Artwork thumbnail
│   └── Information column
│       ├── Expedition title
│       ├── Divider
│       ├── Progress label
│       └── Progress track
└── CTA row
    ├── Left laurel
    ├── Continue button
    └── Right laurel
```

### Artwork presentation

To align with the supplied concept, Home should display the clean expedition artwork thumbnail rather than `ExpeditionMapPreview`.

Requirements:

- No plot grid.
- No excavation covers.
- No map nodes.
- Rounded clipping.
- Gold outer frame.
- Subtle inner highlight rule.

This reveals the expedition image earlier than the current excavation-preview approach. That is a product trade-off, but it is the direction that matches the supplied concept. If preserving the reveal later becomes more important, use a specially authored promotional crop rather than returning to a miniature map renderer.

### Card palette

The hero card should use dedicated Home tokens rather than generic Material `surface`.

Light theme:

- Warm parchment card surface.
- Brown primary text.
- Muted brown secondary text.
- Warm gold borders.
- Brown or copper ribbon.
- Teal CTA.

Dark theme:

- Deep teal card surface, not generic navy.
- Warm cream primary text.
- Cooler muted secondary text.
- Bright warm gold frame.
- Dark teal ribbon with gold edge.
- Teal or emerald CTA.

### Frame

Use a layered frame:

1. Outer 2dp gold rule.
2. Small inset.
3. Inner 1dp low-alpha highlight.
4. Rounded clipping inside the inner rule.

The existing double-rule idea can remain, but it must use the dedicated Home palette and concept proportions.

### Ribbon

- Continue overlapping the top card edge.
- Make the ribbon wider than its text.
- Add a thin gold outline.
- Use theme-specific fill and text colors.
- Use slightly less aggressive pointed ends than the current pennant.
- Retain uppercase lettering and deliberate tracking.

### Artwork and information balance

- Use approximately 43% of the content width for artwork and 57% for information.
- The title may use up to two lines.
- The divider should span most of the information column.
- Make the progress label stronger than generic secondary text.
- Use a progress track approximately 12-14dp high.
- Give the progress track a visible outline in both themes.

### Continue action

The existing navigation and label logic may remain, including Start, Continue, View in Museum, and Locked states.

Visual target:

- Full-width central pill.
- Minimum 56dp touch height.
- Dedicated teal layered fill or restrained gradient.
- Double gold outline.
- Cream label.
- Strong display-style label treatment.
- Play chevron positioned toward the trailing edge.
- Laurels outside the pill.
- Clear pressed, keyboard-focus, and disabled treatments.

---

## 6. Daily Dig and Museum cards

### Source geometry

| Asset | Size | Aspect ratio |
|---|---:|---:|
| `shortcut_daily_dig.webp` | `523 x 381` | 1.37 |
| `shortcut_museum.webp` | `632 x 365` | 1.73 |

The assets have substantially different transparent bounds. Applying the same `ContentScale.Fit` and padding to both creates different perceived scales.

### Card geometry

Both cards should:

- Have equal width and height.
- Be approximately square.
- Use matching corner radii and frame hierarchy.
- Align at both top and bottom edges.
- Expose the complete card as the touch target.

Recommended vertical allocation:

- Illustration: approximately 52-57% of card height.
- Title: approximately 16-18%.
- Description: remaining text region.
- Bottom breathing room must be intentional.

### Per-asset placement

Use one reusable `HomeShortcutCard`, but give it explicit art-placement data:

```text
ShortcutArtPlacement
- scale
- offsetX
- offsetY
- maxWidthFraction
- maxHeightFraction
```

Daily Dig direction:

- Slightly smaller maximum width than Museum.
- Position a little higher.
- Allow the trowel handle to approach the upper illustration boundary.
- Center the soil mound horizontally.
- Avoid excess empty space beneath the mound.

Museum direction:

- Use a wider presentation.
- Position slightly lower.
- Let the temple steps establish a strong horizontal baseline.
- Trees may approach the card edges without touching the frame.

The two illustrations should share a visual baseline, not identical padding.

### Theme treatment

Light theme:

- Warm parchment surface.
- Very subtle warm wash behind the transparent image.
- Brown title and body.
- Fine gold outer rule and inner cream highlight.

Dark theme:

- Deep teal surface.
- Dark radial or vertical wash behind the transparent image.
- Cream title and body.
- Bright gold frame.
- Do not apply a blanket tint over the source images.

---

## 7. Typography direction

The current typography mostly uses Android defaults and cannot reproduce the concept's hierarchy.

Introduce explicit roles:

- `displayTitle`: serif, used for the current expedition title.
- `cardTitle`: serif, used for Daily Dig and Museum.
- `actionLabel`: strong serif or display weight.
- `body`: clean sans-serif.
- `eyebrow`: uppercase sans-serif with tracking.
- `progressLabel`: readable sans-serif with medium weight.

The wordmark remains image-based.

### Font-resource note

There are currently no bundled font resources in the project. `FontFamily.Serif` can be an initial implementation fallback, but exact and consistent visual fidelity requires an appropriately licensed bundled serif family.

Do not postpone the layout work on this account, but do not pretend the platform-default serif is the final typography solution either.

---

## 8. Responsive and accessible behavior

The current non-scrolling layout and weighted spacer work only for a narrow range of viewports.

At the reference viewport:

- Preserve the concept's single-screen composition.
- Use controlled spacing between the hero card and shortcuts.
- Do not use one large weighted spacer to absorb arbitrary height.

When content cannot fit:

- Permit vertical scrolling.
- Keep the background and pathway in a decorative layer behind the content.
- Never reduce text size to force the composition to fit.
- Never clip the primary CTA or shortcut descriptions.

Use width-derived proportions with minimum and maximum constraints rather than deriving every dimension from screen height.

### Validation viewports

Manually validate at minimum:

- 360 x 800dp-class viewport.
- 412 x 915dp-class viewport.
- Current Pixel emulator viewport.
- Light and dark themes.
- Font scales 1.0, 1.3, and 2.0.

At 2.0 font scale, readable and scrollable content takes priority over reproducing the one-screen concept exactly.

---

## 9. Component and file direction

### `HomeScreen.kt`

Responsible for:

- Overall background.
- System insets.
- Adaptive and scroll behavior.
- Section placement.
- Pathway layer.
- Orchestration only.

Do not let it become a large collection of component-specific styling constants.

### Home header component

Responsible for:

- Theme-specific scenery placement.
- Responsive wordmark sizing.
- Settings placement.

This may remain private while small or move to `HomeHeader.kt` if the implementation earns the split.

### `CurrentExpeditionCard.kt`

Responsible for:

- Hero-card structure.
- Artwork loading.
- Progress presentation.
- CTA state and behavior.

Remove the Home dependency on `ExpeditionMapPreview`.

### Home shortcut component

Responsible for:

- Shared card frame.
- Title and description.
- Theme treatment.
- Per-asset placement parameters.

This may move to `HomeShortcutCard.kt` if keeping it in `HomeScreen.kt` harms cohesion or pushes the file toward the 600-line limit.

### `SceneryHeader.kt`

If extended, add optional placement inputs with unchanged defaults. Home's light-theme correction must not alter Map or other headers.

### Theme files

Add semantic Home tokens rather than hardcoded screen colors:

- Home body surface.
- Home footer ground.
- Hero surface.
- Hero primary and secondary text.
- Hero frame.
- Hero ribbon.
- Shortcut surface.
- Shortcut art wash.
- CTA fill and outline.

Reconsider the existing fixed hero-palette model because the supplied concept clearly changes hero surfaces between light and dark themes.

---

## 10. Implementation order

### Phase 1: Composition skeleton

1. Establish target margins and vertical sections.
2. Replace weighted-spacer behavior.
3. Add overflow scrolling.
4. Lock hero and shortcut proportions.
5. Preserve the dark header placement exactly.

Exit condition: grayscale component boxes align with the concept before decorative styling is added.

### Phase 2: Header

1. Add theme-specific scenery placement.
2. Tune light zoom and downward offset.
3. Make the logo width-responsive.
4. Align the Settings control.

Exit condition: dark placement is unchanged and light mode matches the same visual framing.

### Phase 3: Hero card

1. Replace map preview with artwork thumbnail.
2. Apply dedicated theme palettes.
3. Rebuild frame and ribbon.
4. Rebalance artwork and information widths.
5. Restyle progress.
6. Rebuild the CTA treatment.

Exit condition: the hero card is the dominant object and matches the concept hierarchy.

### Phase 4: Shortcut cards

1. Lock both cards to equal geometry.
2. Introduce per-art placement specifications.
3. Tune Daily Dig independently.
4. Tune Museum independently.
5. Apply light and dark surfaces and frames.

Exit condition: both illustrations have equal perceived weight and both cards align precisely.

### Phase 5: Typography and polish

1. Introduce serif and sans-serif roles.
2. Tune title wrapping.
3. Add pressed and focus states.
4. Verify contrast.
5. Validate large fonts and localization.
6. Compare emulator screenshots with an overlay of the concept.

Per the established workflow, implementation should be finalized before automated tests are written or run. Compilation and manual emulator review are appropriate during this work.

---

## 11. Acceptance checklist

### Header

- [ ] Dark header placement is visually unchanged.
- [ ] Light header is modestly zoomed and lowered.
- [ ] Both arches remain visible.
- [ ] Logo occupies roughly half the screen width.
- [ ] Settings remains clear of the logo and system-bar content.

### Current Expedition

- [ ] Card width is approximately 94% of available width.
- [ ] Artwork is clean and recognizable without map chrome.
- [ ] Title and progress align vertically with the artwork.
- [ ] Ribbon visibly overlaps the frame.
- [ ] Continue action is the strongest control.
- [ ] Light card reads as parchment.
- [ ] Dark card reads as deep teal rather than generic navy.

### Shortcuts

- [ ] Cards are equal in width and height.
- [ ] Cards are approximately square.
- [ ] Daily Dig and Museum illustrations have equal perceived scale.
- [ ] Titles share a baseline.
- [ ] Descriptions wrap consistently.
- [ ] Entire cards are accessible touch targets.

### Adaptive and accessibility

- [ ] No overlap at 360dp width.
- [ ] The screen scrolls when font scaling requires it.
- [ ] Text and meaningful graphical boundaries meet WCAG 2.2 AA.
- [ ] Images remain decorative where visible labels already identify actions.
- [ ] Interactive targets remain at least 48dp where practical.

---

## 12. Highest-impact changes

The three changes expected to remove most of the visual mismatch are:

1. Theme-specific header placement, especially the light painting.
2. Replacing the miniature excavation preview with a framed artwork presentation.
3. Rebuilding the shortcut cards with fixed geometry and per-asset placement.

Typography, frame details, gradients, highlights, and shadows should follow after those foundations are correct. Polishing the current incorrect geometry would merely produce a very shiny incorrect layout.
