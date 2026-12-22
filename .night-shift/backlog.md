# Backlog 2026-12-22 (value 1-5 · effort · risk)
Sources: 7 lenses. User-test lens skipped: the app can't run here (no emulator/KVM).

## Bugs and security first
- B1 [5·S·low] Finished / marked-as-watched items start at the middle or end; finished episodes stay in continue watching (LuminaViewModel 1799,1832,2494,2516; VodScreens 570; ContinueWatching 28)
- B2 [4·M·low] Episode resumed from Home/launcher has no next-episode card (LuminaViewModel 2569)
- B3 [3·S·low] Cancelled details/archive screen pops back (LuminaViewModel 2193,2352)
- B4 [4·S·low] Continue watching uses stale URL after provider password/address change (LuminaViewModel 2569)
- B5 [5·S·low] Same reminder rings twice (MainActivity 58, MatchReminderReceiver 177)
- B6 [4·S·low] Keyword reminders duplicate / come back after cancel (AutoReminders 90,141)
- B7 [4·M·med] Two auto reminders for one match from two sources (LuminaViewModel 2895,2979)
- B8 [4·M·med] Postponed/moved match still rings at old time (AutoReminders 125)
- B9 [4·M·med] Reminder cancelled on phone still rings on TV (LuminaViewModel 1467,1501)
- B10 [4·M·low] Match reminder tap doesn't open the match (LuminaViewModel 1721)
- B11 [3·S·low] Reminder bell does nothing when notifications are denied (LuminaAppShell 313)
- B12 [5·S·low] Goal alerts stop after looking at another day (LuminaViewModel 1137,2890)
- B13 [3·S·low] Football list shows the wrong day on quick taps (LuminaViewModel 2885)
- B14 [3·S·low] Match in progress vanishes at midnight (FootballApiClient 347)
- B15 [4·M·med] Failed provider guide wipes the guide (IptvCatalogRepository 462)
- B16 [4·S·low] Failed category request dumps all channels in "כללי" (XtreamClient 219)
- B17 [3·S·low] Short guide fetched but discarded (EpgMaps 30)
- B18 [5·S·med] Auto-reconnect plays behind the launcher / un-pauses (LuminaPlayerScreen 704, MultiView 533)
- B19 [4·S·low] Zap jumps to unrelated list after failover/resume (ZapNavigator, LuminaViewModel 3270,2569,2428)
- B20 [4·S·med] Channel drawer filters 14k on Main (PlayerOverlays 356)
- B21 [5·S·low] Frozen live stream has no watchdog; behind-live-window goes through slow retry
- B22 [2·S·low] Watch history matched without playlistId; short-guide cache not cleared on provider switch
- S1 [4·S·low] Guide parser hardening (limits, no DTD processing)
- S2 [4·S·low] Less in system logs
- S3 [3·S·low] Fuller redaction in crash reports
- S4 [3·S·low] Update download: check hash and HTTPS
- S5 [2·S·low] Size cap on network responses; OkHttp version in the catalog matches what ships
- S6 [3·S·med] Sign-out leaves local data behind
(Security details and items that need the owner are kept out of this public file.)

## Design
- D1 progress bars gap+dot · D2 heart on unwatched/watch-later chips · D3 spinner over pause button · D4 white on sapphire in VOD play buttons · D5 phone football cuts names · D6 crest initials unreadable · D7 phone "next" fragment · D8 home football card run-on · D9 TV live grid tall cards (behaviour change: needs care) · D10 phone hero empty for live · D11 thousands separators, English "Active" status

## Features (cap: a third)
- F1 [5·S·low] Zap banner shows now/next
- F2 [4·S·low] Drawer remembers its filter
- F3 [3·S·low] Sleep timer: until the programme ends
- F4 [5·S·med] Long-press OK = previous channel
- F5 [3·S·low] Audio offset per channel
- F6 [3·S·low] "Started: ..." banner on programme change
- F7 [4·M·med] Hide single channels
- F8 [3·M·low] Phone widget: next followed match

## Can't be verified here: own PR
- U1 Playback on the device: refresh-rate matching, buffer cap, decoder fallback, audio focus

## Moonshot
- M1 "הפסקה": zap away during ads/half-time and get brought back

## Second discovery (07:45)
- N1 [5·M·med] TV: details open while the remote still moves on the hidden screen behind
- N2 [5·S·low] Series page always offers season 1 episode 1 instead of continuing
- N3 [4·S·low] Category, view, sort and filters are lost on every tab change
- N4 [4·S·low] TV: football hub, channel picker and small dialogs open with nothing focused; matchday opens on the followed team
- N5 [3·S·low] The hold-OK hint is hidden on channels with a guide
- N6 [2·S·low] Zap banner without a guide shows an empty half
- N7 [3·S·low] Remember the channel chosen per league
- N8 [3·M·med] "My teams": next match a few days ahead
- P1 [4·S·low] Goal alert can't be reached with the TV remote
- P2 [4·M·med] Guide freezes "now" at the moment it was opened
- P3 [3·M·med] New provider saved and activated before its password is checked
- P4 [3·S·low] Expired subscription / empty list reported as success
- P5 [3·S·med] "Send to TV" leaves the phone playing
- P6 [3·S·low] Loops over all channels on Main: split-screen picker, guide live filter
- P7 [3·S·low] Movie/series search empty when the first matches are hidden
- P8 [3·S·low] Pressing save twice creates two providers
- P9 [2·S·low] Back from split screen should return to the channel

## Whole-night review and third discovery (11:40)
- R1 goal polling off screen · R2 broken guide end time · R3 hub refresh retries
- W1 bell cancels a reminder · W2 previous channel lost on replay/split · W3 cast keeps the provider connection · W4 split screen from a goal banner · W6-W8 small clean-up
- Q1 [4·S·low] Morning summary drifts to a wrong hour
- Q2 [4·S·low] Search repeats one programme per quality variant
- Q3 [3·S·low] Series page: no retry, English error
- Q4 [3·S·low] Editing a provider isn't checked before saving
- Q5 [2·S·low] Google sign-out without a question
- Q6 [2·S·low] Recording card shows no day; split screen while casting
- V1 [4·S·low] Off switches invisible · V2 "+2 חיים" wording · V3 shot-map names cut · V4 archive times reversed · V5 channel menu time cut
