# Monochrome, accessible Android security/settings app: visual and interaction design (2025-2026)

## How Android 16 Settings, One UI 7/8, Samsung security dashboards and privacy apps lay out dashboards and lists

### Takeaway
The platform trend is toward more colour. Android 16 M3 Expressive added coloured icon circles to Settings, and GrapheneOS inherited that from AOSP, which some of its users complained about. Samsung moved to one central "Security status" dashboard that lists risks with remediation steps. A monochrome app that keeps the layout structure (a summary on top, then a grouped list) but drops the hue would stand apart from the stock look.

### Cited Findings
- Android 16 Beta 4 put the Settings homepage icons inside circles of different colours. The design was code-named "expressive", and the source judged it would not ship in the first stable release — [Android Authority](https://www.androidauthority.com/android-settings-homepage-icon-colors-3545863); [Android Authority](https://www.androidauthority.com/android-expressive-settings-3533796)
- In the redesign each Settings category gets its own colour, and related categories share a hue: Network and Connected devices are light blue, Apps is darker blue, System and About stay grey. Functionality is unchanged; the app is "simply a little brighter" — [9to5Google](https://9to5google.com/2025/05/20/android-16-settings-redesign/)
- M3 Expressive rolled out more widely in Android 16 QPR1, and Heise called its first look an unfinished version — [9to5Google](https://9to5google.com/2025/05/13/android-16-material-3-expressive-redesign/); [Heise](https://heise.de/-10399974)
- One UI 8 added a central Security Status dashboard where users view risk assessments and take remediation steps, plus a Protection Activity dashboard showing which apps and networks were secured — [Samsung Newsroom UK](https://news.samsung.com/uk/samsung-introduces-future-ready-mobile-security-for-personalised-ai-experiences); [GSMArena](https://www.gsmarena.com/samsung_unveils_new_security_features_built_into_one_ui_8-news-68522.php); [CyberInsider](https://cyberinsider.com/samsung-one-ui-8-to-boost-user-data-privacy-on-galaxy-smartphones/)
- Teardown strings showed an "Alert Center" in One UI 8 that splits privacy alerts from security alerts. This was unconfirmed at the time — [Android Authority](https://www.androidauthority.com/samsung-one-ui-8-alert-center-3572678/)
- GrapheneOS uses the stock AOSP UI and changes it only for privacy and security functions. After Android 16, users complained that Settings icons that used to be monochrome now had colours that ignored their theme — [GrapheneOS forum](https://discuss.grapheneos.org/d/24649-does-the-ui-on-grapheneos-look-the-same-as-default-google-pixel); [GrapheneOS forum](https://discuss.grapheneos.org/d/28578-notification-icons-on-android-16)

### Inferences
- Suggested Overview layout:
  - Top: the score summary, stated as plain text, with one primary action ("Review 3 items").
  - Below: a flat list of categories, one row each with a title and a one-line status, separated by dividers or 8dp gaps.
  - Don't nest cards. Group into at most one level of container, the way Settings does.
- The Samsung pattern of risk, then remediation step, matches the planned detail page: what the item is, why it matters, current state, the action, and undo.
- Monochrome would be a differentiator: the colour-coding the platforms rely on can be replaced by weight, glyph and position.

### Gaps
- I could not fetch Android Authority's layout article about the M3 Expressive Settings containers (it returned 403). Rounded grouped containers and section spacing are therefore unverified here.
- No primary source found for the layouts of Bitwarden, Proton, Device Care or the One UI design guidelines (not searched in depth because of the time budget).

## Showing a security score and per-item status without relying on colour

### Takeaway
WCAG requires that hue is never the only signal. A control's state indicators need 3:1 contrast with adjacent colours. In monochrome that means every status pairs a glyph with a text label.

### Cited Findings
- Visual information needed to identify a control and its states needs at least 3:1 contrast with adjacent colours (WCAG 1.4.11). A state shown only by a change of hue is likely to fail 1.4.1 Use of Color — [W3C Understanding 1.4.11](https://www.w3.org/WAI/WCAG22/Understanding/non-text-contrast.html)
- For custom progress components, expose `progressBarRangeInfo` so accessibility services announce the value and range — [Android Compose semantics](https://developer.android.com/develop/ui/compose/accessibility/semantics)
- Use `liveRegion = Polite` for important content that changes. Avoid it on content that updates often — [Android Compose semantics](https://developer.android.com/develop/ui/compose/accessibility/semantics)

### Inferences
- Score: show a large numeral, set in a display or headline style with tabular figures, as "14 / 20 hardened" or "70%". Next to it, a thin segmented or linear bar in solid black on a grey track (check it meets 3:1), with `progressBarRangeInfo` set. A ring with a glow would be the generic choice to avoid.
- Status vocabulary, used the same way everywhere: "On" (filled glyph), "Off" (outlined glyph), "Needs setup" (glyph with a dot or "!"), "Not available on this device" (dash, muted text that still meets 4.5:1). Put the label text after the glyph, and give the glyph `contentDescription = null` so the state is announced only once.
- For scanning, keep the status in a fixed trailing column or on the second line. Sort or group items so "needs attention" comes first.

### Gaps
- No found research comparing how quickly users take in a numeric score versus a grade.

## Accessibility: 48dp targets, TalkBack semantics for switch rows, contrast, font scaling, dark theme

### Takeaway
Make the whole row the toggle: `Modifier.toggleable(role = Role.Switch)` on the row, with the inner `Switch(onCheckedChange = null)`. Override `stateDescription` when a specific word reads better than "On"/"Off". Use 48dp minimum targets, 4.5:1 text contrast and 3:1 for control states.

### Cited Findings
- Touch targets should be at least 48dp x 48dp; Material `Button`, `IconButton` and `ListItem` enforce this, but custom elements need it set — [Android: Make apps more accessible](https://developer.android.com/guide/topics/ui/accessibility/apps)
- Text contrast: at least 4.5:1 for text under 18sp (or bold under 14sp), and 3:1 for larger text — [Android: Make apps more accessible](https://developer.android.com/guide/topics/ui/accessibility/apps)
- The `clickable` and `toggleable` modifiers, and `ListItem`, merge their descendants automatically. A child with its own clickable (for example an inner button) is not merged — [Compose merging and clearing](https://developer.android.com/develop/ui/compose/accessibility/merging-clearing)
- A custom toggle row example uses `.toggleable(...)` plus `clearAndSetSemantics { stateDescription; toggleableState; role = Role.Switch }`, so TalkBack says "Double tap to toggle". Use `clearAndSetSemantics` sparingly, and note that modifier order matters — [Compose merging and clearing](https://developer.android.com/develop/ui/compose/accessibility/merging-clearing)
- `stateDescription` can replace the default "On" with something more specific (for example "Enabled") — [Compose semantics](https://developer.android.com/develop/ui/compose/accessibility/semantics)
- Mark section titles with `semantics { heading() }` so users can jump between headings. Use `collectionInfo`/`collectionItemInfo` for position-in-list. Use `customActions` to expose nested actions such as undo or copy instead of separate focus stops. Set `paneTitle` on sheets — [Compose semantics](https://developer.android.com/develop/ui/compose/accessibility/semantics)
- Descriptions should be unique per list item, and shouldn't include the role word ("Submit", not "Submit button"). Pass `contentDescription = null` for decorative icons — [Android: Make apps more accessible](https://developer.android.com/guide/topics/ui/accessibility/apps)

### Inferences
- Implementation notes for each pattern:
  - Switch row: `Row(Modifier.toggleable(value, role = Role.Switch, onValueChange = ...).minimumInteractiveComponentSize())`. Inside it, the title and subtitle text, then `Switch(checked, onCheckedChange = null)`. Use `stateDescription` such as "Hardened" or "Not hardened" where that reads better.
  - Row that opens a detail page: make it clickable with a trailing chevron, separate from the toggle row. If a row both toggles and navigates, split it with a vertical divider into two targets, each at least 48dp. Settings does this.
  - Copyable command: a monospace block with a "Copy" text button that is at least 48dp. Confirm with a polite live region or snackbar ("Copied"). Expose copy as a custom action on the block.
  - History undo: put "Undo" on each history row as a `customAction`, and in the snackbar after a change.
- Font scaling: use `sp` text styles, avoid fixed row heights (use `heightIn(min = 56.dp)`), and let trailing status wrap below the title at 200% scale. Test at the largest font and display size.
- Dark theme: in pure black and white, use #000 surfaces with near-white text around #EDEDED. Separate tonal surfaces in steps of roughly #121212 to #1E1E1E, and check divider contrast. On light theme, use #FFF with #111 text. Never rely on a subtle grey alone to show a disabled state; add "Unavailable" text.

### Gaps
- No official doc fetched on Compose `Switch` thumb/track contrast in custom monochrome themes. Verify with Accessibility Scanner.

## Common "AI slop" / generic tells, and what makes a settings app feel crafted

### Takeaway
I found no authoritative source in the time available. The points below are design inference and should be treated as opinion.

### Cited Findings
- Platform Settings colour-coding is a stylistic choice ("a little brighter") that doesn't change function. This supports treating colour as decoration a monochrome app can drop — [9to5Google](https://9to5google.com/2025/05/20/android-16-settings-redesign/)

### Inferences
- Generic tells to avoid:
  - gradients, glows and glassmorphism
  - cards inside cards, with every row in its own shadowed card
  - emoji or coloured icon chips
  - a hero ring gauge with "Your device is 72% secure!"
  - uppercase letter-spaced micro-labels
  - "New ✨" badges and pulsing dots
  - padding values that vary at random
  - vague copy ("Boost your protection")
- What makes it feel crafted:
  - A strict type scale using the system font: one display size for the score, titleMedium for row titles, bodyMedium for status lines, labelLarge for actions.
  - Hierarchy carried by weight and size rather than colour.
  - An 8dp rhythm: 16dp horizontal gutter, 56 to 72dp rows, 24 to 32dp before section headers.
  - Hairline 1dp dividers inset to align with the text column.
  - One accent, ink black, used only for the primary action and the "on" state.
  - Copy that is concrete and specific to the device ("USB debugging is on. Anyone with physical access can install apps.") with plain verbs ("Turn off", "Undo").
  - Exact numbers and timestamps in history ("Turned off at 14:02").

### Gaps
- No primary critique article sourced. A follow-up could search NN/g or design-critique sources on generic "AI-generated UI" patterns.
