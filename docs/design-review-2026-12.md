# My Car Companion: UI Design Review (December 2026)

**Scope:** Compose Multiplatform UI in `shared/src/commonMain/kotlin/org/mycarcompanion/app/ui/` (81 screen and component files) and the theme in `ui/theme/AppTheme.kt`. Owner side (vehicles, maintenance, mileage tax report, recalls, fair-price check) and Mechanic Pro side (dashboard, job detail, labor guide, VIN/plate scan, job timer, inspection photos, approvals/signatures, payment).

**Method:** Reviewed from code, not from rendered screens. The app has no Compose previews, and every screen past Login needs a signed-in account, so live screenshots were not taken. Contrast ratios below are calculated from the exact theme hex values (WCAG 2.1 formula). Frameworks used: design critique (hierarchy, consistency, usability) and WCAG 2.1 AA accessibility review. Before acting on the visual findings, open each screen on a real phone in daylight to confirm.

**Severity scale:** Critical = blocks or misleads users, or fails WCAG badly. High = hurts the core mechanic or owner flow. Medium = inconsistency or friction. Low = polish.

---

## Top 5 to fix first

1. **Fix the failing text colors in the theme (one file, every screen improves).** Amber `tertiary` text is 2.15:1 and `outline` text is 2.56:1 on white; both are used for real content. Change the tokens in `AppTheme.kt` and the 18 `color = colorScheme.outline` text uses. (Finding C1)
2. **Make the job detail screen a shop tool, not a long form.** Put a sticky status bar at the top (stage, total, timer, "waiting on customer"), make the timer and the next action big, and move the add-line form into a bottom sheet. (H1, H2, H3)
3. **Stop accidental deletes and tiny tap targets on the job screen.** The photo delete "✕" is a 28 dp target with no confirmation; issue actions are 11 sp text buttons side by side. (C2, H4)
4. **Match the app to the brand.** The app uses stock Tailwind slate/blue/amber; the website uses navy `#1B2B50` and sky blue `#6BBCDE`. Store screenshots will look like a different product. (H5)
5. **Give the owner a real home screen and vehicle page.** Lead with the car and what needs attention (overdue service, open recall, estimate waiting for approval), not a row of four equal shortcuts. (H6, M1)

---

## Critical

### C1. Body and status text fails contrast in light mode
**Where:** `ui/theme/AppTheme.kt` plus usages.
| Pair (light theme) | Ratio | Needs | Used for |
|---|---|---|---|
| `tertiary` amber `#F59E0B` on white | **2.15:1** | 4.5:1 | "Added later", "Edited ..." labels (`VehicleDetailScreen.kt:489, 541`), job log label (`MechanicJobDetailScreen.kt:1161`), role tag (`AdminScreen.kt:403`) |
| `outline` `#94A3B8` on white | **2.56:1** | 4.5:1 | 18 text uses: empty states ("No reminders set", "No maintenance records yet" in `VehicleDetailScreen.kt:167, 201, 260`; "Tap + to add your first vehicle" `HomeScreen.kt:343`), maintenance notes (`VehicleDetailScreen.kt:532`), "Invoice # · Created" and "Completed" status (`MechanicDashboardScreen.kt:405, 421`) |
| `outline` as text field border | 2.56:1 | 3:1 (non-text) | Every `OutlinedTextField` resting border |
| `secondary` `#3B82F6` with white text | 3.68:1 | 4.5:1 | Any filled control using secondary |
| Dark theme `primary` `#3B82F6` with white label | **3.68:1** | 4.5:1 | Every filled `Button` and FAB label in dark mode |
| Dark theme `primary` as text on surface | 3.98:1 | 4.5:1 | "Open" status, progress %, stage labels |

In a sunny driveway these colors effectively disappear. **Fix:** in light theme set `outline` to slate-500 `#64748B` (4.76:1) and stop using `outline` for text (use `onSurfaceVariant`, 10.35:1). Add a dark amber for amber text, e.g. `#B45309` (about 5:1 on white), or show these as a chip on `tertiaryContainer` (13.45:1). In dark theme use `#60A5FA` or darker label text on a deeper blue `#2563EB` (5.17:1 with white) for `primary`.

### C2. One-tap photo delete with a 28 dp target, no confirm
**Where:** `MechanicJobDetailScreen.kt:1000-1004` (`MediaThumbnailCard`), `MechanicJobDetailScreenModel.kt:853` (`deleteMedia` deletes immediately).
An 11 sp red "✕" sits on top of each inspection photo. A mechanic scrolling with a greasy thumb will hit it, and the pre-existing damage photo (their liability protection) is gone with no undo. **Fix:** remove the overlay button; open the photo full-screen on tap and put Delete there with a confirm dialog, or keep the overlay at 48 dp with a confirm plus a Snackbar "Undo".

