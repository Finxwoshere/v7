# NeoClient 1.3 (Fabric, Minecraft 1.21.11) - client-side only

## What's new in 1.3
- Freecam: smooth OR instant movement, smooth OR raw mouse (each with its own strength slider).
- Freelook rewrite: the game no longer thinks someone else is the camera, so your own movement is predicted
  normally (no more rubber-banding) and your player model is visible. 360 movement: Off / Smooth / Instant turn.
- Donut Tracker: hourly rate removed.
- Spotify: Client ID field can be focused, typed and pasted into (plus a Paste button).
- Keybind row on every module (click it, press a key; Backspace/Delete/right-click clears; Esc cancels).
- Animated menu: staggered card intro, hover lift, animated toggles/sliders, sliding selection highlight, panel slide.
- More options everywhere (lyric styles + karaoke + glow, Spotify marquee + equalizer, waypoint marker styles + pulse,
  cinematic bar size, tint intensity, zoom scroll, keystroke fade, 12/24h clock ...).
- Donation Alerts: animated scene when someone pays you (tiers at $100K / $1M / $10M / $100M), name shown,
  sounds, particles. Preview buttons in the module panel.
- Auction: pick any item, price and countdown; every payment you receive counts as a bid; live HUD card.
- Sounds: module on/off chimes, menu clicks, tiered payment jingles, auction bid/sold sounds.

## Updating an existing GitHub repo
Upload the whole `src` folder from this zip over your repo's `src` folder (same names are replaced), commit,
and download the new `neoclient-jar` artifact from the Actions tab (the jar WITHOUT "-sources").

## Payment detection
Payments are read from the server's chat lines ("X paid you $1M", "You received $1M from X", ...).
If your server words it differently, open Tools > Donation Alerts: the panel shows the last chat line containing a "$"
and what was matched. Send that line to the developer to add the pattern.
