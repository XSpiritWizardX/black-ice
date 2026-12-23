# Black Ice online arena

Run from the repository root with Java 21 or newer.

    javac Main.java Arena.java Web.java
    java Web

Open http://localhost:10000 in two tabs. Create a room in one and join by
code in the other. Pick different names. Only the host can start. Move with
WASD or arrows, aim with the mouse, hold left click to shoot and use Escape
to leave. The gold ring identifies your skier. A host leaving ends the room.

With the server running on its default port, run node test-web.mjs with
Node 18+ to check the HTTP protocol across all six formats.

## Render

Push the web files, Java changes, Dockerfile, .dockerignore and render.yaml
to the connected GitHub branch. In Render choose New > Blueprint, connect
XSpiritWizardX/black-ice, select that branch and apply the blueprint.
Open the resulting HTTPS URL and use Copy invite link to invite friends.

Use one instance. Rooms live in memory and disappear on restart or deploy.
The server uses a streaming HTTP response for snapshots and POST requests
for controls. No LAN port, database or Java installation on player devices
is required. Anyone with the room code can join before the match starts.
On phones, steer with the left stick and drag the right stick to aim and
fire. You can also press a target directly. In solo use Pause, Resume or
Retry. Leave exits either mode. Portrait and landscape are supported.
Run node test-phone.cjs against the local server with Playwright and
Chromium installed to check touch controls and layouts. Solo profiles, best runs, coins and upgrades are stored in localStorage.
Use A/D or arrows to steer, hold click to fire, P to pause, Enter to retry
and Escape to return. A completed rewarded ad grants double damage for one solo run.
Use node test-solo.mjs to smoke test the browser logic without a server.

## Choose a starting weapon

Select **Snowball** (balanced range, fast fire) or **Ice Scattergun** (three
short-range crystal shards, slower reload) on the main menu before starting
Solo Descent. Both are free, saved per player, and work on mobile and desktop.
Rapid Fire, Heavy Snow, Ice Darts and Snow Bombs still apply. Triple Shot adds
a three-way snowball volley or two extra scattergun shards at its usual interval.
Above rank five, it adds another pair of shards at increasingly frequent intervals.
Temporary Piercing Ice and Frost Burst pickups augment your selected starter
for ten active seconds without changing its spread, shot cadence, or Triple Shot.
Multiplayer remains unchanged.

## Solo weapon pickups

Ski over the ring marked **L** for Piercing Ice (faster, +1 damage, each
projectile pierces up to three foes) or **F** for Frost Burst (larger projectiles,
+1 damage, splash and freeze). Scattergun shots remain short-range volleys.
Each pickup lasts 10 seconds of active play; the HUD displays the starter and
its active enhancement. The newest pickup replaces the previous modifier.
Pickups do not affect permanent upgrades or multiplayer.

Run `node test-solo.mjs` for the browser checks. For desktop, compile
`javac Main.java Arena.java SoloWeaponTest.java` and run `java -ea SoloWeaponTest`.

## Solo boss campaign

Solo Descent includes eleven stages: the first boss arena at 10,000 meters,
then ten more at 2,500-meter intervals, ending at 35,000 m. The course,
ordinary enemies, and weather stop at each arena. Players move horizontally
while bosses remain on screen and alternate telegraphed shard fans, charges,
and falling ice. Damage starts at two lives (three for charges) and increases
with stage; health, attack frequency, concurrent bosses (1–4), and downhill
enemy difficulty scale with progression. Defeat every boss to collect eight
coins per kill plus a stage bonus of 100–600 coins and restore up to two lives.
After a brief clear screen, the descent resumes. Clearing stage 11 wins the
run; Retry starts a new campaign, retaining earned coins, upgrades and best
distance. Multiplayer remains unchanged.

## Solo snowfall

Snow gradually thickens with distance. Whiteouts are reserved for runs past
10,000 meters. Warnings begin just after each cleared arena, at 10,001 m and every 2,500 m thereafter.
A **WHITEOUT IN** countdown precedes each 3.5-second storm. The edges darken while the area immediately
around the skier stays visible. Weather changes visibility only, and its
timer stops while paused. Multiplayer weather is unchanged.

## Downhill Co-op (2–8 players)

Pick **Downhill Co-op** for a shared south-only run, or **Endless Waves**
for the original arena. Dodge trees and rocks as the snow scrolls past and
shoot the creatures chasing the group. Every coin adds to the same team
score. Heal, shield, rapid fire, double damage, and boost pickups help the
whole team. Every 250 meters, surviving to a checkpoint brings back fallen
connected skiers and earns the team three coins. The Devourer arrives every
500 meters. The run ends if everyone goes down. Team coins are a match
score and don't affect Solo saves or upgrades.

