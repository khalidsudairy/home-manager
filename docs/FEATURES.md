# Home Manager — Feature Plan

Status: **every feature in this plan is built in the web app** (works on sample data; connects to Supabase once set up, see [SUPABASE_SETUP.md](SUPABASE_SETUP.md)). Native iPhone/iPad (SwiftUI) and Android (Jetpack Compose) apps are under `native/`. Last updated 29 Nov 2026.

This is the source of truth for what the app does. When a decision changes, update this file in the same pull request.

The app is used in Saudi Arabia: money is in **SAR**, and Saudi terms (iqama, istimara, Fahas, ZATCA e-invoice QR) appear throughout.

---

## Platforms

- Web app first, then iPhone and Android apps.
- **Web:** Expo SDK 58 (React Native + Expo Router). State lives in a Zustand store saved on the device and synced with Supabase.
- **iPhone and iPad:** native SwiftUI app in `native/ios`, designed for Liquid Glass and Apple's current guidelines, adapting to every iPhone size, larger/foldable iPhones and iPad. Talks to Supabase with URLSession (no Supabase SDK), stores data locally with SwiftData, **no iCloud sync**.
- **Android:** native Kotlin + Jetpack Compose app in `native/android`, Material 3, adaptive for phones, foldables and tablets.
- **New structure, being designed (owner's decision, 30 Nov 2026, Linear PRO-81):** the Admin Home becomes an **Action Inbox**: short rows grouped Pay · Approve · Renew · Fix · Bills, one button each, a "This week" strip, and no big decorative cards. Admin tabs: Inbox · People · Money · House · More. Staff tabs: Today · Camera · Pantry · More. Details are in `ux-brief.md` and `design-brief.md`; the UI is designed next, then built on all three apps.
  - **Inbox look (owner's picks, 30 Nov 2026):** the most urgent item is one big card on top of a small stack, with the rest listed under "Up next". Swipe the card either way, or tap Later, to keep it for later: it comes back tomorrow, and a short "Undo" appears. Items kept for later fold into one line ("2 for later") that opens on tap. "Pay all due" shows only when two or more people are due. A group with more than 3 items folds into one row ("Renew · 4 papers"). The card and the list use the same action words. Empty state is one calm line, "Nothing needs you right now". Offline shows "Waiting to sync"; an item the other Admin already handled shows "Done by Sara" before it disappears. The accent colour stays as designed. The canvas and every round are in `ui-progress.md`.
  - **Every iOS screen size (owner's decision, 30 Nov 2026, Linear PRO-83):** the app must work on every iPhone, both screens of the iPhone Duo and iPad, following Apple's Human Interface Guidelines. The rules are in the design system's "Apple platforms and screen sizes" section:
    - One column on phones, with a 16 pt gutter below 390 pt wide and 20 pt otherwise.
    - Two columns from 600 pt wide (the iPhone Duo inner screen and iPad).
    - The main action shows without scrolling, even on the shortest screens: the older iPhone SE and the iPhone Duo outer screen.
    - Safe areas, Dynamic Type up to accessibility sizes, and the standard iOS tab bar.
    - Because Apple keeps tabs for places, not actions, the staff Camera is an ordinary tab, not a raised middle button.
    - iPhone stays in portrait; the iPhone Duo inner screen and iPad rotate.
    - The iPhone Duo point sizes are estimates from Apple's pixel counts and are checked in Xcode before building.
  - **iOS 27 style for tabs and icons (owner's decision, 30 Nov 2026, Linear PRO-83):**
    - **Tab bar:** a floating Liquid Glass capsule, as in iOS 27. Labels are one word and icons are filled. The selected tab is rose text on a soft grey capsule.
    - **Icons:** outline everywhere else, as Apple's guidelines say. The iOS app uses SF Symbols; the web and Android use our own matching set.
    - **Staff Camera:** iOS 27's "prominent" tab, so it stays visible when the bar shrinks.
    - **iPhone Duo outer screen:** the tabs and status bar sit in a rail at the side, as Apple's "Designing for iPhone Duo" page describes.
    - **iPhone Duo inner screen:** two equal columns, so the fold falls between them. On the Inbox, the decision card and This week sit on the left and the Up next list on the right.
    - **Narrow columns:** a row's button moves under its text.
  - **Staff Today (owner's pick, 30 Nov 2026):** option A, Checklist. Every task is a big tick circle with a progress bar, then Use soon, then the cash the worker holds.
  - **Pay sheet (owner's pick):** A, Payslip. **Approve purchase (owner's pick):** B, Facts first. **Staff Camera (owner's pick):** A, Viewfinder. **Staff Pantry (owner's pick, 1 Dec 2026):** C, Photo shelves: a kitchen switch, then each fridge, freezer and shelf as a grid of photo tiles with the quantity on the photo and an expiry bar. **Shopping list (owner's pick, 1 Dec 2026):** B, By aisle (Fresh, Dairy and eggs, Bakery, Dry goods, Drinks), with photos, a "You have …" warning, I'm going shopping, Done shopping and Log the receipt.
- **Redesign keeps today's depth (owner's decision, 1 Dec 2026):**
  - **People:** past employees stay, in a small "Past employees" section under the working staff. Their pay history, papers and clearance letter stay on their page.
  - **A person's page:** keeps every section it has today, each with its icon: Pay, Raises (with the salary chart), Loans and deductions, Benefits, Leave, Tasks and Papers.
  - **Money:** keeps Overview, Bills, Subscriptions, Cash and Stores, including recent expenses by store and by date with each store's icon, and the store page.
- **Kitchens in the pantry (owner's decision, 1 Dec 2026):**
  - **Kitchens:** a property can have several kitchens that the owner names, for example a Dirty kitchen and a Kitchenette at Home. Admins set them up in More › Kitchens.
  - **Spots:** each kitchen has its own spots (Fridge, Freezer, Shelves, Dry store, Drinks fridge, and more the owner adds).
  - **Items:** every item belongs to one kitchen and one spot, and has a photo taken by staff, a quantity and a best-before date. Quantity and expiry are shown first.
  - **Staff:** see the kitchens at the properties they work at.
  - Tracked in Linear PRO-84; builds on PRO-82.
- **Pantry expiry (owner's request, 30 Nov 2026, PRO-82):** best-before dates when restocking, a "Use soon" list (7 days), "Thrown away" to track waste, and an already-in-stock warning on the shopping list. Assumptions A1–A4 in `requirements.md`.
- **Work tracking (owner's decision):** every change, commit and roadmap item is tracked in Linear (Project O › Home Manager). See CLAUDE.md › Linear.
- **Same features everywhere (owner's decision):** the iPhone, iPad and Android apps get every feature the web app has, including photos and files. The web app is the reference; when a feature is added to the web, it is added to both phone apps too.
- **Store page (owner's decision):** tapping a store shows total spent, this month, average per visit, the last 6 months, VAT number, other spellings and recent expenses, with Edit. Same on web, iPhone and Android.
- **Arabic in the clearance letter (owner's decision):** the Arabic text uses the nationality in Arabic (e.g. "الجنسية الفلبينية", the English text says "of Filipino nationality") and the household's Arabic name, set in Settings › Account and sync. Unknown nationalities are shown as typed.
- **Server:** Supabase (accounts, database with row-level security, file storage, two server functions). Setup: [SUPABASE_SETUP.md](SUPABASE_SETUP.md). Contract shared by all apps: [DATA_MODEL.md](DATA_MODEL.md).

---

## Households, sign-in and rollout

- **Many households from day one.** Every record belongs to a household; households never see each other's data.
- **One login belongs to one household.** A worker employed by two families gets a separate login from each family.
- **Rollout:** the owner uses it alone first. Later, extended family and friends can sign up. Free, no billing for now.
- **Admins** sign in with email and password, with password reset by email.
- **No email confirmation (owner's decision):** new Admins can sign in straight after signing up.
- **Staff** sign in with a username and PIN that an Admin creates and can reset or remove.
- No text-message codes for now (cost per message and sender-name registration in Saudi Arabia).

## Build order

1. **Version 1 (preview built):** the base (household, properties, Admin sign-in, Arabic and English, Appearance) and Household staff core: profiles, length of service, salary paid/unpaid, raises with chart, deductions, loans, payment totals, extra benefits, iqama/passport/contract dates with reminders on Home, contract extensions, staff documents list.
2. **After the owner's OK:** everything else in this plan, in one go.

---

## Users, roles and properties

### Roles

| Role | Who | Can do |
|---|---|---|
| **Admin** | Any number of people the owner chooses (owner, wife, others) | Everything, including salaries, loans, documents and clearance letters |
| **Staff** | Driver, cook, nanny, housekeeper, gardener, etc. | Only staff features: report low or used-up items, log shopping with receipts, add expenses they paid, tick off their daily tasks, report problems with assets. Never sees salaries, loans, documents or other people's data |

### Properties

- The household can have several properties, e.g. **Home** and **Farm**. Admins add them.
- Every asset, expense, bill, maintenance job and inventory item belongs to one property.
- Admins switch between one property or **All properties**. Charts can compare properties.
- Each staff member **works at** one or more properties and only sees those properties' assets, tasks and inventory.
- Each staff member has one **main property**, set by an Admin. All their employment costs (salary, raises, loans, benefits) count toward that property only.

---

## App-wide features

### Appearance
Airbnb-style look. Each person picks one of 8 accent colors and System, Light or Dark mode in **Settings › Appearance**; the choice is saved to their account. Coral is the default. Details in [DESIGN.md](DESIGN.md).

### Languages
- Arabic and English for everyone, with full right-to-left layout for Arabic.
- Extra languages for staff (e.g. Urdu, Hindi, Tagalog, Bengali). Which ones: **to decide**.

### Auto-correct (Arabic and English)
- When someone saves free text, a small, low-cost Claude model (Haiku tier) fixes spelling in the background.
- Applies to: inventory and shopping items, expense notes, task notes, problem reports, store names.
- Never touches: people's names, ID / iqama / passport numbers, amounts, dates, the clearance letter.
- Keeps the language the person wrote in. Never translates.
- Matches text to existing records so there are no duplicates ("tomatos" → existing **Tomatoes** item; "panda supermarkt" → existing **Panda** store).
- The original text is always kept. Admins can see "Corrected from: …" and undo.
- Only those short text fields are sent to the AI, never salaries, documents or photos.
- Expected cost: well under $1 a month for a busy household.

### Document scanning (shared tool)
Built once and reused by every feature that needs documents. Each feature keeps its own documents section (staff papers live in Household staff, car papers in Assets, and so on).
- Scan with the phone camera: auto-crop, several pages per document.
- Upload existing photos or PDFs (the only option on the web).
- Each document keeps the real file (photo or PDF); tap a document to see it, open it full size or delete it.

### Photos and files (owner's request)
- **Assets:** add several photos (from the library or the camera). The first one is the cover shown on the asset card; swipe through them at the top of the asset page; make any photo the cover or remove it. Admins only.
- **People:** a profile photo for each staff member, set from Edit profile. It shows on the staff list, the profile, tasks and the calendar.
- **Asset files:** attach a photo or PDF to an asset document (warranty card, manual, receipt, istimara and so on).
- Files go to the household's private storage on Supabase. With sample data (no account), files up to 2 MB stay on this device only.
- Name, type (built-in and custom types), tags, optional expiry date with reminder.
- Search by name, type or linked person/asset.

### Reminders and notifications
Expiry dates, due bills, due maintenance, contract ends and custom reminders, by push notification (and email where useful).

**Phone reminder schedule (owner's decision, same on iPhone and Android):** at 9:00 on the phone, for Admins only, turned on in Settings.

| What | When |
|---|---|
| Iqama | 60, 30 and 7 days before expiry |
| Contract end | 60, 30 and 7 days before |
| Passport | 90, 60 and 30 days before expiry |
| Car papers (istimara, insurance, Fahas) and oil change | 30 and 7 days before, and on the day |
| Warranty end | 30 and 7 days before (no weekly reminder after it ends, since there is nothing to do) |
| Maintenance due | 14 days before, and on the day |
| Bills due | 7 days before, and on the day |
| Subscription renewals | 3 days before, and on the day |
| Unpaid salary | on the 25th of the month, then on the 1st |
| Anything overdue | once a week at 9:00, on the same weekday as the missed date, starting 7 days after it, until it is handled. An unpaid salary counts from the 1st of the next month. |

Things that depend on someone else acting (new problem reports, approvals, low stock, leave overlaps) need server push notifications, which come later.

### Activity log
Who added, changed or deleted what, and when. Admins only.

---

## 1. Household staff

People who work for the household: driver, cook, nanny, housekeeper, gardener, security, other.

- **Profiles:** name, photo, job type, nationality, phone, start date, status (working / left), properties they work at, main property.
- **Length of service:** years and months employed, from start date to today or to their last day. Used by the clearance letter.
- **Salary:** monthly salary in SAR; each month marked paid or unpaid, with payment date and method.
- **Salary paid up to (owner's decision):** when adding a worker, pick the last month already paid before using the app. Those months count as paid ("Paid before using the app" in the pay history) and never show as unpaid. For a worker who started before this month it defaults to last month; it can be changed or cleared ("Nothing paid yet"). Stored as `Staff.paidThrough` ("YYYY-MM").
- **Unpaid salaries on Home (owner's decision):** one card per person, not one per month, for example "Maria · 3 months unpaid · 7,500 SAR". The staff list shows one badge per person the same way.
- **Raises:** each raise with effective date and amount; chart of salary over the years.
- **Deductions:** one-off deductions with a reason.
- **Advances and loans:** amount, monthly installment taken from salary, remaining balance.
- **Payment totals:** per month, per year and lifetime.
- **Extra benefits:** plane tickets, medical insurance, medical bills, iqama fees and similar, with date and amount; counted in the person's total cost.
- **Iqama (residence permit):** number, expiry date, renewal-fee history, reminders (default 60, 30 and 7 days before), plus custom reminders.
- **Passport:** number, expiry date, reminders (default 90, 60 and 30 days before).
- **Vacations and leave:** annual, sick, emergency and unpaid leave; days taken and remaining. Default annual allowance follows the Saudi domestic worker rules, editable per worker. Admins enter leave.
- **Staff calendar:** month view of who is off when; warning when leaves overlap (e.g. "Driver and cook both off 12–15 Dec"). Iqama/passport expiries and contract ends also show.
- **Contracts:** start and end dates, time left, extensions (each with its new end date), reminder before end, copy of the signed contract.
- **Staff documents:** scan and store passports, iqamas, contracts, medical papers, etc., using the shared scanner. Admins only.
- **Clearance letter (مخالصة نهائية):**
  - Generated before a worker leaves: what was paid, what is still owed (salary, end-of-service amount, leave, return ticket, outstanding loans).
  - Must follow Saudi Arabia's **Domestic Workers Regulation** (not the general Labor Law). Check the current rules before building it, and have the final template reviewed by someone who knows them.
  - **Arabic and English side by side.**
  - Both sides **sign on the phone screen**; the app saves the signed PDF to the worker's documents.

---

## 2. Expenses

- **Who adds:** Admins and staff. Staff see only what they added.
- **Manual entry:** amount, date, store, category, property, who paid, payment method (cash, mada, credit card, Apple Pay, bank transfer), note.
- **Receipt scan:**
  1. First read the **ZATCA e-invoice QR code** (store name, VAT number, date, total, VAT) when present.
  2. Otherwise read the photo (OCR) for store, date and total.
  3. The person checks the filled form and saves.
- **Stores:** name, icon or logo, default category (e.g. Panda → Groceries). Scanned or typed stores link to an existing store automatically; new stores are added on the spot.
- **Categories:** groceries, utilities, maintenance, fuel, household supplies, dining, and custom categories.
- **House bills (Admins):** electricity, water, internet, mobile, gas, rent; due date, reminder, mark paid.
- **Cash for staff:** give a worker an amount (e.g. 1,000 SAR); their logged receipts are deducted; shows balance and top-ups.
- **Approval:** expenses added by staff wait for Admin approval before counting in totals.
- **Budgets:** monthly limit per category; warnings at 80% and when exceeded.
- **Duplicate check:** warn when the same receipt is logged twice (same QR, or same store, date and amount).
- **Links:** an expense can link to an asset (fuel → car), a worker (medical bill → nanny, counted in their cost) or a room.
- **Charts:**
  - spending by category and by month;
  - top stores with their icons;
  - who spent what;
  - per property;
  - bill history (e.g. electricity by month to spot summer peaks or leaks);
  - switch to include or exclude staff salaries.
- **Export:** monthly report as Excel or PDF.

---

## 3. Assets

Anything at a property worth tracking.

**Types** (custom types allowed): vehicles; house systems (water pump, water heater, water tank, generator, solar panels, gate motor, CCTV); appliances (AC units, fridge, washing machine, oven); electronics; valuables; the property itself (deed, home insurance).

**Every asset has:**
- name, photos (first photo is the cover), property and location (e.g. roof, kitchen, garden);
- brand, model, serial number;
- purchase date, price, store (linked to Expenses);
- warranty end date with reminder;
- status: working, needs repair, broken, sold or disposed of;
- documents (manual, receipt, warranty card) via the shared scanner;
- timeline of purchase, services and repairs;
- total cost of ownership (price + linked repairs, services, fuel);
- estimated current value that goes down over time.

**Vehicles also have:** plate number, VIN, istimara (registration) expiry, insurance company / policy / expiry, Fahas (vehicle inspection) expiry, all with reminders; mileage log; oil change due by km or months, whichever comes first; assigned driver (linked to Household staff); traffic fines and accidents.

**House systems and appliances also have:** specs (e.g. pump horsepower, tank liters, AC BTU); service schedule (e.g. clean tank every 6 months) that creates jobs in Maintenance; spare parts (e.g. filter 20×25×1 in) that go on the shopping list when low.

**Also:**
- **Staff problem reports:** a worker picks an asset, describes the problem and adds a photo; it becomes a repair job for an Admin. Staff never see costs.
- **QR stickers:** print a sticker per asset; scanning it opens that asset's page.

---

## 4. Maintenance and repairs

- Recurring jobs per asset or property (AC service, water tank cleaning, pest control) with due dates and reminders.
- One-off repairs, including those created from staff problem reports.
- Assigned service provider, cost (linked to Expenses), photos, notes.
- Full history per asset and per property.

## 5. Service providers

- Contacts: name, company, trade (plumber, electrician, AC, pest control…), phone, rating, notes.
- Jobs history and total spent per provider.

## 6. Staff daily tasks

- Checklists per worker, daily or weekly (e.g. cook's menu, driver's school runs).
- Staff tick tasks off in the app; Admins see what was done.

## 7. Inventory and shopping

- Stock levels per property.
- Staff report items running low or used up.
- Shopping list built from low items and asset spare parts.
- Purchases are logged through Expenses with receipts.
- More detail to be decided when we reach this feature.

---

## 8. Home projects

From the owner's Notion "Home Center" and "Future Home" pages.
- Projects such as landscaping, a house facelift, roof work or interior design.
- Budget vs. spent (linked to Expenses), contractors (linked to Service providers), quotes, timeline, photos and notes.

## Added from the owner's Notion

- **Subscriptions** (Expenses › bills): streaming, apps, memberships; renewal date, price, reminder.
- **House plans and drawings** (Assets › the property itself): AutoCAD and PDF drawings, original contracts.
- **Smart home devices** (Assets type): hubs and devices such as Aqara, Alexa and Home Assistant, with the app each uses.
- **Wishlist** (Assets): things to buy later, with links and expected price.

---

## Inventory: built now (owner's ideas 1–4)

- **Low level per item** ("low at", e.g. Pepsi low at 6 cans). Reaching it puts the item on the shopping list automatically, once.
- **Stock-check task** for a staff member (e.g. the cook's "Fridge and pantry check" every evening or the night before shopping). Ticking it opens a quick −/+ count of the tracked items.
- **"I'm going shopping"** button for Admins: asks the person who does stock checks at that property (else the cook) to count now.
- **"Last checked"** on the shopping list, e.g. "Stock checked 2 hours ago by Lakshmi" or "Stock not checked for 4 days".

## Later ideas (not in the first version)

- **Run-out prediction:** learn how fast items are used and add them to the list before they run low.
- **Receipts restock:** logged receipts add the bought items back into stock (needs line items from receipts).
- **Barcode scanning** in the phone apps to take one item off the count.
- **Fridge or pantry photo:** after the AI key is added, the AI counts items and updates stock.

- Staff request leave in the app; an Admin approves.
- Each worker can see their own payslip (undecided).

## Open questions

- Which extra languages staff need.
- When to set up the server (Supabase) and where to host the web app.
