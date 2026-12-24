# Neo Radio — Instructions

Full instructions document for Neo Radio, as specified by Anthony (Ben Dejo)
on 2026-12-24. This document is the spec and the user manual in one. Every
feature below is its own individual button that can be turned off and on.
Nothing is bundled: turning one thing off never turns another thing off.

## The buttons (each one individual, on/off)

1. **Visualizer** — on/off. Winamp visualizations in the background,
   including on the lock screen.
2. **Random** — on/off, plus a Random button you can hit. Random cycling
   through every visualization system and preset, with randomized settings
   on whatever it lands on. Hitting Random jumps randomly between systems
   and presets right then. Blending between them is not required.
3. **Lyrics** — on/off. Lyrics always up, including on the lock screen.
   If there are no lyrics for a song, the app live-captions / listens to
   the audio and transcribes the lyrics itself.
4. **Beat response** — on/off. The app listens for the beat; the
   visualizations and lyrics go with the beat.
5. **Response lights** — on/off. Per-band lights with a proper frequency
   response: when the bass is bumping, the bass-side lights bump. Every
   band's lights show that band's level whether the band is turned up or
   down.
6. **EQ** — on/off. All bands actually work, real audible effect per band.
7. **Auto-tune (auto-EQ)** — on/off. Automatically tunes the EQ/response,
   with manual override. Turning auto-tune off leaves your manual bands
   as they are.
8. **Radio mode** — on/off. Real built-in radio (see Radio sources).
9. **Song identification** — on/off. In radio mode, identifies the song
   playing, Shazam-style, without needing to download the song. Shows
   song/artist and puts the lyrics up.
10. **Lock-screen display** — on/off. Visualizations, lyrics, and lights
    on the lock screen while music plays.
11. **Shuffle / Repeat / Queue / Favorites** — the library player controls
    (Walk Queue, favorites, search), each its own control.

## Visualizations

- Library: **AVS — every visualization ever made for it**, plus **MilkDrop**,
  plus whatever other Winamp visualization systems and presets were ever
  made. That they are different systems does not matter; they all live in
  one library.
- Random mode randomly goes between systems and presets and randomizes
  their settings. No blending required; hard jumps are fine.
- Visualizer button turns the whole visualizer on or off, in-app and on
  the lock screen.

## Lyrics

- Always there when the Lyrics button is on, in-app, radio mode, and lock
  screen.
- Source order: embedded/known lyrics first; if none, live captioning by
  listening to the audio (Gemini transcription).
- Translation is available through the Gemini AI features.

## EQ, lights, auto-tune

- Every band works. Lights show true per-band level regardless of band
  gain setting — turned down still shows, turned up still shows.
- Bass side lights bump when the bass bumps.
- Auto-tune tunes the response automatically; manual bands override it.

## Radio mode and sources

Everything works the same in radio mode as in library mode: visualizations,
random, lyrics, beat, lights, EQ, auto-tune, song identification.

Radio sources, each selectable:

1. **Built-in FM tuner** — only on devices with an FM chip enabled.
   Antenna: a wired headphone/aux cable plugged in is the antenna (the
   wire, ~75 cm–1.5 m, catches FM around 100 MHz). You do not have to
   wear the headphones; leave the cable hanging and listen through
   Bluetooth or the phone speaker where the device supports that routing.
2. **USB RTL-SDR dongle** — plugged into the phone via USB-OTG with its
   own antenna. Real FM with no headset and no built-in FM chip needed.
3. **rtl_tcp over Wi-Fi** — an RTL-SDR dongle on a PC/Raspberry Pi with
   its antenna where reception is best; the phone gets the radio over
   Wi-Fi.
4. **Internet radio streams** — labeled as streams, never passed off as FM.

Antenna facts, plain:
- Bluetooth cannot be the antenna. No wire, nothing for FM to land on.
  Bluetooth works as the audio output.
- Wi-Fi cannot be the antenna. Wi-Fi works carrying radio from a tuner
  elsewhere (rtl_tcp).
- A plain charging/power cable cannot be the antenna. The phone's FM
  tuner is wired to the headset jack, not the USB power lines. The USB
  port works with an RTL-SDR dongle instead.

## Song identification

- In radio mode, identifies what song is on, Shazam-style.
- Does not need to download the song.
- Shows song/artist, lyrics go up, everything else keeps working.

## AI features (Gemini)

- Gemini API enabled for the app (Firebase-backed, no-cost tier for most
  features): live lyric transcription, translation, AI DJ tools, song
  identification help.
- Max mode in the builder; every free AI feature/integration that can go
  on the app goes on it. Anything that asks for payment stops and gets
  reported — nothing is charged without Anthony's say-so.

## Backup and archive

- Whatever gets synced has a backup and archive first. Nothing syncs over
  the only copy; nothing is overwritten without an archived copy.
- APKs archived on GitHub: Tonypost949/neo-radio (both APK builds).
- Local archive with hashes: archive-2026-12-24/ in the Neo Radio folder.
- GitHub sync is additive only — existing repo contents are preserved.

## Install / test

- Install candidate: the new APK, 849,595 bytes,
  sha256 7c36941b9ba9b634f896793b9b09a4ff3c8b6ccaad855eb02c4d9573a6638c5c.
- Do not install v4.0-look-fix (74,561 bytes, superseded).
- Test: library loads and count, Walk Queue, play/pause/skip, knob on/off
  mutes with no volume change, lock/unlock with no volume jump, shuffle,
  repeat, each EQ band, background play, search, favorite persists,
  visualizer on/off, Random jumps systems, lyrics up, radio mode song ID.
- Screenshots preview to Anthony before any post. No post without his
  preview approval.

## Open gaps

- Which Google account owns the AI Studio neo-radio app (it sits under
  /u/1, not amd949609) — not yet established.
- What changed between v4.0-look-fix and the new APK, and why the size
  jumped — build note still owed.
- Install/test on a device not yet done; device pick is Anthony's.
- Duplicate-looking library folders (Ataka All Music x2, etc.) — track
  diff owed before any cleanup. Nothing deleted on a guess.
- FM on a given device depends on that device's FM chip being enabled;
  per-device check owed at install.
