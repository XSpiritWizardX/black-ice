# Black Ice online arena

Run from the repository root with Java 21 or newer.

    javac Main.java Arena.java Web.java
    java Web

Open http://localhost:10000 in two tabs. Create a room in one and join by
code in the other. Pick different names. Only the host can start. Move with
WASD or arrows, aim with the mouse, hold left click to shoot and use Escape
to leave. The gold ring identifies your skier. A host leaving ends the room.

With the server running on its default port, run node test-web.mjs with
Node 18+ to check the HTTP protocol across all five formats.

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
Use WASD, arrows, or the left touch stick to steer in eight directions. Hold
click to fire, P to pause, Enter to retry and Escape to return. Solo always
starts downhill to the south. The compass shows the current slope and gives
a 2.5-second warning before each random turn. Turns come sooner as distance grows. The bonus timer grants double damage for one run.
Use node test-solo.mjs to check solo logic and slope turns without a server.
For the Swing version, run javac Main.java Arena.java SlopeTest.java and then
java -ea SlopeTest from the repository root.
