# Home Manager — Requirements

> Written on 30 Nov 2026 for the UX/UI review (Linear PRO-81, `/uxui-workflow`). At the owner's request the interview was skipped: this comes from `docs/FEATURES.md`, `docs/DESIGN.md` and the owner's corrections on the framing. The app already exists on the web, iPhone and Android; this document frames how it should *work and feel*, not a rebuild from zero.

## Summary
Home Manager runs a Saudi household across one or more properties (e.g. Home and Farm): domestic staff, salaries and papers, expenses, assets and repairs, daily staff tasks, and the pantry and shopping. Staff do the daily logging; the head of the household governs, approves and pays on time. Arabic and English, on the web, iPhone/iPad and Android, sharing one private server.

## Problem framing
### Problem statement
A Saudi household head needs one place where **staff do the daily work in the app** (tasks, pantry, receipts) and **they only govern and pay on time**, because today it is spread across notes, chats, receipts and memory — so salaries and papers slip, cash is hard to account for, and **food is bought twice and expires unused**.

### Primary user snapshot
**The owner (Admin).** Runs a household with about 4–5 domestic workers (driver, cook, nanny, farm worker) across Home and Farm. Uses the app mostly on the phone, in short moments, in Arabic and English.
- **Jobs:** pay staff correctly and on time; keep iqama, passport, contract and car papers valid; see where money goes and approve spending; get repairs done; stop food waste.
- **Frustrations:** dates that slip; cash given to staff with no clear record; buying things already in the pantry; things expiring unused; screens that show a lot but say little (the current Home: "overwhelming, with useless big cards").
- **Worries:** staff seeing salaries or documents; getting the clearance letter wrong under the Domestic Workers Regulation.

### Key scenarios
1. **Payday.** From the 25th, the owner sees who is still unpaid and pays in one or two taps, with loans and deductions already worked out.
2. **A paper is about to expire.** A reminder for an iqama, istimara or insurance; the owner renews it and updates the date.
3. **The driver buys groceries with the household's cash.** He scans the receipt QR; the owner approves; his cash balance updates.
4. **The pantry.** The cook restocks and notes best-before dates; each day she sees what to use first; the shopping list warns "you already have 2, best before 4 Dec" before anything is bought twice; expired items are logged as thrown away.
5. **The farm pump breaks.** A worker reports it with a photo; it becomes a repair job with a service provider; the cost is logged.
6. **A worker leaves.** A clearance letter in English and Arabic, signed by both on the phone.

### How might we
- …make "what needs me today" obvious in seconds, with nothing decorative in the way?
- …make staff *want* to use the app for tasks and the pantry, because it's quicker than not using it?
- …make sure food is used before it expires and never bought twice?
- …let staff help with everything without ever seeing money?
- …keep two languages and several properties feeling simple, not doubled?

## Problem
- Salaries, iqama, passports, contracts and car papers are tracked from memory, so dates slip.
- Cash handed to staff and receipts are hard to reconcile.
- Food and household items are bought when they are already in stock, and expire unused.
- Repairs and recurring maintenance are forgotten until something breaks.
- In the current app, the **Home screen feels overwhelming**: large decorative cards with little information (owner feedback, 30 Nov 2026).

## Goals and success metrics
The owner's definition of success: **staff use the app for their tasks and the pantry; the owner governs and pays on time.**
- **Staff adoption:** staff tick their daily tasks in the app (proposed: 80% or more of tasks), the pantry is updated at least weekly, and purchases are logged the same day.
- **Governance:** the owner clears approvals, papers and reports in a few minutes a day.
- **On time:** no salary paid late; no paper expires by surprise.
- **Less waste:** expired pantry items are logged, and the number goes down month by month.

## Users
### Primary user
The owner (Admin), described above.
### Secondary users
- **Spouse and other Admins:** same rights as the owner; share the work.
- **Staff:** driver, cook, nanny, housekeeper, farm worker. They use their own phones, often mid-task (kitchen, car, farm). Some may read English or Arabic only partly.
### Roles and permissions
- **Admin:** everything, including salaries, loans, staff documents and clearance letters.
- **Staff:** only staff features at the properties they work at: daily tasks, pantry counts and restocks, shopping, logging purchases with receipts, reporting problems. Never salaries, loans, documents or other people's data.
### Context of use
Phone first, in short moments, in Saudi Arabia, in Arabic or English (right-to-left for Arabic). Staff use it standing up, with busy hands; the owner checks it between other things.

## Core jobs (ranked)
1. **Owner:** see what needs attention today and act on it (unpaid salaries, approvals, expiring papers, reports).
2. **Owner:** pay staff correctly and on time, with loans, deductions and benefits.
3. **Staff:** do and tick daily tasks; report problems.
4. **Staff (cook) and owner:** keep the pantry accurate and use food before it expires; shop only for what is needed.
5. **Staff and owner:** log and approve purchases; track staff cash.
6. **Owner:** keep papers and assets valid (iqama, passport, contract, istimara, insurance, Fahas, warranties) and repairs on schedule.

