# Home Manager — Design brief (for the UI phase)

> The handoff from `/uxui-workflow` phase 2 to phase 3 (Linear PRO-81), approved by the owner on 30 Nov 2026. It stands on its own; for depth, see `requirements.md` and `ux-brief.md`.

## The product
Home Manager runs a Saudi household across one or more properties (e.g. Home and Farm): domestic staff, salaries and papers, expenses, assets and repairs, daily staff tasks, and the pantry and shopping. It works in Arabic and English, on the web, iPhone/iPad and Android, all sharing one private server. The app is already built; this brief is for its **redesign**, starting with Home.

**Problem statement:** a Saudi household head needs one place where staff do the daily work in the app (tasks, pantry, receipts) and they only govern and pay on time, because today it is spread across notes, chats, receipts and memory. So salaries and papers slip, cash is hard to account for, and food is bought twice and expires unused.

## Primary user and context
- **Owner (Admin):** runs about 5 domestic workers (driver, cook, nanny, farm worker) across Home and Farm. Mostly on the phone, in short moments, in Arabic or English. Wants to govern in minutes a day and pay on time. Disliked the current Home: "overwhelming, with useless big cards".
- **Spouse:** also an Admin, with the same rights.
- **Staff:** use their own phones, standing, with busy hands, and may read English or Arabic only partly. They never see money (salaries, loans, documents).

## Chosen concept: Action Inbox
- **Owner:** Home is a short list of decisions, each with one button, then a thin **This week** strip. Staff, Money and House are places to browse.
- **Staff:** a **Today** screen and one centre **camera** button that turns a receipt into an expense and pantry stock.
- **Mental model, owner:** "The app tells me what needs me, and I clear it in minutes."
- **Mental model, staff:** "Tick my tasks, use what's expiring, log what I buy."

## Core flows (condensed)
1. **Clear the Inbox (owner):** "4 things need you". Groups appear in the order **Pay · Approve · Renew · Fix · Bills**.
   - Tap a row's button, a sheet opens, confirm, and the row disappears.
   - **Later** snoozes a row until tomorrow or next week.
   - A group with more than 3 rows folds into one ("Renew · 6 papers").
   - When it's empty: "All clear", plus the This week strip.
2. **Pay (owner):** "Maria · November · 2,500 SAR" → Pay → the sheet shows net pay after deductions and loan instalments, the method and the date → Confirm.
   - **Pay all due** pays everyone in one sheet.
   - "Paid outside the app" marks the month paid without a record.
3. **Staff tasks:** Today → big tick boxes. A stock-check task opens the quick pantry count.
4. **Pantry:**
   - Today shows **Use soon** (within 7 days) with Used and Thrown away buttons.
   - Restocking takes a quantity and an optional best-before date.
   - The shopping list warns "You have 2 · best before 4 Dec".
5. **Camera purchase (staff):**
   - Scan the receipt QR; amount, store and date fill in.
   - Choose the property and tap Send. It waits for the owner's approval.
   - Then: "Add to pantry?"
   - With no QR, take a photo and type the amount.
6. **Papers, repairs and bills (owner):** Renewed → new date. A problem report → Create repair job → Mark done with the cost. A bill → Mark paid.

Behaviour in every flow:
- Offline actions save and sync later ("Waiting to sync").
- An item another Admin already handled disappears ("Done by Sara").

## Navigation and screens, in journey order
- **Admin tabs:** **Inbox · People · Money · House · More**.
  - House holds Pantry and shopping, Assets, Maintenance, Service providers and Projects.
  - The property switcher sits in the header.
  - **+** in the header adds an expense, staff member, asset, task or report.
- **Staff tabs:** **Today · Camera (centre) · Pantry · More**.
- Details open as **sheets** over the current tab.

| Screen | Primary action | Content (priority order) | Key/Supporting |
|---|---|---|---|
| **Inbox** (Admin Home) | Each row's one button | Count; groups Pay, Approve, Renew, Fix, Bills; This week strip | **Key, hero** |
| Pay sheet | Confirm payment | Net amount, deductions, loan instalment, method, date | Key |
| Approve purchase sheet | Approve | Amount, receipt photo, store, property, who, duplicate warning | Key |
| Inbox group | Pay all due / row action | Rows of one kind with the total | Supporting |
| Renew paper sheet | Save new date | Paper, days left, new expiry | Supporting |
| **Today** (staff Home) | Tick a task | Greeting and property, tasks, Use soon, cash with me | **Key, second hero** |
| Camera: log purchase | Send | QR result (amount, store), property, photo, then Add to pantry | Key |
| Pantry | Restock | Use soon, Low, All (name, quantity, earliest best-before) | Key |
| Shopping list | I'm going shopping / Check off | Items, already-have warnings, last checked | Key |
| Quick count | Done | Items with −/+ | Supporting |
| People / Person profile | Pay | Name, role, one status badge; profile tabs | Supporting |
| Money overview | Add expense | Month total, by category, budgets, 6 months | Supporting |
| House | Open area | Areas with one status line each | Supporting |
| This week (full list) | Open item | The next 7 days of dated items | Supporting |
| Repair job, Report a problem, Restock sheet, More | Their one action | As named | Supporting |