---

## High

### H1. Job detail is a 1,264-line scroll with no persistent status
**Where:** `MechanicJobDetailScreen.kt:175-401`.
The tabs (Check-in / Estimate / Invoice) are good, but they live inside the `LazyColumn`, so they scroll away. The things a mechanic glances at mid-job (is the clock running, what's the total, is the customer's approval in, is the job paid) are spread across separate cards on different tabs. **Fix:** pin a compact header under the top bar: client + car, stage chip, running timer, current total, and one status line ("Waiting on customer approval" / "Approved $412" / "Paid"). Make the stage tabs sticky (`stickyHeader`) or move them into the `TopAppBar` area.

### H2. Job timer is small, buried, and only on one tab
**Where:** `JobTimer.kt:66-74`, shown only on the Estimate tab (`MechanicJobDetailScreen.kt:213-223`); not shown on the dashboard job cards (`MechanicDashboardScreen.kt:381-425`).
The clock is `headlineSmall` (24 sp) with standard-size Start/Pause buttons, and Start/Pause swap places with Reset appearing beside them. A running timer is invisible from the dashboard, so it is easy to leave one running overnight. **Fix:** a large tappable timer (displaySmall 36 sp, button min 64 dp high, full width), same position for Start and Pause, Reset behind a long-press or overflow. Show a "⏱ 1:23 running" chip on the dashboard card and in the pinned header from H1.

### H3. The estimate builder is a dense form inside a card
**Where:** `JobEstimateSection.kt:91-249`.
When "Add a line" is open the card holds: 3 kind chips, description, last-charged hint, labor lookup button, suggested parts, Qty + Price + Add in one row (three controls squeezed on a 360 dp phone), tax rate field + Save rate, a hint, and "Done adding lines". The tax rate field is a one-time setting mixed into every line entry. **Fix:** move line entry to a `ModalBottomSheet` with large fields stacked vertically and a full-width "Add line" button; move tax rate to Invoice Settings (it already says "Saved as your default"). Keep the estimate card as a read-only list + total + one primary action.

### H4. Tiny text buttons for decisions that matter
**Where:**
- Issue actions "Customer OK'd / Declined / Remove" as `labelSmall` (11 sp) `TextButton`s in one row: `MechanicJobDetailScreen.kt:889-895`.
- Owner maintenance "Delete" as 11 sp red text: `VehicleDetailScreen.kt:521-523`; trip "Delete" `MileageTrackerScreen.kt:385-386`.
- Owner "Check fair price" is a plain `TextButton`: `JobEstimateSection.kt:272`.
- Home quick actions labelled at 11 sp (`HomeScreen.kt:462-466`).
Recording a customer's approval or decline is a money decision; it should not be the smallest text on the screen, next to Remove. **Fix:** use `labelLarge` (14 sp) everywhere for button text, `OutlinedButton`/`FilledTonalButton` for approve and decline with 48 dp min height, and move Remove to an overflow menu. Make "Check fair price" an `OutlinedButton` with a short line explaining what it does; it is a headline owner feature and currently reads like a link.

### H5. App palette does not match the brand and reads as a template
**Where:** `AppTheme.kt:17-24` vs `site/public/index.html` CSS variables.
The app uses Tailwind defaults: slate-900 `#0F172A`, blue-500 `#3B82F6`, amber-500 `#F59E0B`, with stock Material 3 type (no custom font) and stock icons. The website uses navy `#1B2B50`, sky blue `#6BBCDE`, success green `#34C98A`. Combined with identical white cards and grey section labels on every screen, this is the generic "AI-built app" look, and Play Store screenshots will not match the landing page. **Fix:** build the color scheme from the site tokens (navy primary, sky blue accent used sparingly, green for paid/approved). Add one display font for screen titles and big numbers (totals, timer, odometer). Keep Material components; brand identity comes from color, type and a few signature elements (for example a status chip style used everywhere).

### H6. Owner vehicle page is one long list with the important items buried
**Where:** `VehicleDetailScreen.kt:134-268`.
Order today: header, info card (with Delete Vehicle), recalls, reminders, assigned mechanics, mechanic jobs (with estimate approval and fair-price check), maintenance history. An estimate waiting for the owner's signature and pending issue approvals sit in the middle of the page. A "No open safety recalls" card takes the top slot even when there is nothing to do. **Fix:** put an "Needs your attention" section first (estimate to approve, issue approvals, park-it recalls, overdue reminders). Collapse "no recalls" to one line inside the info card. Move Delete Vehicle to Vehicle Settings, away from the main info card (`VehicleDetailScreen.kt:419-428`).

