# Home Manager — UX brief

> Phase 2 of `/uxui-workflow` (Linear PRO-81), 30 Nov 2026. It builds on `requirements.md`. **Status: draft, waiting for the owner's approval of the flows and screen inventory.**

## Chosen concept: Action Inbox, with a week strip and a camera button

**Idea:** the owner's Home is one short list of decisions to clear, not a dashboard. Under it, a thin **This week** strip shows what's coming. Staff get a **Today** screen and one **camera button** that turns a receipt into an expense and pantry stock. Staff, Money and House stay as places to browse.

**Mental model:**
- **Owner:** "The app tells me what needs me, and I clear it in minutes."
- **Staff:** "My day: tick my tasks, use what's expiring, log what I buy."

**Why it won** (vs. the other two concepts)
- **B · Household Calendar** (week and month agenda first). It lost because approvals, problem reports and cash have no date, so they felt bolted on. Busy weeks with 5 staff and 2 properties crowd the screen, and money is harder to see. Its best part, seeing what's coming, is kept as the **This week** strip.
- **C · Chat with the house** (staff and owner message the app; AI files everything). It lost because it needs the AI key, has a running cost, can misread messages (especially mixed languages), sends messages to an outside AI, and is the largest build across three apps. Its best part, logging by photo, is kept as the **camera button**, without AI for now.

**What changes from today's app**
- **Admin tabs:** Home · Staff · Expenses · Assets · More become **Inbox · People · Money · House · More**. Maintenance, service providers, projects and the pantry and shopping move under House.
- **Home's large decorative cards are removed.** Every row on the Inbox has one action.
- **Staff tabs:** Home · Expenses · Shopping · More become **Today · Pantry · More**, with a centre **camera** button.
- **New:** the pantry expiry features (best-before dates, Use soon, Thrown away, already-in-stock warning: assumptions A1–A4, PRO-82).

## 1. User journey map

| Stage | Goal | Actions | Thoughts and feelings | Pain points | Opportunities |
|---|---|---|---|---|---|
| **Set up (day 1)** | Get the household in | Create household, properties, staff (with "Salary paid up to"), invite spouse, staff logins | "Is this going to be a lot of typing?" | Many old papers and dates at once; the Inbox floods | A setup checklist; group Inbox items; "Salary paid up to" stops old unpaid months |
| **First week** | Trust it | Clear the Inbox daily, pay, approve the first staff purchases | "It caught the iqama I forgot" (relief) | Staff not using it yet; empty pantry | Staff Today is simple; first pantry count is a task for the cook |
| **Staff onboarding** | Staff log without help | Cook ticks tasks, counts the pantry, scans receipts | Staff: "Will I get it wrong?" | Language, small text, many steps | Big buttons, pictures, one camera button, Arabic or English |
| **Habit (daily)** | Govern in minutes | Open, clear 2–5 rows, glance at This week | "Done, nothing else needs me" (calm) | Rows that are only information, not action | Only actionable rows; "Later" to snooze |
| **Monthly** | Pay on time, see money | Payday from the 25th, bills, a look at Money | "Everyone's paid; groceries are up this month" | Paying 5 people one by one | "Pay all due" in one sheet |
| **Day 100** | Less waste, nothing slips | Use soon and Thrown away trend, papers renewed early | "We throw less food away" | Data entry fatigue | Restock from the receipt flow; reminders do the remembering |

## 2. User flows (core jobs)

### J1 · Clear the Inbox (owner) — key
1. Open the app and land on **Inbox**. The header says "4 things need you", with the property switcher.
2. Rows are grouped by kind, in this order: **Pay · Approve · Renew · Fix · Bills**. Each row has a title, one line of detail, and **one action button**.
3. Tap the action. A **sheet** opens with the details and a confirm. Confirm, and the row disappears with "Done".
4. When the list is empty: "All clear", with the **This week** strip below.

- **Snooze:** tap **Later** for tomorrow or next week, and the row hides until then.
- **Big groups:** when a group has more than 3 rows (for example "Renew · 6 papers"), it collapses into one row. Tap it to open a list of the same rows.
- **Look first:** tap a row (not the button) to open the full screen behind it, such as the person, the receipt or the asset.

If something fails:
- **Offline:** the action is saved and syncs later. The row shows "Waiting to sync".
- **Someone else got there first:** if the spouse already did it, the row disappears on sync with "Done by Sara".
- **A number is wrong:** fix it in the sheet before confirming, for example the amount or the date.

### J2 · Pay salaries (owner) — key
1. From the 25th, the Inbox shows **Pay** rows, one per person, for example "Maria · November · 2,500 SAR" or "Noor · 3 months unpaid · 5,400 SAR".
2. Tap **Pay**. The sheet shows the net amount with deductions and loan instalments listed, the method (bank, cash) and the date. Confirm.
3. Or tap **Pay all due** at the top of the group. One sheet lists everyone; untick anyone you're not paying, then confirm.

