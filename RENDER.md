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
and Escape to return. The bonus timer grants double damage for one run.
Use node test-solo.mjs to smoke test the browser logic without a server.

## Solo weapon pickups

Ski over the ring marked **L** for Ice Lance (pierces up to three enemies)
or **F** for Frost Bomb (splashes and slows enemies). Keep firing with the
same controls. Each pickup lasts 10 seconds of active play; the HUD counts
down and snowballs return automatically. Pickups don't affect permanent
upgrades, the south-only slope, or multiplayer.

Run `node test-solo.mjs` for the browser checks. For desktop, compile
`javac Main.java Arena.java SoloWeaponTest.java` and run `java -ea SoloWeaponTest`.

## Solo snowfall

Snow gradually thickens with distance. Whiteouts are reserved for runs past
10,000 meters. Warnings start at 10,001 m and repeat every 2,500 m.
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

### Optional Google rewarded ads (browser Solo)

Black Ice uses [AdSense H5 Games Ads](https://support.google.com/adsense/answer/1705831)
for the browser, not the native AdMob SDK. The main menu can offer an optional ad
for double damage on the next Solo run. Only Google's completed-view callback
grants it. No ad placements are called in a run or in multiplayer.

- Ads are off by default. Set `BLACK_ICE_GOOGLE_ADS_MODE=test` and
  `BLACK_ICE_GOOGLE_PUBLISHER=ca-pub-…` in a local or staging environment to
  use [Google test ads](https://developers.google.com/ad-placement/docs/test).
  Do not interact with live ads when testing.
- For site verification, set the publisher ID and leave the mode `off`. The
  server then serves the Google DIRECT line at `/ads.txt` without loading
  the SDK. Compare it with the line in the AdSense account.
- Before enabling live ads, obtain H5 Games Ads access and approval for the
  serving site in AdSense, publish the site's privacy disclosures, and configure
  Google Privacy & messaging or another compliant consent platform where needed.
  Review Google's publisher restrictions for the game's horror imagery.
- Once those prerequisites are in place, set the serving environment to
  `BLACK_ICE_GOOGLE_ADS_MODE=live` with the approved publisher ID. Set the mode back to
  `off` to disable the SDK and ad requests.
- When shipping a native mobile app later, use the appropriate Google Mobile
  Ads SDK and separate AdMob setup; this web change does not add a native app.
