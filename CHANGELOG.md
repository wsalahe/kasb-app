# Changelog

## 1.2.62

- The memory board is the site's board. The deck comes from the server and is drawn exactly as it arrives, and a board opened in the browser is the board the phone shows, so the three-a-day limit is three boards a day in total rather than three on each surface. A claim carries the board's id, the site applies the same move and time guards, and a refusal is shown in its own words. A site that deals no boards still gets the old round-and-claim path.

## 1.2.15

- The debug-only session seed is gone. It existed so a capture run could put a token in place; the capture runs now sign in through the real login screen, so nothing carries a credential in the build any more.

## 1.2.14

- Surveys have their own screen, reached from its own tile on the home panel next to Offers. It shows survey cards and nothing else: no filters, no other networks, no ad slot, because the survey network's terms keep their offers apart from every other incentivised offer and forbid altering how they look. Tapping a card asks the server for a fresh signed link and opens the survey wall in the phone's browser.
- A version check that cannot run no longer locks the app. Offline at launch, a captive portal or a flaky moment now starts the app normally, while a minimum version the server actually named still enforces.

## 1.2.13

- The offers screen is one list: every offer from every live network. Each card carries the kind tag (survey, game, app or offer), the name, the network's own https thumbnail where it supplied one, the reward in the points and the cash the server states, a bonus badge when the network offers one, and an effort line with the time, the difficulty and the devices the site reports. The network's own words for what the offer asks are shown when it gives them.
- The order is the site's: Recommended for you (the default), Highest reward, Newest. Type and device are filters over the same list, also asked of the site, so the app never re-sorts or re-filters anything itself. The controls sit behind one collapsed row above the list that shows the current order and opens downward on a tap; the list opens on All kinds and Recommended.
- The tab row is gone and the home grid has one Offers entry.
- The home panel carries the same cash-out progress bar the site shows, from the server's minimum and the balance the app already receives.
- Payout methods now come from the site with a minimum and a fee of their own. The withdraw screen shows both before anything is sent and refuses an amount below that method's minimum. The app never works out a fee; it shows the site's percentage.
- Each card shows the offer's real name as the network publishes it, never a numbered placeholder and never the network's company name. A nameless offer shows a plain description of what it is instead.
- With nothing to show the list says so in the app's language, never a placeholder slot.

## 1.2.1

- Kasb checks the newest stable APK on launch and resume. Builds below the minimum must update before continuing.
- Sign-up now opens the Android date picker for date of birth. The selected date remains in the form after rotation, and the picker only allows dates that meet the minimum age.

## 1.2.0

- Added native Learn, FAQ, Terms, Privacy, and password-recovery screens.