### H7. Completing a job and marking payment use checkboxes
**Where:** `CompleteJobCard` (`MechanicJobDetailScreen.kt:759-763`), `PaymentCard` "Payment received" (`MechanicJobDetailScreen.kt:698-702`).
A checkbox that opens a "lock this job" dialog is an unusual control for an irreversible action, and its 40 dp box is a small target. "Payment received" is disabled until completion with no visible way to see why except small grey text. **Fix:** "Mark job complete" as a full-width filled button (keeps the confirm dialog). "Mark paid" as a button that turns into a green "Paid ✓ Dec 6" chip. Put payment status in the pinned header (H1).

---

## Medium

### M1. Home screen hierarchy
**Where:** `HomeScreen.kt:136-358`.
First thing seen: app name plus the user's email in 11 sp, then four equal quick-action tiles (Find Mechanic, Mileage, Messages, Post Job), then reminders, then "Link Google Account" as a full-width button, then the vehicles. The car, which is the point of the app, is fourth. **Fix:** show vehicles first as larger cards with status (next service due, open recall count, odometer). Move Link Google Account into Settings. Drop the email from the top bar. Keep quick actions but as a smaller row below the vehicles, or a bottom navigation bar (the app has none).

### M2. Navigation patterns differ screen to screen
- No `TopAppBar`; custom header row instead: `VehicleDetailScreen.kt:384-402`, `MechanicDirectoryScreen.kt`, `VehicleListScreen.kt` (VehicleListScreen is dead code per project notes).
- Text "Back" `OutlinedButton` instead of an arrow: `MileageTrackerScreen.kt:117`, `AdminScreen.kt`, `JobBoardScreen.kt`, `MechanicDirectoryScreen.kt`, `MessagingScreen.kt`.
- Mileage Tracker title is a `headlineSmall` inside the scroll, unlike every other screen.
**Fix:** one `TopAppBar` with `ArrowBack` and `topBarWindowInsets()` on every pushed screen (the pattern `LaborGuideScreen.kt:98-104` already uses).

### M3. Mechanic dashboard top bar hides key tools behind ambiguous icons
**Where:** `MechanicDashboardScreen.kt:94-107`.
Four icon buttons: Timer (means Labor Guide), Search (means Job Board), Email (Messages), More. The Timer icon is also used for the job timer and the "Suggest hours" button, so it means two things. Invoice settings and Import past jobs hide in the overflow. **Fix:** bottom navigation for mechanics: Jobs, Job Board, Labor Guide, Messages. Use a book or menu-book icon for Labor Guide. Keep the More menu for profile, settings, import, sign out.

### M4. Dashboard job cards are not glanceable
**Where:** `MyJobCard`, `MechanicDashboardScreen.kt:381-425`.
Each card shows client name, car, description and "Invoice #12 · Created 2026-12-04". Status is only "Open" in 11 sp blue. A mechanic cannot see which jobs are waiting on the customer, which are approved, which have a running timer, or which are unpaid. **Fix:** a colored status chip per card (Estimating / Waiting on customer / Approved / In progress / Done, unpaid / Paid), the total on the right in `titleMedium`, and the running timer chip from H2. Sort open jobs by "needs my action" first.

### M5. Dates and numbers shown raw
`createdAt.take(10)` prints ISO dates like "2026-12-04" in job cards, issue responses and logs (`MechanicDashboardScreen.kt:419`, `VehicleDetailScreen.kt:673`, `MechanicJobDetailScreen.kt:882`, `JobEstimateSection.kt:138`). Odometer prints without thousands separators ("45000 mi", `VehicleListScreen.kt:182`, `VehicleDetailScreen.kt:414`). **Fix:** one shared formatter in `ui/Formatting.kt` ("Dec 4", "45,000 mi"), used everywhere.

### M6. Empty, loading and error states are bare
Loading is a centered spinner everywhere (108 `CircularProgressIndicator`s); errors are a red raw message plus a `TextButton("Retry")` (`HomeScreen.kt:304-318`, `MechanicDashboardScreen.kt:200-209`); job-not-found has no way back (`MechanicJobDetailScreen.kt:158-161`). Empty states are mostly one grey line. Pull-to-refresh and the mechanic "No open jobs" state (with Create and Import buttons) are good. **Fix:** one shared `EmptyState(icon, title, body, action)` and `ErrorState(message, onRetry)` component; show human error text ("Can't reach the server. Check your signal.") instead of exception text; skeleton cards for list loading on Home and the dashboard.