- **Another way in:** People › person › Pay tab › month.
- **Paid outside the app:** in the sheet, choose "Paid outside the app" and the month is just marked paid.
- **If it fails:** an amount that doesn't match the salary shows a warning but still allows it.

### J3 · Staff day: tasks (staff) — key
1. Open the app and land on **Today**: "Good morning, Lakshmi · Home".
2. Today's tasks, with big tick boxes. Tick one and it moves to "Done today".
3. A **stock-check** task opens the quick pantry count. Finishing the count ticks the task.

- **Unticking:** tap again to untick.
- **If it fails:** offline, ticks are saved and synced later.

### J4 · Pantry: use soon, restock, don't buy twice (staff and owner) — key
1. **Use soon** sits on Today: items expiring within 7 days, soonest first, for example "Milk · 2 · best before Tue". Each has **Used** and **Thrown away**.
2. **Restock:** from the camera flow (J5), or Pantry › item › **Add**. Enter the quantity and an optional best-before date (A1). Several packs can have different dates.
3. **Shopping list:** an item that's already in stock and not expiring shows "You have 2 · best before 4 Dec" (A4). Low items appear automatically.

- **Thrown away:** asks how many, so waste is tracked with its cost (A3).
- **No date:** the item never appears in Use soon.
- **Wrong count:** fix it with −/+ on the item, or the quick count.

### J5 · Log a purchase with the camera (staff) — key
1. Tap the centre **camera** button and point it at the receipt.
2. The **QR is read**: amount, date and store are filled in (ZATCA). Pick the property; the receipt photo is kept.
3. **Send.** It becomes a pending expense for approval, and staff cash goes down once it's approved.
4. **"Add to pantry?"** Pick items from the pantry list, with quantity and best-before. Skip is allowed.

- **No QR:** take a photo and type the amount.
- **Not a receipt:** the same button offers **Report a problem** (a photo and a sentence) and **Add photo to an item**.
- **Same receipt twice:** a duplicate warning. "Send anyway" is allowed.
- **If it fails:** the QR can't be read → type the amount. An upload fails → it's kept and retried.

### J6 · Papers and repairs (owner) — supporting
- **Renew:** Inbox row "Rahim · iqama · 21 days left" → **Renewed** → enter the new expiry date (and the number, if it changed). Done.
- **Fix:** Inbox row "Water pump · leaking · reported by Rahim" (with photo) → **Create repair job**. Optionally pick a provider. Later: **Mark done** with the cost, which can be added as an expense.
- **Bills:** Inbox row "Electricity · Farm · 279 SAR · due Thu" → **Mark paid**, which creates the expense.

## 3. Information architecture

**Admin (bottom tabs):**
1. **Inbox** (Home): groups Pay · Approve · Renew · Fix · Bills, then the This week strip.
2. **People:** the staff list. Profile tabs: Pay · Raises · Loans · Benefits · Leave · Tasks · Papers. Also the staff calendar and staff tasks.
3. **Money:** Overview (month total, by category, budgets) · Expenses · Bills · Subscriptions · Staff cash · Stores.
4. **House:** areas **Pantry and shopping · Assets · Maintenance · Service providers · Projects**.
5. **More:** Account and sync, Appearance, Language, Properties, Activity log, Preview as staff.

**Staff (bottom tabs):**
1. **Today:** tasks, Use soon, cash with me.
2. **Camera** (centre button): log purchase · report problem · add photo.
3. **Pantry:** stock · shopping list · quick count.
4. **More:** language, sign out.

**Global:** the property switcher in the header, which covers every tab. A **+** in the Admin header adds an expense, staff member, asset, task or report.

**Contextual:** everything else opens as a sheet over the current tab, so the user never loses their place.

## 4. Screen inventory

Key screens are marked **K**; supporting screens **S**.