## Design first
1. **Inbox, the Admin Home.** It carries the owner's main job and replaces the screen they disliked, so it sets the design language: compact rows, one action per row, calm space, grouping, and a quiet "All clear".
2. **Today, the staff Home,** in the same language with bigger touch targets.

## UX principles
1. **Only what needs you.** No Inbox row without an action; information goes to This week or a browse screen.
2. **One tap to clear.** Exactly one primary action per row, done in a sheet.
3. **Staff screens are big, short and visual:** big buttons, few words, icons and photos.
4. **Say when, in words:** "in 3 days", "expired 2 days ago", "best before Tue".
5. **Money stays with Admins.** Staff screens never show salaries, loans or documents.

**Voice:**
- Plain and short, starting with the verb: "Pay Maria", "Approve 186 SAR", "Use soon".
- Arabic and English are equal.
- SAR with Latin digits.
- Red only for overdue, never alarming.

## Brand and tone
- **Personality:** calm, trustworthy, warm, quick.
- **Must never feel:** like office HR software, a spreadsheet, or busy and decorative for its own sake. No big decorative cards.
- **References:** liked: Airbnb's clean, friendly, photo-led style (chosen earlier). Disliked: the current Home's large gradient cards that carry little information.
- **Competitors:** none named.
- **Existing brand (`docs/DESIGN.md`, tokens in `src/theme/tokens.ts`):**
  - **Accent:** 8 choices, Coral by default; status colours are separate from the accent.
  - **Neutrals:** white and near-black.
  - **Modes:** Light, Dark and System.
  - **Fonts:** Figtree for Latin text, IBM Plex Sans Arabic for Arabic.
  - **Radius:** 14 for cards and photos.
  - **Shadows:** only on things that float.

  The directions may keep these tokens and change layout, density and hierarchy, or propose changes to them.

## Platform, breakpoints, accessibility
- **Phone first:** iPhone at about 390 pt wide, and Android. The web app is used on phones, tablets and desktop. iPad and wide screens can show a list and its detail side by side.
- **Right-to-left Arabic:** every screen mirrors, with Arabic and Latin text mixed in one line (names, numbers).
- **Readable:** text meets WCAG AA contrast, works with larger text sizes, and colour is never the only signal.
- **Touch targets:** at least 44 pt, and at least 56 pt for staff primary buttons.
- **Labels:** screen-reader labels on every icon button.
- **Light and dark modes** on every screen.

## Must-haves vs. won't-haves
**Must have**
- The Inbox (grouped, one action per row, Later, Pay all due) and the This week strip.
- Staff Today with Use soon.
- The camera purchase flow, and the pantry with best-before, Use soon, Thrown away and the already-have warning.
- The People, Money and House browse screens.
- Arabic and English, light and dark, and the 8 accents.

**Won't have, so don't design them:**
- server push notifications
- Excel or PDF reports
- run-out prediction
- restock from receipt line items
- barcode scanning
- AI photo counting
- chat with the app
- staff leave requests
- staff payslips

**Not decided:** a small "Team" line on People ("Tasks done this week: 86% · Pantry checked 2 days ago"). The owner hasn't approved it, so don't design it unless asked.

## Sample content for designs
These are invented, never real records:
- **Household:** "Our Home", with the properties Home and Farm.
- **Staff:** Maria Santos (nanny), Rahim Uddin (driver), Lakshmi Perera (cook) and Abdul Kareem (farm worker).
- **Example rows:**
  - Pay Maria · November · 2,500 SAR
  - Approve Rahim's Panda receipt · 186 SAR
  - Rahim's iqama · 21 days left
  - Water pump leaking · Farm
  - Electricity · Farm · 279 SAR · due Thu
- **Use soon:** Milk · best before Tue; Yogurt · Wed.