### M7. Signature step is a typed name, small checkbox, small text
**Where:** `OwnerEstimateSection`, `JobEstimateSection.kt:279-303`.
The authorization line "I authorize this work up to $X" is `bodySmall` (12 sp) next to a standard checkbox; tapping the text does not toggle it. This is the legal moment of the flow. **Fix:** make the whole row tappable (`Modifier.toggleable`), body text at 16 sp, show the total in large type above the name field. A drawn signature is optional; the typed name is fine if it is presented clearly.

### M8. Section headers vary in size and weight
Section titles use `titleLarge` (Home), `titleMedium` Bold (Vehicle detail), `titleSmall` Bold (Job detail), and add-actions vary between "+ Add", "+ Add Log", "Find", "Scan old invoices", and filled tonal buttons. **Fix:** one `SectionHeader(title, action)` composable, one size (`titleMedium` SemiBold), action always a `TextButton` with an icon.

---

## Low

- **L1. Accessibility labels.** 25 icons have `contentDescription = null`. Most are decorative next to text (fine), but the badge on Messages (`HomeScreen.kt:448-460`) gives no count to TalkBack; add `Modifier.semantics { contentDescription = "Messages, $n unread" }`. Only one `semantics` modifier exists in the whole UI.
- **L2. Emoji and symbols as UI.** "⚠" in text (`VehicleDetailScreen.kt:712`), "✕" as a delete icon (`MechanicJobDetailScreen.kt:1002`). Use `Icons.Default.Warning` / `Icons.Default.Close` so size, color and screen reader labels are consistent.
- **L3. Odd leftover code in `VehicleCard`.** `Modifier.let { it }` and a Card nested inside a Box (`VehicleListScreen.kt:147-172`); harmless but shows the component was never refined. A simple `Surface(shape = CircleShape)` avatar is enough.
- **L4. Thumbnail / File List toggle** is two text buttons with a dot (`MechanicJobDetailScreen.kt:931-947`). Use a `SegmentedButton`, or drop the toggle and always show the grid.
- **L5. Progress slider plus Save button** (`ProgressSection`, `MechanicJobDetailScreen.kt:596-634`). Manual percent with a separate save is extra work for a mechanic; consider deriving progress from stage, or auto-save on release.
- **L6. Typography is stock.** Letter spacing 0.5 sp on body text is the Material default; fine, but with a brand font (H5) revisit sizes so body text is 16 sp on mechanic screens.

---

## Shop-floor usability (mechanics on phones)

The brief asked specifically about dirty hands, bright light and glanceability. Summary of what blocks that today:

| Need | Today | Target |
|---|---|---|
| Big targets | Many 11 to 14 sp text buttons, 28 dp delete | Primary actions full width, min 56 dp tall; nothing under 48 dp |
| Glanceable | Status in 11 sp grey/blue text, raw dates | Colored status chips, big totals and timer |
| Bright light | Amber 2.15:1, grey 2.56:1 text | All text 4.5:1 or better; consider 7:1 for status |
| Few steps | Estimate line entry is a long inline form | Bottom sheet, one field per row, saved jobs first |
| Forgiving | Instant photo delete, Remove next to approve | Confirm or Undo on every delete |

A "shop mode" is not needed as a separate setting; applying the targets above to `MechanicDashboardScreen`, `MechanicJobDetailScreen`, `JobEstimateSection` and `JobTimer` covers it.

---

## What already works

- **One theme, no hard-coded colors.** Every screen pulls from `MaterialTheme.colorScheme`; there are no `Color(0x...)` literals outside `AppTheme.kt`. That makes C1 and H5 a one-file change.
- **Stage tabs on job detail** (Check-in, Estimate, Invoice) with "Continue to ..." buttons give the job a clear path, and the screen opens on the stage the job is in.
- **Dangerous actions have confirmations** for vehicle, log, reminder and trip deletes, and job completion explains the lock clearly ("Yes, lock it" / "Keep editing").
- **Pull-to-refresh with stale-while-revalidate** on Home and the dashboard, and empty lists stay pullable.
- **Recalls card** is honest and useful (free repair, VIN caveat, bold "do not drive" warning).
- **Copy is plain and specific** in most hints ("Add each part as its own line", "Tap once the customer OKs this amount in person, by phone, or by text").
- **Labor Guide screen** is focused: two fields, one button, a big hours number, and "Start a job with this".

---

## Not covered / limits of this review

- No rendered screenshots; spacing and overflow on small phones (360 dp) and text at 200% font scale were not tested.
- Admin, Subscribe, Messaging, Reviews, Transfer and Settings screens were only scanned for patterns, not reviewed in depth.
- The web (wasmJs) build was not checked separately.
- Signatures: the app only has the typed-name approval in `OwnerEstimateSection`; no drawn-signature screen exists in the Kotlin UI.
