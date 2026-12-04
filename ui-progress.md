# Home Manager — UI progress (uxui-workflow phase 3)

- **Canvas:** https://claude.ai/artifact/K1WsG7658LXoLBgZejRMuo (Claude Design, "Home Manager")
- **Design system:** https://claude.ai/artifact/4DhLbtyaE8pNhUz4KbChuX ("Home Manager design system"), installed on the canvas as `homemanager`; tokens copy in `design/system/tokens.json`
- **Brief:** `design-brief.md`; Linear PRO-81
- **Current round:** Round 5 · Supporting screens. Batch 1 is accepted and batch 2 is on the canvas. Still to do: update the design system with the patterns from both batches, then the closing "Approved screens" row. Next: Renew paper sheet, Repair job and Report a problem, This week, Quick count, More, Inbox group, then the "Approved screens" row.

## Rounds

| Round | Options | Pick | Why |
|---|---|---|---|
| 1 · Directions (Inbox) | A · Ledger, B · Deck, C · Command | **B · Deck** | One decision at a time. Owner added: cards can be tossed away (Tinder-style) to decide later, showing what's next |
| 2 · Variations of B | B1 · Focus (hierarchy), B2 · Toss (signature: swipe right does it, with Undo), B3 · Calm (craft: progress bar, Up next list) | **None** | Owner: "I like the original B, none of your 3 suggestions" |
| 2b · Original B + toss | B · Deck + toss (the Round 1 B exactly, made interactive: swipe the top card either way to keep it for later, the next card comes up; "For later" list with Bring back) | **B · Deck + toss** | Owner: "Yes" (30 Nov 2026) |