## Google H5 Games Ads (browser version)

The Render service reads `WEB_AD_PUB_ID` at runtime. Accept either
`pub-1234567890123456` or `ca-pub-1234567890123456` (replace with your actual
16-digit publisher ID). An absent or invalid ID leaves ads disabled; it
never inserts a placeholder ID. No rebuild of the Docker image is needed
when this variable changes, but Render must restart the service.

1. Add the publisher ID to Render > Black Ice > Environment.
2. In Google AdSense, add the actual live site, complete site verification,
   and obtain H5 Games Ads access. The HTML contains the AdSense verification
   meta tag and `/ads.txt` is automatically generated using the publisher ID.
   If you host under someone else's root domain, follow Google's subdomain
   ads.txt requirements or use a verified custom domain.
3. Configure the applicable privacy/consent settings in AdSense (including
   a Google-certified CMP where required), and publish a suitable privacy
   policy before serving real ads.
4. For development, open `/ad-test` on the game site to use official Google
   test ads with isolated local saves and no live impressions. Alternatively,
   set `WEB_AD_TEST_MODE=true` in Render and redeploy/restart,
   or run locally with this environment variable and your publisher ID.
   Google will use its official H5 test ads. Remove the flag or set it to
   `false` to allow live ad requests once the site and product are approved.
   Never click your live ads to test them.
5. On the live game, open the menu and select **Watch ad / 2x damage next run**.
   If an ad is available, confirm the reward prompt. Only Google's adViewed
   callback can grant the one-run bonus. Dismissal, no-fill, initialization
   failure, and ad blockers do not award anything or block normal play.

Google's H5 product manages ad availability and frequency; even approved
sites will not receive an ad for every placement. The status message and browser
console identify delayed initialization, no-fill and frequency limits separately.
If the Google test page works but live ads do not, double-check the site review
and invitation-only H5 product approval in AdSense. Ads are opted into at
the solo title screen, not during play or multiplayer. The desktop Swing
version does not request real web ads. Its existing demo is separate.

Local integration checks (without contacting Google):
```sh
node test-solo.mjs
node test-ads.mjs
node test-ads.mjs --test-mode
javac Main.java Arena.java Web.java WebAdTest.java
java -ea WebAdTest
WEB_AD_PUB_ID=pub-1234567890123456 WEB_AD_TEST_MODE=true java -ea WebAdTest
```

Official docs: https://developers.google.com/ad-placement/ and
https://support.google.com/adsense/answer/9959170.

## Public policies and player help

The menu links to four standalone, ad-free HTML documents at
`/privacy-policy`, `/data-policy`, `/rules`, and `/how-to-play`.
The data page offers export and confirmed deletion of the four Black Ice
local-storage keys only. These pages use no Google advertising or consent
tags; the in-game Privacy choices link opens Google's published message
when its API is available and otherwise links to the data controls.

Before enabling real ads, complete the account-side setup:
1. In AdSense > Privacy & messaging, edit the Black Ice site and add
   `https://black-ice-c0vv.onrender.com/privacy-policy` as the privacy policy URL.
   If serving on a custom domain, use that domain's policy URL instead.
2. Configure and publish Google's European regulations message (EEA, UK,
   Switzerland) and applicable US state regulations messages. Review
   Google's certified CMP requirements, applicable age/audience settings,
   ad technology provider list, and the privacy choices/opt-out links.
3. Verify the displayed consent experience for the affected regions using
   Google's preview tools, and complete site and H5 Games Ads review.
   Confirm the privacy policy matches actual hosting, advertising vendors,
   contact and retention practices. Publishing pages alone does not
   establish legal compliance or guarantee that Google will serve an ad.

Privacy support: dreamgridstudios.agent+support@gmail.com.
Official references: https://support.google.com/adsense/answer/10961370,
https://support.google.com/adsense/answer/1348695,
https://developers.google.com/funding-choices/fc-api-docs.

Run `node test-data.mjs` to exercise local save export and deletion without
contacting any ad service.

## Solo combat and progression balance

All ten upgrade types now have ten ranks. Existing saves are preserved.
Each rank costs approximately 1.5 times the previous rank, and Extra Health
starts at 40 coins. Base coin collection radius is 72 pixels, with 16 extra
pixels per Coin Magnet rank. Each five-lane course block has one guaranteed
coin, a chance of a second, and just one obstacle. Defeating an ordinary
monster grants one coin; defeating the Devourer grants eight. Solo starts
with two monsters, then spawns new monsters every 42–18 ticks depending on
distance, with a concurrent enemy target cap of 9–25 plus scripted bosses.
These adjustments are solo-only; competitive and cooperative multiplayer
retains its previous balance.
