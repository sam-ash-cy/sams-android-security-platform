# 0009. UI design system

Status: Accepted · Date: 2026-12-01

## Context
The owner wants a simple UI: "no slop, no generic AI gradients or colours, just simple white or black and simple toggles."

## Decision
**Visual rules**
- Monochrome: a black-on-white light theme and a white-on-black dark theme that follow the system setting, with no gradients, glows, shadows or illustrations.
- State is shown with text and a glyph, never colour alone. Labels are `On`, `Off`, `Needs Settings`, `Unknown` and `Rejected`. A brand accent may tint these (ADR 0008).
- Type: the system font, with three sizes (title, body, caption) and one weight change.
- Spacing on an 8 dp grid, hairline dividers, and no cards inside cards.
- Material 3 switches restyled to monochrome, with 48 dp touch targets and TalkBack labels.

**Screens**
1. **Overview:** a score ("34 of 52 hardened"), the current tier, a button to apply a bundle, and the list of categories.
2. **Category:** one row per control, showing the title, a one-line summary and a switch. Tapping the row opens its detail.
3. **Control detail:** what it does, what it breaks, the mechanism, tier, confidence, sources and an Undo button.
4. **Setup:** step-by-step guidance for the ADB grant and for Shizuku, with copyable commands.
5. **History:** the snapshot log with Undo all and export/import.
6. **About:** brand text, licences and the no-telemetry statement.

**Amendment (2026-12-02, ADR 0017)**
- Overview is the dashboard and the root of a single back stack. Every other screen has a top-bar back arrow that does the same thing as the back gesture, including predictive back.
- Setup, History and About open from the top-bar overflow menu, not from a bottom bar.
- Audit labels, until write support lands per control: `Hardened`, `Not hardened`, `Needs Settings`, `Unknown` and `Info`. Each has its own glyph shape (filled check, outlined warning, gear, dash, outlined info) so state never depends on colour. The glyph is hidden from TalkBack so the label is read once.
- Rows are at least 56 dp tall, toggle rows are a single `Role.Switch` target, and section titles are marked as headings.
- Tokens are split across `ui/theme` (`Color.kt`, `Type.kt`, `Spacing.kt`, `Theme.kt`) instead of one `Theme.kt` file.

**Copy:** plain words with no jargon in titles. Technical details live only in the detail screen.

## Consequences
- The UI is small and fast, and every screen is accessible.
- The design tokens live in one `Theme.kt` file, and on iOS later in one Swift file built from the same token JSON.

## Update (platform coverage M3a, 2026-12-03)
- The theme still follows the system by default. The Settings page (ADR 0018) can now force Light or Dark. There is still no dynamic colour.
- New screen: Settings, built from the existing rows only.

## Update (platform coverage M4, 2026-12-03)
- New screen: the Setup wizard. It shows "Step n of 4" and one heading per step, built from the existing `Paragraph`, `DetailRow`, `PrimaryButton`, `SecondaryButton` and `LinkButton`. Setup text uses `bodyLarge`.
- The step heading and the status rows are polite live regions, so TalkBack reads out a step or status that changes while the user waits.