| 3 · Critique and fix | 14 issues found (5 must, 7 should, 2 small) | **Apply all, keep the colour** | Owner, 30 Nov 2026. Applied on "B · Deck + toss", plus new boards "B · Arabic · offline" and "B · Dark · done by Sara" |
| 4 · Lock the system | Home Manager design system: 39 colour tokens (light + dark), 17 text styles (English + Arabic), spacing, radii, sizes, shadows, 19 icons, 15 components + cover | **Done** | Owner: "Do it" (30 Nov 2026) |
| 5 · Staff Today (key) | A · Checklist (hierarchy: every task as a big tick row, progress bar), B · Next up (signature: one task at a time on a card, like the Inbox), C · Day plan (craft: times down the side, a Now line) | **A · Checklist** | Owner: "A" (30 Nov 2026) |
| 5 · Size check | Inbox and Today A on iPhone SE, 17 Pro Max, iPhone Duo outer (side rail) and inner (two columns) | **Done** | Main action on the first screen at every size; nothing spills sideways |
| 5 · Pay sheet (key) | A · Payslip (hierarchy: big net amount, salary − loan lines, segmented Cash/Bank), B · Slide to pay (signature: big method cards, slide to confirm), C · iOS list (craft: grouped rows like iOS Settings, loan details open in place) | **A · Payslip** | Owner: "A" (30 Nov 2026) |
| 5 · Approve purchase sheet (key) | A · Receipt first (the photo leads, tap to enlarge), B · Facts first (big amount, receipt thumbnail, payslip-style facts incl. QR check and category), C · Compare (duplicate check side by side with Saturday's receipt) | **B · Facts first** | Owner: "B" (30 Nov 2026) |
| 5 · Design system update | Sheet, SegmentedControl, DetailLines, PickerRow, Note added from the picked Pay and Approve sheets | **Done** | Keeps later screens consistent |
| 5 · Staff Camera (key) | A · Viewfinder (full camera, result sheet slides up), B · Three steps (scan, Home or Farm, send; big numbered cards), C · Camera and form (camera on top, the form fills in below) | **A · Viewfinder** | Owner: "A" (30 Nov 2026) |
| 5 · Staff Pantry (key) | A · Use soon, Low, All; B · By place; C · By date. All with a Restock sheet | **None** | Owner: "Let's do another versions": they need named kitchens (a property can have a dirty kitchen and a kitchenette, each with its own fridge and freezer), a photo per item, and quantity and expiry first |
| 5b · Staff Pantry, new round (key) | A · Kitchen and spots (kitchen chips, then Fridge / Freezer / Dry store sections, photo rows with big quantity and expiry chip), B · Use soon first (a strip of photo cards across every kitchen, then the kitchen lists), C · Photo shelves (kitchen switch, each spot as a grid of photo tiles with quantity badge and an expiry meter). All with an item sheet (photo, amount, best before, All used, Thrown away) and Restock. Plus the Kitchens setup screen (Admin, More) | **C · Photo shelves** | Owner: "C" (1 Dec 2026) |
| 5 · Shopping list (key) | A · Photo checklist (photo rows with big quantity, "You have …" warning, cart at the bottom), B · By aisle (Fresh, Dairy and eggs, Bakery, Dry goods, Drinks), C · Photo tiles (matches the Pantry shelves; ! on items you already have). All with I'm going shopping, Done shopping and Log the receipt, and an Add sheet that warns about what you have | **B · By aisle** | Owner: "B" (1 Dec 2026) |
| 5 · Design system update | PhotoTile, Stepper, ShoppingRow and the Pantry and shopping patterns (kitchens, item sheet, dates in words) | **Done** | Keeps later screens consistent |
| 5 · Supporting screens, batch 1 (one version each) | People (one badge per person), Person · Rahim (Pay, Papers, Tasks, Leave), Money (month total, 6 months, where it went, budgets), House (Pantry and shopping, Assets, Maintenance, Service providers, Projects, each with one status line) | Shown | Owner can ask for 3 versions of any of them |
| 5 · Supporting screens, batch 1, second pass | Owner asked for more depth, matching what the app has today. **People:** stat strip (payroll, working, unpaid), salary on each row, up to 2 badges, and a small **Past employees** section. **Person:** hero, stat strip, Pay button and 7 sections with icons: Pay (by year, totals), Raises (salary step chart), Loans (progress bars, deductions), Benefits, Leave (allowance bar), Tasks, Papers (iqama with Hijri date, passport, contract, clearance letter, staff login, documents). **Money:** 5 sections: Overview (month total, Include salaries, pending approval, Where it went by Category / Store / Person / Property, budgets, last 6 months, Recent by date or by store with store icons, export), Bills, Subscriptions, Cash, Stores. **Store page:** totals, 6 months, details, purchases | **Accepted** | Owner: "lets continue" (4 Dec 2026) |
| 5 · Supporting screens, batch 2 (one version each) | Checked against the current app first. **Renew sheet** (new date with +1 / +2 years, Hijri shown, optional cost and photo). **Inbox group** (Renew · 4 papers, Mark renewed with Undo). **This week** (next 7 days by day: pantry, maintenance, bills, subscriptions, leave). **Maintenance** (Due, Repairs, Reports, History; Create repair job / Dismiss on reports). **Repair job** (report photo and text, details, Call, Mark done with date, cost, note and "Also add as an expense", history). **Report a problem**, staff (photo, what's wrong, where, which item). **Stock check**, staff (per kitchen and spot, photos, − / +, low items go on the shopping list). **More** for Admin and for staff | Shown | Waiting for the owner's reaction |

### Round 3 fixes applied
1. Top card fits its content; the stack behind it shows clearly.
2. "Pay all due" only with 2+ people due; a full 44 pt button.
3. Toss = back tomorrow, with a 5-second Undo; "For later" folds into one line.
4. "+" in the header (Expense, Staff member, Asset, Task, Problem report).
5. Arabic (right-to-left, IBM Plex Sans Arabic, Latin digits) and dark boards.
6. Swipe hint under the card until the first toss.
7. Groups with more than 3 rows fold ("Renew · 4 papers"); tap Open to expand.
8. Same action words on the card and in the list.
9. Quiet "All clear": one line, This week moves up.
10. "Offline · 1 change waiting to sync" line; "Done by Sara" row state.
11. This week scrolls sideways, with "See all".
12. Visible keyboard focus outline.
13. Short row titles ("Panda · 186 SAR").
14. Accent kept (#C8324F, text #B8304A). All text pairs pass WCAG AA in light and dark (lowest 4.6:1).

## Notes
- Owner (30 Nov 2026): the app must fit every iOS size, including iPhone Duo, following Apple's guidelines (Linear PRO-83). The rules are in the design system's README.
- Owner (30 Nov 2026): follow the iOS 27 style for tabs and icons. The tab bar is a Liquid Glass capsule with filled icons, the selected tab is tint on a neutral capsule, and other icons are outline (SF Symbols on iOS). The staff Camera tab is the iOS 27 prominent tab. On the iPhone Duo outer screen, the tabs sit in a side rail. All Inbox and Today boards on the canvas use this.
- No design system is set for this account, so each direction uses its own look. The existing tokens (Coral accent, Figtree / IBM Plex Sans Arabic, radius 14) are in `docs/DESIGN.md`.
- Sample content is invented (Maria Santos, Rahim Uddin, Lakshmi Perera, Abdul Kareem; Home and Farm). "Today" is Monday 30 Nov 2026.
