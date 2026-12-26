# SR Black Reserve — Android app

Auto-trade control app for the SR Black Reserve bot.

* Pair with the bot: Telegram → 🤖 AUTO TRADE → 📲 ANDROID APP → enter the 8-digit code.
* 🔐 LOG IN: the user types their Quotex email + password in the app; the app logs in on Quotex's own page, on the user's own phone and network.
  The password goes only to Quotex; the app passes the session to the bot, which then auto-trades 24/7.

Build: every push builds a signed APK with GitHub Actions (Actions tab → artifact, and Releases on `main`).
Optional secrets for your own permanent signing key: `KEYSTORE_B64`, `KS_PASS`, `KS_ALIAS`
(without them a new key is generated each build, so users must uninstall before updating).
