# I Got Tired of Losing Travel Receipts — So I Built My Own Expense App

*How crumpled thermal paper and Friday expense-claim dread led me to build SpentFlow — an offline, encrypted Android app for life out of a carry-on.*

![SpentFlow Dashboard on an unfolded Samsung Galaxy Z Fold showing category breakdown, thumb-friendly navigation rail, and recent expenses](https://raw.githubusercontent.com/nicholasc69/ExpenseTracker/main/docs/screenshots/dashboard.png)
*SpentFlow on an unfolded Galaxy Z Fold — thumb-friendly navigation, quick SmartScan access, a clean category breakdown, and full-width recent expenses.*

## The Friday Afternoon Receipt Hunt

If you travel a lot for work, you probably know this exact feeling.

You get home after a busy week on the road, unzip your backpack, and empty your pockets onto the desk. Out come three boarding passes, two hotel keycards, a handful of foreign coins, and a crumpled pile of paper receipts.

Then the detective work begins.

The taxi receipt from Tuesday night has faded into a blank white slip. The dinner receipt from Wednesday isn't there at all — you remember telling yourself *"I'll take a photo of it when I get back to the hotel,"* and then you got pulled into emails and forgot. Half the receipts are in Euros, the rest are in Pounds or Dollars, none of them match the exact exchange rate on your credit card statement, and somewhere in the middle of all that, you still have to assemble a neat, itemized expense claim for finance.

Every single trip, I promised myself I'd stay on top of my receipts next time. And every single trip, life on the road got in the way.

After one too many lost receipts — and one too many Sunday afternoons spent reconstructing a week of travel from bank alerts — I decided to stop fighting the process and build something tailored to how business travel actually works.

That project became **SpentFlow**.

## The Real Problem Wasn't Tracking Expenses — It Was Friction

Before writing a single line of code, I asked myself an honest question: *Why did I keep forgetting to take photos of my receipts when my phone was literally in my hand?*

The answer was simple: **friction**.

When you've just finished a client dinner or you're hurrying toward a boarding gate, you don't have two minutes to wait for a slow web app to load, log in, pick a project code, type in the merchant name, convert the currency, and upload a photo over flaky airport Wi-Fi. If capturing a receipt takes more than a few seconds, you shove the paper into your pocket and move on — and that's how receipts disappear.

So I designed SpentFlow around one rule: **capture first, effortlessly, anywhere.**

- **Works completely offline.** Whether you're in an underground parking garage, on a flight, or roaming without data, you open the app, snap the receipt, and it reads the merchant, total, date, and currency right on your phone in a moment.
- **Handles real-world receipts.** Some receipts are faded thermal paper. Some are printed on both sides — itemized dinner on the front, card slip on the back. SpentFlow lets you snap multiple pages for a single expense and automatically enhances faded text so you don't have to squint and retype everything.
- **Cleans up after itself.** If you take a blurry photo and cancel out, it doesn't leave junk cluttering your camera roll or storage.

The difference was immediate. Taking a photo at the table went from a chore I put off to a three-second habit.

![SpentFlow SmartScan offline receipt capture screen](https://raw.githubusercontent.com/nicholasc69/ExpenseTracker/main/docs/screenshots/smartscan.png)
*SpentFlow SmartScan: snap front-and-back receipts right at the table, even without an internet connection.*

## Building for How Trips Actually Feel

Once capturing receipts became effortless, the next biggest headache showed up: **turning raw receipts into an actual claim.**

Anyone who travels internationally knows how quickly expenses turn messy. You're in Paris for three days, London for two, and your home currency is something else entirely. Spot exchange rates change daily, and finance teams have strict rules — like requiring a receipt for anything over $150.

So I built the workflow around **Trips** and **Reports**, not just a flat list of transactions:

- **Trips remember the details for you.** Type a city like Tokyo, Paris, or London, and the app automatically sets the local currency. Even better, you can lock in the exact exchange rate your bank or corporate card charged you for that trip — so the totals on your report match your statement instead of a rough guess.
- **Catching missing receipts early.** If I log a hotel stay or dinner over the $150 policy limit without attaching a photo, SpentFlow gently flags it right away — while the receipt is still sitting on the table in front of me, not two weeks later when finance rejects the claim.
- **From trip to finished claim in seconds.** When the trip wraps up, all those expenses roll straight into a clean, ready-to-submit PDF report — complete with totals in my home currency, category breakdowns, and neatly formatted receipt photos appended to the back — or a CSV file if accounting prefers a spreadsheet.

![SpentFlow Expenses screen showing multi-currency conversion and reimbursable badges](https://raw.githubusercontent.com/nicholasc69/ExpenseTracker/main/docs/screenshots/expenses.png)
*Every foreign expense automatically converts to your home currency, with receipts attached and reimbursable items clearly tagged.*

## Keeping Financial Life Truly Private

One thing that always bothered me about commercial expense apps was how much of my life they uploaded to someone else's servers — every restaurant, every hotel, every travel date, every flight.

Since I was building SpentFlow for myself first, I made privacy non-negotiable:

- **Everything stays on your device.** No account required, no forced cloud sync, no subscriptions.
- **Everything is encrypted at rest.** The database is locked with strong encryption, every receipt photo has its hidden GPS location data stripped out before being encrypted on disk, and backups require a passphrase you choose. Even when you're viewing a receipt thumbnail inside the app, it's decrypted only in memory — never saved back out as a plain image.

Ironically, adding that encryption gave me one of the funniest moments of the whole build: right after locking down all the receipt files, every receipt preview in the app went completely blank! The scanner could still read them and PDFs could still export them, yet the preview screen refused to show a single pixel. It turned out the image loader was trying to read the encrypted bytes straight off disk instead of routing through the app's in-memory decryptor. Tracking down that sneaky quirk and watching the encrypted previews pop back onto the screen was one of the most satisfying moments of the project.

## Learning by Actually Using It Every Day

The biggest surprise of building SpentFlow wasn't any single feature — it was how much better the app became once I started using it in real life instead of just looking at it on a computer screen.

Three moments really changed how the app looks and feels:

1. **The bright-airport test.** In a dim room at my desk, the light theme looked clean and minimal. Standing under bright airport lights, the pale grey text was way too hard to read. Darkening the typography and deepening the emerald accents immediately made the app feel sharper and more confident.
2. **Designing for a foldable phone.** I use a Samsung Galaxy Z Fold, and at first I assumed that unfolding the big inner screen meant I should cram two panes side-by-side everywhere. The first time I held it open in portrait mode, I realized how cramped that felt — cards were squished, buttons were tight, and I was stretching my thumb to the top corner just to switch tabs. Rethinking portrait mode for real hands — centering the navigation rail where your thumb naturally rests, putting the SmartScan button right at the top, giving the charts room to breathe, and letting recent expense cards stretch across the screen — transformed how pleasant the app felt to use.
3. **Keeping it fast and lean.** Replacing a bloated icon library with a hand-picked set of 41 icons and tuning the build kept the app lightweight, snappy, and effortless to iterate on right after a trip whenever a new travel annoyance popped up.

![SpentFlow Analytics screen with category breakdown, monthly spending chart, and top merchants](https://raw.githubusercontent.com/nicholasc69/ExpenseTracker/main/docs/screenshots/analytics.png)
*At-a-glance spending insights by category, month, and top merchant — tuned for crisp readability in the high-contrast light theme.*

## What Building My Own Solution Taught Me

I started SpentFlow for a very simple reason: I was tired of losing receipts and dreading expense claims.

Along the way, it reminded me why building software to scratch your own itch is so rewarding. You don't have to guess what users want when *you* are the tired traveler standing in a hotel lobby at 10 p.m. trying to log a taxi fare before you forget. Every small frustration you fix makes your own week noticeably lighter.

Now, when I land back home after a week on the road, there's no pocket-emptying ritual, no missing dinner slips, and no Friday afternoon scramble. The receipts are already snapped, encrypted, converted, and waiting — two taps away from a finished PDF claim.

I've made SpentFlow open source on GitHub — if you're comfortable building from source or want to customize it for your own travel workflow, you can grab the code here:

**Explore SpentFlow on GitHub:** [github.com/nicholasc69/ExpenseTracker](https://github.com/nicholasc69/ExpenseTracker)

---

*If you travel for work, how do you keep track of your receipts without losing your mind at the end of the month? I'd love to hear your workflow — or your worst lost-receipt story — in the comments.*