| # | Screen | Who | Purpose / job | Primary action | Content (priority order) | States | Obvious at a glance | K/S |
|---|---|---|---|---|---|---|---|---|
| 1 | **Inbox** | Admin | See and clear what needs me (J1) | The action on each row | Count "N things need you"; groups Pay, Approve, Renew, Fix, Bills; This week strip | **Empty:** "All clear" + strip. **First time:** setup checklist instead. **Offline:** banner. **Loading:** row skeletons | How many decisions, and which is most urgent | K (hero) |
| 2 | Inbox group | Admin | Clear many of one kind (J1, J2) | "Pay all due" / per-row action | Rows of one kind, oldest first | Empty → back to Inbox | Total amount or count in the group | S |
| 3 | Pay sheet | Admin | Pay one or all (J2) | Confirm payment | Person(s), net amount, deductions, loan instalment, method, date | Error: amount mismatch warning | The net amount | K |
| 4 | Approve purchase sheet | Admin | Approve staff spending (J5) | Approve | Amount, store, property, who, receipt photo, duplicate warning | Rejected → "Reject" with reason | Amount and the receipt | K |
| 5 | Renew paper sheet | Admin | Keep papers valid (J6) | Save new date | Paper, person or vehicle, old expiry, new expiry, number | — | Days left | S |
| 6 | Repair job | Admin | Get it fixed (J6) | Create job / Mark done | Report photo and text, asset, provider, cost | Done → history | Status | S |
| 7 | People list | Admin | Find a person | Open person | Name, role, property, one status badge (unpaid / paper) | Empty → "Add staff" | Who has an issue | S |
| 8 | Person profile | Admin | Everything about one worker | Pay (bottom bar) | Header, length of service, stats; tabs | Left staff → clearance letter | Paid status, papers | S |
| 9 | Money overview | Admin | Where money goes | Add expense | Month total, by category, budgets, last 6 months, by property | Empty month | Over-budget categories | S |
| 10 | House | Admin | Browse the house | Open area | Areas with one status line each ("Pantry · 5 use soon", "Maintenance · 1 due") | — | Which area needs attention | S |
| 11 | **Pantry** | Both | Know stock and dates (J4) | Restock (Add) | Use soon, Low, All items (name, quantity, earliest best-before) | **Empty:** "Start with a count". **Never checked:** banner | What expires first, what's low | K |
| 12 | Shopping list | Both | Buy only what's needed (J4) | I'm going shopping / Check off | Items, already-have warnings, last checked | Empty: "Nothing to buy" | Already-have warnings | K |
| 13 | Quick count | Staff | Update stock fast (J3, J4) | Done | Items with −/+ | — | What changed | S |
| 14 | **Today** | Staff | My day (J3, J4) | Tick a task | Greeting and property; tasks; Use soon; cash with me | **No tasks:** "Nothing for today". **First time:** short how-to | What's left to do | K (staff hero) |
| 15 | Camera: log purchase | Staff | Log spending and restock (J5) | Send | Camera/QR → amount, store, property, photo → add to pantry | **No QR:** manual. **Upload error:** retry | The amount read from the QR | K |
| 16 | Report a problem | Staff | Get things fixed (J6) | Send report | Photo, what's wrong, which item | — | Sent | S |
| 17 | Restock / item sheet | Both | Add stock with dates (J4) | Save | Quantity, best-before (optional), unit | — | New total | S |
| 18 | This week (strip and full list) | Admin | See what's coming | Open item | Next 7 days: payday, papers, bills, maintenance, leave, use-soon count | Empty: "Quiet week" | The next thing | S |
| 19 | More / settings | Both | Settings | — | Account, appearance, language, properties, activity | — | — | S |

Screens that stay as they are: asset detail, document viewer, clearance letter, store page, bills and subscriptions detail, staff calendar.

## 5. Hero screen

**Inbox (Admin Home).** It carries the owner's core job: govern in minutes. It's also where the old Home failed ("overwhelming, with useless big cards"), so it should set the new design language: compact rows, one action per row, plenty of calm space, grouping, and a quiet "All clear".

**Second key screen: Today (staff Home).** It decides whether staff adopt the app. It's designed right after the Inbox, in the same language, with bigger touch targets.

## 6. UX principles

1. **Only what needs you.** If a row on the Inbox has no action, it doesn't belong there; it goes to This week or a browse screen.
2. **One tap to clear.** Every Inbox row has exactly one primary action, done in a sheet without leaving the Inbox.
3. **Staff screens are big, short and visual:** big buttons, few words, pictures and icons, and one camera button for anything they bring in.
4. **Say when, in words:** "in 3 days", "expired 2 days ago", "best before Tue", never a bare date alone.
5. **Money stays with Admins.** Staff screens never show salaries, loans, documents or other people's data.

**Voice and tone:**
- Plain and short, starting with the verb: "Pay Maria", "Approve 186 SAR", "Use soon".
- Arabic and English are equal; no jargon.
- SAR with Latin digits.
- Calm, never alarming: red only for overdue.

## Trace to requirements

- **Served:** every core job (J1–J6); pantry assumptions A1–A4; a calm Home; staff adoption (Today and the camera button); the governance and on-time pay goals.
- **Gap flagged:** the success metric "staff tick 80% or more of tasks" has nowhere to be seen. Proposal: a small **Team** line on People, for example "Tasks done this week: 86% · Pantry checked 2 days ago". Owner to decide.
- **Not served, by decision:** later ideas (push, Excel report, run-out prediction, restock from receipt line items, barcode, photo count, leave requests, payslips); account deletion (open question).