## Scope
### Must have
Everything already built and in `docs/FEATURES.md`: staff (profiles, pay, raises, loans, deductions, benefits, papers, leave, calendar, tasks, clearance letter), expenses (receipts and ZATCA QR, stores, bills, subscriptions, budgets, staff cash, approvals), assets (vehicles, systems, appliances, photos and files, QR stickers, problem reports), maintenance, service providers, home projects, inventory and shopping, several properties, Arabic and English, reminders.
### Should have (from this review)
- **A calmer Home:** only what needs action, compact, no decorative cards.
- **Pantry expiry tracking:** best-before dates when restocking, a "use soon" list, an already-in-stock warning on the shopping list, and logging what was thrown away (see assumptions A1–A4).
### Won't have (this version)
The items under "4 · Later ideas" in Linear and `docs/FEATURES.md`: server push notifications, Excel/PDF monthly report, run-out prediction, restock from receipts, barcode scanning, photo counting, staff leave requests, staff payslips.

## Content and data
- One private set of records per household. Admins create most of it; staff create tasks done, pantry counts, purchases and problem reports.
- **Sensitive:** salaries, loans, iqama and passport numbers and scans, clearance letters — Admins only.
- Photos and files are kept in private storage.
- The sample household in the app is invented.

## Platform and integrations
Web, iPhone/iPad (SwiftUI) and Android (Compose), the same features everywhere. Supabase server: sign-in, records, file storage, two server functions. Works offline and syncs. Receipt QR codes (ZATCA). Auto-correct with Claude Haiku once the key is added. Reminders on the phone.

## Constraints
- **Legal:** domestic workers fall under Saudi Arabia's Domestic Workers Regulation; the app never invents legal amounts (end-of-service, leave pay).
- **Language:** Arabic and English, right-to-left; Gregorian dates with Latin digits, Hijri for the iqama; money in SAR.
- **Design:** Airbnb-inspired, 8 accent colors, light and dark (`docs/DESIGN.md`).
- **Three apps:** every change must be made on the web, iPhone and Android.
- **Owner's time:** works mostly from the phone; decisions in short rounds.

## Brand and tone
- **Personality:** calm, trustworthy, warm, quick.
- **Must never feel:** like office HR software, a spreadsheet, or busy and decorative for its own sake.
- **References:** liked: Airbnb's clean, photo-led style (chosen earlier). Disliked: the current Home screen's big cards that say little.
- **Competitors:** none named.

## Lifecycle
- **Getting started:** create the household and its Arabic name, add properties, add staff (with "Salary paid up to"), invite the spouse as Admin, create staff logins.
- **Daily:** staff tick tasks, update the pantry, log purchases; the owner approves and checks Home.
- **Monthly:** payday from the 25th; bills; reminders before papers expire.
- **When a worker leaves:** clearance letter, then the login is removed.
- **Account and data deletion:** open question.

## Edge cases and states
- An empty household on day one; a worker with many unpaid months (shown as one line per person).
- Offline use, then sync; two Admins editing the same thing (the last edit wins).
- Staff working at several properties; Arabic names and nationalities.
- Expired papers; a staff login removed.
- Pantry items with no best-before date; partly used items; several packs with different dates.

## Assumptions (to sign off)
- **A1:** When restocking, staff can add a best-before date per pack or batch; it is optional for things that don't expire.
- **A2:** A "Use soon" list shows items expiring within the next 7 days, to the cook and on the owner's Home.
- **A3:** When something expires, staff mark it "thrown away", so waste and its cost are tracked.
- **A4:** The shopping list warns when an item is already in stock and not about to expire.
- **A5:** The success numbers above (80% of tasks, weekly pantry update) are proposals.

## Open questions
- Which extra languages staff need.
- Whether staff should see their own payslip.
- Where the web app will be hosted (Vercel is planned).
- Account and data deletion.

## Decision log
| Decision | Options considered | Chosen | Why |
|---|---|---|---|
| How to start the workflow | Full interview / build from the existing plan | Build from `docs/FEATURES.md` and `docs/DESIGN.md` | The owner asked to skip the interview; decisions already exist |
| Pantry expiry | Leave inventory as is / add expiry tracking | Add expiry tracking to the requirements | Owner: many items are bought and expire unused |
| What phase 2 covers | Whole app structure / Home only / one area | Whole app structure (navigation, Home, moving between staff, money and the house) | Biggest effect on daily use |
| Personality | Calm, trustworthy, warm, quick / premium minimal / own words | Calm, trustworthy, warm, quick | Fits the Airbnb style; the Home must lose its big decorative cards |
| Success | Proposed (dates and logging) / owner's own | Staff use it for tasks and pantry; owner governs and pays on time | Owner's words |
