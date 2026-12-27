# Changelog

## [4.35.0](https://github.com/eddyizm/tempus/releases/tag/v4.35.0) (2026-12-22)
## What's Changed
* Fix hardcoded Add new server label by @Flashlab2 in https://github.com/eddyizm/tempus/pull/1423
* fix #1381: read a Yamaha GetPositionInfo reply with unescaped ampersands by @RubenAgudo in https://github.com/eddyizm/tempus/pull/1384
* feat: Cover art cache by @eddyizm in https://github.com/eddyizm/tempus/pull/1397
* fix: search songs list cut off after a search with no results by @herrerad85 in https://github.com/eddyizm/tempus/pull/1407
* fix: deleted playlists stay on the library screen by @herrerad85 in https://github.com/eddyizm/tempus/pull/1429
* fix: cast keeps the next song on the public url after a wifi drop by @herrerad85 in https://github.com/eddyizm/tempus/pull/1433
* feat: add icons to bottom sheets menu by @MisterrChicken in https://github.com/eddyizm/tempus/pull/1399
* fix: no queue in android auto by @herrerad85 in https://github.com/eddyizm/tempus/pull/1406
* Add Dutch (nl) localization by @Flashlab2 in https://github.com/eddyizm/tempus/pull/1424
* feat: show current server information in settings by @staticdev in https://github.com/eddyizm/tempus/pull/1435
* White text in README logo when dark theme is active by @mikaeldui in https://github.com/eddyizm/tempus/pull/1450
* fix: auto-download-cover-art-regresion by @eddyizm in https://github.com/eddyizm/tempus/pull/1445
* refactor: move cast and upnp behind one playback output by @herrerad85 in https://github.com/eddyizm/tempus/pull/1451
* feat: add a devices sheet for choosing where music plays by @herrerad85 in https://github.com/eddyizm/tempus/pull/1452

## New Contributors
* @Flashlab2 made their first contribution in https://github.com/eddyizm/tempus/pull/1423
* @staticdev made their first contribution in https://github.com/eddyizm/tempus/pull/1435

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.34.0...v4.35.0

## [4.34.0](https://github.com/eddyizm/tempus/releases/tag/v4.34.0) (2026-12-09)
## What's Changed
* fix: mTLS certificate window does not appear by @tvillega in https://github.com/eddyizm/tempus/pull/1338
* chore(i18n): Update Japanese translation by @kou029w in https://github.com/eddyizm/tempus/pull/1368
* Pr 1323 by @tvillega in https://github.com/eddyizm/tempus/pull/1371
* fix: starred tracks and top songs disappearing from Home by @sewnie in https://github.com/eddyizm/tempus/pull/1289
* docs: add code style guidelines to CONTRIBUTING by @herrerad85 in https://github.com/eddyizm/tempus/pull/1385
* fix: keep settings sections open and stop them flashing by @sewnie in https://github.com/eddyizm/tempus/pull/1286
* fix: widget rebuilds its whole view every second while playing by @herrerad85 in https://github.com/eddyizm/tempus/pull/1354
* fix #1380: retry a UPnP renderer with the address behind a name by @RubenAgudo in https://github.com/eddyizm/tempus/pull/1383
* feat: artist sub on dir listing song by @tvillega in https://github.com/eddyizm/tempus/pull/1372
* feat: all songs section on library by @tvillega in https://github.com/eddyizm/tempus/pull/1374
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/1375
* fix: let the radio dialog scroll in landscape by @pLum0 in https://github.com/eddyizm/tempus/pull/1332
* fix: Make the track menu heart visible in dark mode by @mvanhorn in https://github.com/eddyizm/tempus/pull/1363
* fix: crash reopening a page after the server address switches by @herrerad85 in https://github.com/eddyizm/tempus/pull/1379
* fix: resume a broken stream where it stopped instead of from the start by @fabxyz in https://github.com/eddyizm/tempus/pull/1392
* fix: queue sync fails behind nginx on a long queue by @herrerad85 in https://github.com/eddyizm/tempus/pull/1395
* fix: Cast loads tracks with a real MIME type and streams downloaded tracks from the server by @karan in https://github.com/eddyizm/tempus/pull/1275

## New Contributors
* @RubenAgudo made their first contribution in https://github.com/eddyizm/tempus/pull/1383
* @fabxyz made their first contribution in https://github.com/eddyizm/tempus/pull/1392

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.33.0...v4.34.0

## [4.33.0](https://github.com/eddyizm/tempus/releases/tag/v4.33.0) (2026-11-26)
## What's Changed
* refactor: build the launcher shortcuts in one place by @pLum0 in https://github.com/eddyizm/tempus/pull/1328
* fix: repeat unavailable while casting over UPnP by @herrerad85 in https://github.com/eddyizm/tempus/pull/1324
* fix: Test button tests the values in the form by @karan in https://github.com/eddyizm/tempus/pull/1263
* fix: server unreachable dialog shows twice by @herrerad85 in https://github.com/eddyizm/tempus/pull/1335
* fix: Return seekable descriptor, Bypass ContentResolver loop & disabl… by @eddyizm in https://github.com/eddyizm/tempus/pull/1342
* fix: heart restarts a transcoded song by @herrerad85 in https://github.com/eddyizm/tempus/pull/1347
* feat: add "Download all" to the artist menu by @hexwreaker in https://github.com/eddyizm/tempus/pull/1262
* fix: apply server date offsets and keep the chosen song sort by @karan in https://github.com/eddyizm/tempus/pull/1274
* fix: go to login opens the login screen from any screen by @herrerad85 in https://github.com/eddyizm/tempus/pull/1334
* feat: add backups manager by @tvillega in https://github.com/eddyizm/tempus/pull/1336
* fix: playlist page shows another playlist's new name by @herrerad85 in https://github.com/eddyizm/tempus/pull/1340
* feat: report playback through the OpenSubsonic playbackReport extension by @sewnie in https://github.com/eddyizm/tempus/pull/1285
* fix: Transcoding mismatch by @eddyizm in https://github.com/eddyizm/tempus/pull/1243
* feat: playlists and albums as launcher shortcuts by @pLum0 in https://github.com/eddyizm/tempus/pull/1329
* feat: Auto download by @eddyizm in https://github.com/eddyizm/tempus/pull/1349
* fix: starred artist sync check floods the server by @herrerad85 in https://github.com/eddyizm/tempus/pull/1362
* fix: album art content provide security fix by @eddyizm in https://github.com/eddyizm/tempus/pull/1365

## New Contributors
* @sewnie made their first contribution in https://github.com/eddyizm/tempus/pull/1285

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.32.0...v4.33.0

## [4.32.0](https://github.com/eddyizm/tempus/releases/tag/v4.32.0) (2026-11-11)
## What's Changed
* fix: reduce seek bar height to prevent accidental clicks by @jaime-grj in https://github.com/eddyizm/tempus/pull/1256
* fix: launcher icon on API 24-25 by @karan in https://github.com/eddyizm/tempus/pull/1273
* fix: preserve lyrics when seeking playback by @mvanhorn in https://github.com/eddyizm/tempus/pull/1254
* fix: starred sync freezes and duplicate downloads (#1103) by @hexwreaker in https://github.com/eddyizm/tempus/pull/1261
* chore(i18n): Update Japanese translation by @kou029w in https://github.com/eddyizm/tempus/pull/1294
* feat: handle Google Assistant voice queries in Android Auto by @sinful1992 in https://github.com/eddyizm/tempus/pull/1214
* fix: poll scan status instead of re-triggering a scan by @sinful1992 in https://github.com/eddyizm/tempus/pull/1215
* docs: correct typo in language list documentation by @abobov in https://github.com/eddyizm/tempus/pull/1315
* fix: updated scheme, old tempo reference, to current tempus by @eddyizm in https://github.com/eddyizm/tempus/pull/1316
* fix: out of memory after switching between wifi and mobile data by @herrerad85 in https://github.com/eddyizm/tempus/pull/1283
* fix: crash on launch when offline with downloads queued by @herrerad85 in https://github.com/eddyizm/tempus/pull/1278
* fix: podcast resumed from continue listening plays as music by @herrerad85 in https://github.com/eddyizm/tempus/pull/1298
* fix: widget crash on oversized cover art by @herrerad85 in https://github.com/eddyizm/tempus/pull/1312
* fix: Reduce memory pressure when loading large playback queues by @eddyizm in https://github.com/eddyizm/tempus/pull/1265
* feat: export and import settings by @karan in https://github.com/eddyizm/tempus/pull/1276
* fix: address crashing on rotating dialogs and directory screens (#119… by @eddyizm in https://github.com/eddyizm/tempus/pull/1320
* fix: reconnect a stream that has slowed below real time by @BoiMat in https://github.com/eddyizm/tempus/pull/1238
* fix: player rating shows and rates the previous song by @herrerad85 in https://github.com/eddyizm/tempus/pull/1321

## New Contributors
* @mvanhorn made their first contribution in https://github.com/eddyizm/tempus/pull/1254
* @hexwreaker made their first contribution in https://github.com/eddyizm/tempus/pull/1261
* @abobov made their first contribution in https://github.com/eddyizm/tempus/pull/1315
* @BoiMat made their first contribution in https://github.com/eddyizm/tempus/pull/1238

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.31.0...v4.32.0

## [4.31.0](https://github.com/eddyizm/tempus/releases/tag/v4.31.0) (2026-10-25)
## What's Changed
* feat: first pass at generating a aab google play bundle release by @eddyizm in https://github.com/eddyizm/tempus/pull/1056
* chore(i18n): Update Japanese translation by @kou029w in https://github.com/eddyizm/tempus/pull/1216
* chore(i18n): complete Basque (eu) and Spanish (es-ES) translations by @planetryan in https://github.com/eddyizm/tempus/pull/1217
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/1219
* chore: Update CONTRIBUTING.md by @tvillega in https://github.com/eddyizm/tempus/pull/1227
* fix: internet radio when casting to Kodi over UPnP by @pLum0 in https://github.com/eddyizm/tempus/pull/1233
* feat: migrate artwork pager to glide-compose with adjacent preload by @sungoldsv in https://github.com/eddyizm/tempus/pull/1204
* fix: hand nothing to a UPnP renderer while paused by @pLum0 in https://github.com/eddyizm/tempus/pull/1235
* fix: arrive paused on the phone when casting to a UPnP renderer stops by @pLum0 in https://github.com/eddyizm/tempus/pull/1240
* fix: adjust album art corner radius in queue list by @jaime-grj in https://github.com/eddyizm/tempus/pull/1241
* fix: long-press sign-in stores the server address and id by @karan in https://github.com/eddyizm/tempus/pull/1176
* fix: move playback onto the reachable server address when the network changes by @herrerad85 in https://github.com/eddyizm/tempus/pull/1245
* feat: save queue by @MisterrChicken in https://github.com/eddyizm/tempus/pull/1248
* fix: casting while playing sends the track paused by @herrerad85 in https://github.com/eddyizm/tempus/pull/1251
* fix: Download sorting borked by @eddyizm in https://github.com/eddyizm/tempus/pull/1253

## New Contributors
* @MisterrChicken made their first contribution in https://github.com/eddyizm/tempus/pull/1248

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.30.0...v4.31.0

## [4.30.0](https://github.com/eddyizm/tempus/releases/tag/v4.30.0) (2026-10-16)
## What's Changed
* feat: custom HTTP headers per server by @karan in https://github.com/eddyizm/tempus/pull/1169
* refactor: remove null check for extras bundle by @tvillega in https://github.com/eddyizm/tempus/pull/1150
* chore(i18n): Update zh-TW translation by @IEEE-754 in https://github.com/eddyizm/tempus/pull/1139
* refactor: use newer method to set audio playback parameters by @tvillega in https://github.com/eddyizm/tempus/pull/1151
* chore: upgrade gradle to 9.8 by @tvillega in https://github.com/eddyizm/tempus/pull/1152
* feat: remove server dialog editor by @tvillega in https://github.com/eddyizm/tempus/pull/1180
* fix: changing the equalizer while paused no longer hangs the app by @herrerad85 in https://github.com/eddyizm/tempus/pull/1170
* feat: added fastscrollbar to download adapter by @eddyizm in https://github.com/eddyizm/tempus/pull/1198
* docs: expand the usage guide to cover shipped features by @herrerad85 in https://github.com/eddyizm/tempus/pull/1179
* feat: modern player queue sheet with summary and quick actions by @sungoldsv in https://github.com/eddyizm/tempus/pull/1181
* fix: Cleaning failed rows on STATE_FAILED and sweeping stale rows dur… by @eddyizm in https://github.com/eddyizm/tempus/pull/1200
* feat: control a UPnP renderer's volume from the phone by @herrerad85 in https://github.com/eddyizm/tempus/pull/1167
* fix: keep multi disc albums in disc order in the music folders screen by @herrerad85 in https://github.com/eddyizm/tempus/pull/1192
* fix: jump coverflow pager on far index changes by @sungoldsv in https://github.com/eddyizm/tempus/pull/1182
* fix: keep the last row of the artist page above the mini player by @herrerad85 in https://github.com/eddyizm/tempus/pull/1202
* chore(i18n): update Spanish (es-ES) translation by @jaime-grj in https://github.com/eddyizm/tempus/pull/1206
* fix: add options to disable UPnP and remote player functions by @X-4-dev in https://github.com/eddyizm/tempus/pull/1186
* feat: parametric equalizer that imports AutoEq profiles by @herrerad85 in https://github.com/eddyizm/tempus/pull/1207
* fix: keep a playlist's own cover inside the header box by @herrerad85 in https://github.com/eddyizm/tempus/pull/1211
* chore: update wording to match behavior by @eddyizm in https://github.com/eddyizm/tempus/pull/1212
* feat: update Privacy policy by @eddyizm in https://github.com/eddyizm/tempus/pull/1218

## New Contributors
* @karan made their first contribution in https://github.com/eddyizm/tempus/pull/1169
* @IEEE-754 made their first contribution in https://github.com/eddyizm/tempus/pull/1139
* @X-4-dev made their first contribution in https://github.com/eddyizm/tempus/pull/1186

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.29.0...v4.30.0

## [4.29.0](https://github.com/eddyizm/tempus/releases/tag/v4.29.0) (2026-10-08)
## What's Changed
* feat: add to queue/play next options for album page by @eddyizm in https://github.com/eddyizm/tempus/pull/1137
* fix: ask for notifications and local network access in one request by @herrerad85 in https://github.com/eddyizm/tempus/pull/1146
* feat: allow copying the title and artist in PlayerControllerFragment by @jaime-grj in https://github.com/eddyizm/tempus/pull/1134
* fix: clear cached playlists when you switch to another server by @herrerad85 in https://github.com/eddyizm/tempus/pull/1136
* fix: keep the first home card full size after rotating to landscape by @herrerad85 in https://github.com/eddyizm/tempus/pull/1138
* fix: load cover art through OkHttp by @paulbertoli94 in https://github.com/eddyizm/tempus/pull/1130
* feat: Resume playback where you left off, with a Continue listening section by @xsteadfastx in https://github.com/eddyizm/tempus/pull/1089
* feat: Add paired LAN remote playback using the original player by @gianlucaf81 in https://github.com/eddyizm/tempus/pull/1131
* feat: play to UPnP and DLNA renderers on the network by @herrerad85 in https://github.com/eddyizm/tempus/pull/1101
* fix: count a VPN as connected when a network sits under it by @herrerad85 in https://github.com/eddyizm/tempus/pull/1135
* fix: handle no args across all bottom sheet dialogs by @eddyizm in https://github.com/eddyizm/tempus/pull/1148
* fix: updates missing new actions by @eddyizm in https://github.com/eddyizm/tempus/pull/1155
* fix: hold the startup ping until the local network prompt is answered by @herrerad85 in https://github.com/eddyizm/tempus/pull/1159
* fix: restored artist click on album page by @eddyizm in https://github.com/eddyizm/tempus/pull/1156
* feat: add permissions manager by @tvillega in https://github.com/eddyizm/tempus/pull/1153
* fix: Uninitialized podcastEpisodesFull List by @eddyizm in https://github.com/eddyizm/tempus/pull/1162
* chore(i18n): went gangbusters and added all the missing translations for the new lan stuff' by @eddyizm in https://github.com/eddyizm/tempus/pull/1163
* fix: stop MissingTranslation from failing translation PRs by @herrerad85 in https://github.com/eddyizm/tempus/pull/1165

## New Contributors
* @paulbertoli94 made their first contribution in https://github.com/eddyizm/tempus/pull/1130
* @xsteadfastx made their first contribution in https://github.com/eddyizm/tempus/pull/1089
* @gianlucaf81 made their first contribution in https://github.com/eddyizm/tempus/pull/1131

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.28.0...v4.29.0

## [4.28.0](https://github.com/eddyizm/tempus/releases/tag/v4.28.0) (2026-10-01)
## What's Changed
* feat(android-auto): group multi-disc album tracks by @a-mcc in https://github.com/eddyizm/tempus/pull/1097
* fix: probe the local server address without switching onto it by @herrerad85 in https://github.com/eddyizm/tempus/pull/1098
* feat: Keep a playlist's downloads in sync with the server by @herrerad85 in https://github.com/eddyizm/tempus/pull/1105
* feat(i18n): add Swedish translation by @NickWick13 in https://github.com/eddyizm/tempus/pull/1116
* feat: update Russian localization by @ponfertato in https://github.com/eddyizm/tempus/pull/1091
* fix: hide access to equalizer when it's set to External or Default by @jaime-grj in https://github.com/eddyizm/tempus/pull/1119
* fix: highlight the last line of lyrics correctly by @jaime-grj in https://github.com/eddyizm/tempus/pull/1120
* fix: resolve some UI bugs by @jaime-grj in https://github.com/eddyizm/tempus/pull/1122
* fix: show server name in toolbar when there is only one library by @jaime-grj in https://github.com/eddyizm/tempus/pull/1123
* fix: give the album list page its own view model by @herrerad85 in https://github.com/eddyizm/tempus/pull/1124
* fix: keep the notification heart in step with a star made in the app by @herrerad85 in https://github.com/eddyizm/tempus/pull/1128
* chore(i18n): Update Japanese translation by @kou029w in https://github.com/eddyizm/tempus/pull/1129

## New Contributors
* @a-mcc made their first contribution in https://github.com/eddyizm/tempus/pull/1097
* @NickWick13 made their first contribution in https://github.com/eddyizm/tempus/pull/1116
* @ponfertato made their first contribution in https://github.com/eddyizm/tempus/pull/1091

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.27.0...v4.28.0

## [4.27.0](https://github.com/eddyizm/tempus/releases/tag/v4.27.0) (2026-09-19)
## What's Changed
* feat: Full screen playlist editor with a working drag handle by @herrerad85 in https://github.com/eddyizm/tempus/pull/1076
* fix: Repeat one restarts a transcoded track from the start after a seek by @herrerad85 in https://github.com/eddyizm/tempus/pull/1084
* fix: enqueued the Retrofit Call<ApiResponse> in requestPodcastEpisode… by @eddyizm in https://github.com/eddyizm/tempus/pull/1088
* fix: prevent startup crash on duplicate tracks in playback queue by @shkarlsson in https://github.com/eddyizm/tempus/pull/1085
* feat: Sort directories in lexicographical order and files by track number by @SteveMKII in https://github.com/eddyizm/tempus/pull/1086
* fix: Keep the favorite heart in step across every screen by @herrerad85 in https://github.com/eddyizm/tempus/pull/1095
* chore(i18n): Add Azerbaijani (az) translation by @jamalkamaladdin in https://github.com/eddyizm/tempus/pull/1090
* fix: expand now playing on media notification tap by @sungoldsv in https://github.com/eddyizm/tempus/pull/1051
* fix: add the az locale to nine lint baseline entries by @herrerad85 in https://github.com/eddyizm/tempus/pull/1096
* chore(i18n): Update Japanese translation by @kou029w in https://github.com/eddyizm/tempus/pull/1087

## New Contributors
* @SteveMKII made their first contribution in https://github.com/eddyizm/tempus/pull/1086
* @jamalkamaladdin made their first contribution in https://github.com/eddyizm/tempus/pull/1090

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.26.8...v4.27.0

## [4.26.8](https://github.com/eddyizm/tempus/releases/tag/v4.26.8) (2026-09-10)
## What's Changed
* fix: treat a refused playlist add, remove or delete as a failure by @herrerad85 in https://github.com/eddyizm/tempus/pull/1066
* fix: no search result placeholder never goes away after triggered by @tvillega in https://github.com/eddyizm/tempus/pull/1078
* fix: Sort downloads by album artist so compilations stay together by @herrerad85 in https://github.com/eddyizm/tempus/pull/1063
* fix: dark theme not applying when app in polish lang by @tvillega in https://github.com/eddyizm/tempus/pull/1079
* fix: crash when login fails by @tvillega in https://github.com/eddyizm/tempus/pull/1080
* fix: view swaps from callbacks crash the app when activity is suspended by @tvillega in https://github.com/eddyizm/tempus/pull/1081
* feat: apply playlist sort preference to playlist chooser dialog by @shkarlsson in https://github.com/eddyizm/tempus/pull/1062


**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.26.1...v4.27.8

## [4.26.1](https://github.com/eddyizm/tempus/releases/tag/v4.26.1) (2026-09-02)
## What's Changed
* fix: stop a playlist edit forcing the playlist public by @herrerad85 in https://github.com/eddyizm/tempus/pull/1029
* feat: add no search result placeholder by @tvillega in https://github.com/eddyizm/tempus/pull/1035
* fix: guard against a null created date when sorting new releases by @Pulut in https://github.com/eddyizm/tempus/pull/1037
* docs: fix typos documention -> documentation, completly -> completely by @vaibhav8a in https://github.com/eddyizm/tempus/pull/1042
* fix: make the notification previous button restart the song like the app does by @herrerad85 in https://github.com/eddyizm/tempus/pull/1038
* fix: make saving a playlist edit replace its contents instead of appending by @herrerad85 in https://github.com/eddyizm/tempus/pull/1041
* feat: Increase song/image cache size by @eddyizm in https://github.com/eddyizm/tempus/pull/1039
* feat: Add Cover Flow/Carousel to player by @sungoldsv in https://github.com/eddyizm/tempus/pull/1026
* feat: darker than darkness theme by @tvillega in https://github.com/eddyizm/tempus/pull/1031
* refactor: move crash landing to its own package by @tvillega in https://github.com/eddyizm/tempus/pull/1050
* chore: bumped version, added new translations to address lint errors by @eddyizm in https://github.com/eddyizm/tempus/pull/1052
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/1053
* fix: keep the playlist when you download one song from it by @herrerad85 in https://github.com/eddyizm/tempus/pull/1054
* fix: come back to the song you paused, at the position you paused it by @herrerad85 in https://github.com/eddyizm/tempus/pull/1055
* feat: explicit accent color on player view by @tvillega in https://github.com/eddyizm/tempus/pull/1057
* fix: flashback card not following theme directive by @tvillega in https://github.com/eddyizm/tempus/pull/1060
* fix: search bar not following theme directive by @tvillega in https://github.com/eddyizm/tempus/pull/1058
* docs: update the usage guide for four user visible changes by @herrerad85 in https://github.com/eddyizm/tempus/pull/1059

## New Contributors
* @Pulut made their first contribution in https://github.com/eddyizm/tempus/pull/1037
* @vaibhav8a made their first contribution in https://github.com/eddyizm/tempus/pull/1042
* @sungoldsv made their first contribution in https://github.com/eddyizm/tempus/pull/1026

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.25.5...v4.26.1

## [4.25.5](https://github.com/eddyizm/tempus/releases/tag/v4.25.5) (2026-08-23)
## What's Changed
* fix: login activity add header by @tvillega in https://github.com/eddyizm/tempus/pull/1015
* fix: access local network not declared in manifest by @tvillega in https://github.com/eddyizm/tempus/pull/1024
* fix: keep a blank release type out of the artist page sections by @herrerad85 in https://github.com/eddyizm/tempus/pull/1023
* fix: Virtualize the internet-radio list to stop OOM on large station  (#308) by @eddyizm in https://github.com/eddyizm/tempus/pull/1020
* fix: stop the player holding itself open after the app is closed by @herrerad85 in https://github.com/eddyizm/tempus/pull/1019

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.25.0...v4.25.5

## [4.25.0](https://github.com/eddyizm/tempus/releases/tag/v4.25.0) (2026-08-22)
## What's Changed
* feat: add login activity by @tvillega in https://github.com/eddyizm/tempus/pull/949
* fix: podcast crash when missing field by @tvillega in https://github.com/eddyizm/tempus/pull/975
* Fix for #927 [CRASH] - Attempt to invoke getParcelable on null object reference by @terranprog in https://github.com/eddyizm/tempus/pull/976
* Feat: artist add to playlist (#91) by @eddyizm in https://github.com/eddyizm/tempus/pull/979
* chore: update sdk and permissions by @tvillega in https://github.com/eddyizm/tempus/pull/986
* Feat/subsonic tests by @eddyizm in https://github.com/eddyizm/tempus/pull/985
* fix: keep the play queue resolving after a wifi to cellular handover by @herrerad85 in https://github.com/eddyizm/tempus/pull/987
* fix: show the real song length when the server performs the transcode by @herrerad85 in https://github.com/eddyizm/tempus/pull/988
* feat: add more theming options by @tvillega in https://github.com/eddyizm/tempus/pull/990
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/992
* UI/artist page options by @eddyizm in https://github.com/eddyizm/tempus/pull/994
* chore(i18n): Update Spanish (es-ES) translation by @jaime-grj in https://github.com/eddyizm/tempus/pull/995
* fix: restore equalizer action by @eddyizm in https://github.com/eddyizm/tempus/pull/1000
* refactor: stabilize login activity by @tvillega in https://github.com/eddyizm/tempus/pull/991
* refactor: moved to new namespace, from cappielloantonio/tempo to eddy… by @eddyizm in https://github.com/eddyizm/tempus/pull/998
* fix: Resolve bugs when displaying audio codec and quality by @jaime-grj in https://github.com/eddyizm/tempus/pull/1003
* feat: Add search functionality for Settings by @jaime-grj in https://github.com/eddyizm/tempus/pull/1005
* Switch music library from the toolbar and see which one you are in by @herrerad85 in https://github.com/eddyizm/tempus/pull/1006
* Add a canWrite check to external storage before trying to use it by @sam-jeffery in https://github.com/eddyizm/tempus/pull/1004
* feat: add color picker for accent color by @eddyizm in https://github.com/eddyizm/tempus/pull/1009
* feat: show 20 playlists in home view (#1010) by @eddyizm in https://github.com/eddyizm/tempus/pull/1011
* fix: tell the user a playlist is empty instead of a dead Play button by @herrerad85 in https://github.com/eddyizm/tempus/pull/1012

## New Contributors
* @terranprog made their first contribution in https://github.com/eddyizm/tempus/pull/976
* @sam-jeffery made their first contribution in https://github.com/eddyizm/tempus/pull/1004

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.24.0...v4.25.0

## [4.24.0](https://github.com/eddyizm/tempus/releases/tag/v4.24.0) (2026-08-15)
## What's Changed
* fix: add Basque (eu) to locale_config.xml by @planetryan in https://github.com/eddyizm/tempus/pull/960
* feat: add a music library switcher so browsing and search can be scoped to one library by @herrerad85 in https://github.com/eddyizm/tempus/pull/951
* Fix a crash when the server reports no playlists by @herrerad85 in https://github.com/eddyizm/tempus/pull/965
* fix: guard app bar offset listeners against a null view binding by @herrerad85 in https://github.com/eddyizm/tempus/pull/968
* Add Japanese language support by @kou029w in https://github.com/eddyizm/tempus/pull/973
* build: pin the FFmpeg source to a commit in bin/build.sh by @herrerad85 in https://github.com/eddyizm/tempus/pull/978

## New Contributors
* @kou029w made their first contribution in https://github.com/eddyizm/tempus/pull/973

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.23.2...v4.24.0

## [4.23.2](https://github.com/eddyizm/tempus/releases/tag/v4.23.2) (2026-08-04)
* fix: stop the 4.23 upgrade wiping downloads, and restore them for users already hit (#961)

## [4.23.1](https://github.com/eddyizm/tempus/releases/tag/v4.23.1) (2026-08-02)
* fix: crashing on start up on update from 4.22.2 (NullPointerException in Subsonic.java) (#953) \ (#954)

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.22.2...v4.23.1

## [4.23.0](https://github.com/eddyizm/tempus/releases/tag/v4.23.0) (2026-08-02)
## What's Changed
* fix: Prevent TransactionTooLargeException crash when backgrounding after deep navigation by @herrerad85 in https://github.com/eddyizm/tempus/pull/863
* Additional stripped for nav by @eddyizm in https://github.com/eddyizm/tempus/pull/921
* Feat/download notifications (#62 #902 #345) by @eddyizm in https://github.com/eddyizm/tempus/pull/913
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/909
* feat: deprecate equalizer from quick actions button by @tvillega in https://github.com/eddyizm/tempus/pull/925
* fix: Make "Play Next" actually play next under shuffle (#329) by @eddyizm in https://github.com/eddyizm/tempus/pull/910
* feat: add playlist sorting by last played, last updated, and recently active by @shkarlsson in https://github.com/eddyizm/tempus/pull/908
* fix: Android Auto browse/search could hang forever on error responses by @sinful1992 in https://github.com/eddyizm/tempus/pull/867
* Scrobble a track you skip once it passes the play threshold by @herrerad85 in https://github.com/eddyizm/tempus/pull/916
* Show the actual decoded format in the player instead of the requested transcode by @herrerad85 in https://github.com/eddyizm/tempus/pull/923
* chore(i18n): Add Basque (eu) translation by @planetryan in https://github.com/eddyizm/tempus/pull/928
* feat: add to playlist button on overflow menu by @tvillega in https://github.com/eddyizm/tempus/pull/926
* Show the transcoded format for downloaded songs in the quality badge by @herrerad85 in https://github.com/eddyizm/tempus/pull/929
* feat: add device info to crash landing by @tvillega in https://github.com/eddyizm/tempus/pull/936
* fix: show album art on Chromecast by sending a fetchable cover-art URL by @herrerad85 in https://github.com/eddyizm/tempus/pull/852
* feat: display playlist cover art from server if available by @eangele1 in https://github.com/eddyizm/tempus/pull/941
* fix: map playback queues off the UI thread so large playlists stop hanging by @herrerad85 in https://github.com/eddyizm/tempus/pull/948
* fix: handle insert and insertAll methods crashing with IOBE when afte… by @eddyizm in https://github.com/eddyizm/tempus/pull/944

## New Contributors
* @shkarlsson made their first contribution in https://github.com/eddyizm/tempus/pull/908
* @planetryan made their first contribution in https://github.com/eddyizm/tempus/pull/928
* @eangele1 made their first contribution in https://github.com/eddyizm/tempus/pull/941

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.22.2...v4.23.0

## [4.22.2](https://github.com/eddyizm/tempus/releases/tag/v4.22.2) (2026-07-19)
## What's Changed
* chore: fdroid reproducible build


## [4.22.1](https://github.com/eddyizm/tempus/releases/tag/v4.22.1) (2026-07-19)
## What's Changed
* fix: quit on backpress (#901)


## [4.22.0](https://github.com/eddyizm/tempus/releases/tag/v4.22.0) (2026-07-18)
## What's Changed
* chore: Update strings.xml (French) by @benoit-smith in https://github.com/eddyizm/tempus/pull/851
* chore: compress mapping.txt by @tvillega in https://github.com/eddyizm/tempus/pull/884
* fix: directory fragment tries to read 0 arguments by @tvillega in https://github.com/eddyizm/tempus/pull/885
* feat: add Downloads section for offline playback in Android Auto by @sinful1992 in https://github.com/eddyizm/tempus/pull/862
* fix: pass through click on lyric view by @tvillega in https://github.com/eddyizm/tempus/pull/880
* feat: show year of album on artist page by @tvillega in https://github.com/eddyizm/tempus/pull/882
* fix: Migrate to OnBackPressedDispatcher from deprecated onBackPressed by @kongwoojin in https://github.com/eddyizm/tempus/pull/887
* Improve playback speed dialog by @michioxd in https://github.com/eddyizm/tempus/pull/857
* perf: stable content-based keys for the streaming cache by @sinful1992 in https://github.com/eddyizm/tempus/pull/865
* Keep the album list scroll position when returning from an album by @herrerad85 in https://github.com/eddyizm/tempus/pull/888
* Keep the player sheet opaque and its queue clear of the navigation bar by @herrerad85 in https://github.com/eddyizm/tempus/pull/890
* fix: bottom padding for song_recycler_view under edge-to-edge by @tvillega in https://github.com/eddyizm/tempus/pull/891
* feat: optional pre-cache of upcoming queue tracks by @sinful1992 in https://github.com/eddyizm/tempus/pull/866
* Chore/make ffmpeg build deterministic by @eddyizm in https://github.com/eddyizm/tempus/pull/893
* docs: update fdroid description by @tvillega in https://github.com/eddyizm/tempus/pull/894
* fix: Replace lateinit var with an initialized default that sets statu… by @eddyizm in https://github.com/eddyizm/tempus/pull/895

## New Contributors
* @sinful1992 made their first contribution in https://github.com/eddyizm/tempus/pull/862
* @michioxd made their first contribution in https://github.com/eddyizm/tempus/pull/857

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.21.3...v4.22.0

## [4.21.2](https://github.com/eddyizm/tempus/releases/tag/v4.21.2) (2026-07-12)
## What's Changed
* fix: show cached cover art when Limit mobile data usage is enabled by @funkypc in https://github.com/eddyizm/tempus/pull/836
* Show local radios in Android Auto when the server has none (#810) by @herrerad85 in https://github.com/eddyizm/tempus/pull/826
* fix: Android Auto connectivity (#811) by @MaFo-28 in https://github.com/eddyizm/tempus/pull/835
* fix: restore heart/repeat buttons in the media notification on Android 13 (#787) by @herrerad85 in https://github.com/eddyizm/tempus/pull/842
* Improve the "Artist" sort order by secondarily sorting by year by @JuliusBrueggemann in https://github.com/eddyizm/tempus/pull/813
* chore: generate universal apk by @tvillega in https://github.com/eddyizm/tempus/pull/825
* fix: stop server-ping loop when local and remote addresses match (#242) by @eddyizm in https://github.com/eddyizm/tempus/pull/844
* fix: bottom padding for song_recycler_view by @xandreiAThome in https://github.com/eddyizm/tempus/pull/847
* Fallback to random track if getsimilar returns empty by @spicyPoke in https://github.com/eddyizm/tempus/pull/728
* devops: add mapping file to release and updated text to reflect (#855) by @eddyizm in https://github.com/eddyizm/tempus/pull/856

## New Contributors
* @JuliusBrueggemann made their first contribution in https://github.com/eddyizm/tempus/pull/813
* @xandreiAThome made their first contribution in https://github.com/eddyizm/tempus/pull/847
* @spicyPoke made their first contribution in https://github.com/eddyizm/tempus/pull/728

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.20.5...v4.21.2

## [4.20.5](https://github.com/eddyizm/tempus/releases/tag/v4.20.5) (2026-07-04)
## What's Changed
* docs: add CONTRIBUTING.md by @tvillega in https://github.com/eddyizm/tempus/pull/823
* fix: deep-linked playlist loads no songs and crashes from null id (#729) by @herrerad85 in https://github.com/eddyizm/tempus/pull/789
* fix: Fix genre search not working by @kongwoojin in https://github.com/eddyizm/tempus/pull/817
* fix: Ensure the selections array size matches activeWrappers size (#820) by @eddyizm in https://github.com/eddyizm/tempus/pull/824
* chore: container/build script for new ffmpeg lib by @eddyizm in https://github.com/eddyizm/tempus/pull/822
* chore: update ci pipelines to java 21 (#831) by @eddyizm in https://github.com/eddyizm/tempus/pull/832
* feat: replaced settings 3dot to gear icon (#833) by @eddyizm in https://github.com/eddyizm/tempus/pull/834
* chore: Update Catalan i18n by @marcriera in https://github.com/eddyizm/tempus/pull/830


**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.20.0...v4.20.5

## [4.20.0](https://github.com/eddyizm/tempus/releases/tag/v4.20.0) (2026-06-27)
## What's Changed
* feat: improve Continuous Play by @MaFo-28 in https://github.com/eddyizm/tempus/pull/721
* ui: Release Type sections on artist page rework by @haunders in https://github.com/eddyizm/tempus/pull/756
* fix: handle aggressive memory killing to restore album fragment by @eddyizm in https://github.com/eddyizm/tempus/pull/772
* chore: update gradle to version catalogues by @tvillega in https://github.com/eddyizm/tempus/pull/762
* chore: upgrade to agp 9.x by @tvillega in https://github.com/eddyizm/tempus/pull/763
* devops: updated build tool version to match gradle bump and reverted … by @eddyizm in https://github.com/eddyizm/tempus/pull/778
* fix: handled OOM/ANR with large playlist. landscape still needs work by @eddyizm in https://github.com/eddyizm/tempus/pull/769
* feat: add to queue, edit playlist in main playlist page by @eddyizm in https://github.com/eddyizm/tempus/pull/773
* fix: album layout padding updated to match new playlist layout by @eddyizm in https://github.com/eddyizm/tempus/pull/784
* chore: set java 21 target by @tvillega in https://github.com/eddyizm/tempus/pull/779
* chore: lower http logging by @eddyizm in https://github.com/eddyizm/tempus/pull/785
* feat: Playlist menu changes by @eddyizm in https://github.com/eddyizm/tempus/pull/793
* fix: playlist-browsing OOM from a leaked LiveData observer (#696) by @herrerad85 in https://github.com/eddyizm/tempus/pull/796
* chore(i18n): Update Spanish (Latinoamerica) translation by @Kurami32 in https://github.com/eddyizm/tempus/pull/798
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/794
* fix: unsanitized fqdn crashes login by @tvillega in https://github.com/eddyizm/tempus/pull/797
* fix: recover playback after a network switch instead of freezing (#682) by @herrerad85 in https://github.com/eddyizm/tempus/pull/790
* Revert login fix abea68b4 by @eddyizm in https://github.com/eddyizm/tempus/pull/802
* fix: wrong fetching animations condition of artist top songs by @tvillega in https://github.com/eddyizm/tempus/pull/803
* fix: avoid playback gap on WiFi/cellular switch by not rebuilding the active item by @chunjiw in https://github.com/eddyizm/tempus/pull/805
* fix: Sanitize the Subsonic base URL before handing it to Retrofit (#795) by @herrerad85 in https://github.com/eddyizm/tempus/pull/804
* fix: applying main layout to current buggy changes by @eddyizm in https://github.com/eddyizm/tempus/pull/806
* chore(i18n): Update arrays for Spanish (Latin America). by @Kurami32 in https://github.com/eddyizm/tempus/pull/807
* feat: updated playlist catalog menu to match new behavior by @eddyizm in https://github.com/eddyizm/tempus/pull/812
* fix: skip un-mappable songs when restoring the play queue (#705) by @herrerad85 in https://github.com/eddyizm/tempus/pull/791
* fix: cancel leaked player/home callbacks that retain MainActivity (#777) by @herrerad85 in https://github.com/eddyizm/tempus/pull/792

## New Contributors
* @haunders made their first contribution in https://github.com/eddyizm/tempus/pull/756
* @herrerad85 made their first contribution in https://github.com/eddyizm/tempus/pull/796

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.19.0...v4.20.0

## [4.19.0](https://github.com/eddyizm/tempus/releases/tag/v4.19.0) (2026-06-15)
## What's Changed
* fix: Move sleep timer logic from PlayerControllerFragment to BaseMediaService by @CtznSniiips in https://github.com/eddyizm/tempus/pull/730
* Add WiFi-only download constraint by @funkypc in https://github.com/eddyizm/tempus/pull/727
* fix: album art missing for same-album tracks over Bluetooth on Tesla (#470) by @chunjiw in https://github.com/eddyizm/tempus/pull/719
* feat: local radio station management, directory search, and radio cover art by @pLum0 in https://github.com/eddyizm/tempus/pull/731
* fix: keep the mini-player visible when reopening the app during radio playback by @pLum0 in https://github.com/eddyizm/tempus/pull/740
* fix: handle api zero count and handle null on cached playlist method by @eddyizm in https://github.com/eddyizm/tempus/pull/759
* fix: added null check for mediaNotificationControllerInfo in BaseSess… by @eddyizm in https://github.com/eddyizm/tempus/pull/752
* fix: prevent crashes on "Best Of"and "Radio Station" home music tab  … by @eddyizm in https://github.com/eddyizm/tempus/pull/761
* chore(i18n): Make some of the equalizer strings translatable by @skajmer in https://github.com/eddyizm/tempus/pull/743
* fix: deletes local db playlist entry when updating server successfull… by @eddyizm in https://github.com/eddyizm/tempus/pull/766
* fix: another stab and fixing out of sync playlists by @eddyizm in https://github.com/eddyizm/tempus/pull/767
* fix: handle devices already in bad state by @eddyizm in https://github.com/eddyizm/tempus/pull/768
* feat: add trailing dot to track number by @tvillega in https://github.com/eddyizm/tempus/pull/765

## New Contributors
* @funkypc made their first contribution in https://github.com/eddyizm/tempus/pull/727
* @chunjiw made their first contribution in https://github.com/eddyizm/tempus/pull/719

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.18.2...v4.19.0

## [4.18.2](https://github.com/eddyizm/tempus/releases/tag/v4.18.2) (2026-06-06)
## What's Changed
* fix: Bug album month by @TheLudway in https://github.com/eddyizm/tempus/pull/700
* refactor: separate equalizer from mediaservice by @tvillega in https://github.com/eddyizm/tempus/pull/658
* feat: add overflow menu to player by @tvillega in https://github.com/eddyizm/tempus/pull/661
* fix: stabilized Android Auto and Mini players UI on last track by @MaFo-28 in https://github.com/eddyizm/tempus/pull/663
* refactor: extract Android Auto's constants by @MaFo-28 in https://github.com/eddyizm/tempus/pull/687
* feat: add song preload buffer setting by @tvillega in https://github.com/eddyizm/tempus/pull/681
* feat: add fetching animation to artist top songs by @tvillega in https://github.com/eddyizm/tempus/pull/693
* feat: add third party equalizer support by @tvillega in https://github.com/eddyizm/tempus/pull/659
* feat: include playlist in dowloads view by @eddyizm in https://github.com/eddyizm/tempus/pull/707
* docs: update README.md by @tvillega in https://github.com/eddyizm/tempus/pull/711
* refactor: navigation and bottom sheet 2 by @tvillega in https://github.com/eddyizm/tempus/pull/685
* refactor: main activity orientation is now private by @tvillega in https://github.com/eddyizm/tempus/pull/686
* feat: add instant mix for Android Auto and mini player by @MaFo-28 in https://github.com/eddyizm/tempus/pull/709
* feat: signed pre-release by @eddyizm in https://github.com/eddyizm/tempus/pull/715
* fix: added a null guard to the setSongListPageSubtitle method to ensu… by @eddyizm in https://github.com/eddyizm/tempus/pull/724
* fix: Use dynamic colors with pure black theme by @jaime-grj in https://github.com/eddyizm/tempus/pull/718
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/720
* fix: stop deleting files not tracked in db download table by @eddyizm in https://github.com/eddyizm/tempus/pull/722
* fix: changed asset to if wrapper for null check. removed duplicate st… by @eddyizm in https://github.com/eddyizm/tempus/pull/726
* feat: build release pipeline by @eddyizm in https://github.com/eddyizm/tempus/pull/732

## New Contributors
* @TheLudway made their first contribution in https://github.com/eddyizm/tempus/pull/700

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.17.0...v4.18.0


## [4.17.0](https://github.com/eddyizm/tempus/releases/tag/v4.17.0) (2026-05-23)
## What's Changed
* feat: handle crashes gracefully by @tvillega in https://github.com/eddyizm/tempus/pull/611
* feat: add Starred bundle for Android Auto by @MaFo-28 in https://github.com/eddyizm/tempus/pull/614
* fix: quick actions visibility state not checked by @tvillega in https://github.com/eddyizm/tempus/pull/621
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/626
* feat: Implement a sleep timer button to the currently playing screen by @CtznSniiips in https://github.com/eddyizm/tempus/pull/617
* Refactor: Custom Commands for degoogled and Tempus flavors by @MaFo-28 in https://github.com/eddyizm/tempus/pull/641
* Playlist pinned sorting by @eddyizm in https://github.com/eddyizm/tempus/pull/642
* feat: add lyrics to player quick actions by @tvillega in https://github.com/eddyizm/tempus/pull/622
* style: Add pure black/AMOLED theme by @jaime-grj in https://github.com/eddyizm/tempus/pull/630
* style: Adjust text margin in "Discover" section elements by @jaime-grj in https://github.com/eddyizm/tempus/pull/628
* feat: save radio list locally for offline access by @pLum0 in https://github.com/eddyizm/tempus/pull/631
* Feat: remove Android Auto settings in degoogled flavor by @MaFo-28 in https://github.com/eddyizm/tempus/pull/637
* Limiting number of tracks in playlists on Android Auto by @MaFo-28 in https://github.com/eddyizm/tempus/pull/638
* fix: equalizer glitching navigation by @tvillega in https://github.com/eddyizm/tempus/pull/643
* feat: add settings for track number display by @tvillega in https://github.com/eddyizm/tempus/pull/647
* feat: add landscape layout to crash activity by @tvillega in https://github.com/eddyizm/tempus/pull/648
* fix: don't reload media source if we can already seek to the desired position by @OlivierGenez in https://github.com/eddyizm/tempus/pull/651
* fix: npe if playlist playback happens before data fetching is done by @tvillega in https://github.com/eddyizm/tempus/pull/690
* Revert Issue600 - Slow loading of long playlists (#627) by @eddyizm in https://github.com/eddyizm/tempus/pull/703

## New Contributors
* @pLum0 made their first contribution in https://github.com/eddyizm/tempus/pull/631
* @REDGROUL made their first contribution in https://github.com/eddyizm/tempus/pull/635
* @OlivierGenez made their first contribution in https://github.com/eddyizm/tempus/pull/651

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.16.0...v4.17.0

## [4.16.0](https://github.com/eddyizm/tempus/releases/tag/v4.16.0) (2026-05-06)
## What's Changed
* Improved creation time for the Instant Mix on the Android Auto artist page by @MaFo-28 in https://github.com/eddyizm/tempus/pull/594
* Improved settings page by @MaFo-28 in https://github.com/eddyizm/tempus/pull/595
* Fix queue confusion for Starred Tracks  by @MaFo-28 in https://github.com/eddyizm/tempus/pull/605
* docs: update README.md by @tvillega in https://github.com/eddyizm/tempus/pull/607
* feat: Set Replay Gain preamp offset by @CtznSniiips in https://github.com/eddyizm/tempus/pull/606
* feat: add For You bundle for Android Auto by @MaFo-28 in https://github.com/eddyizm/tempus/pull/609
* fix: stop periodic update of queue on Android Auto by @MaFo-28 in https://github.com/eddyizm/tempus/pull/619
* feat: improve sound settings by @tvillega in https://github.com/eddyizm/tempus/pull/620

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.15.0...v4.16.0


## What's Changed
## [4.15.0](https://github.com/eddyizm/tempus/releases/tag/v4.15.0) (2026-04-26)
* feat: Improved artists display for Android Auto by @MaFo-28 in https://github.com/eddyizm/tempus/pull/512
* fix: duplicated entry in settings by @tvillega in https://github.com/eddyizm/tempus/pull/562
* fix: hardcoded string on library refresh toast by @tvillega in https://github.com/eddyizm/tempus/pull/563
* feat: add pull-to-refresh flashbacks by @tvillega in https://github.com/eddyizm/tempus/pull/558
* feat: toggle quick action visibility on long-press by @tvillega in https://github.com/eddyizm/tempus/pull/560
* fix: prevent NPE from PlayerBottomSheetFragment (#540) by @georgeto in https://github.com/eddyizm/tempus/pull/571
* Fix app crashing on resume by @BernardoGiordano in https://github.com/eddyizm/tempus/pull/578
* refactor: improve queue confusion for Android Auto by @MaFo-28 in https://github.com/eddyizm/tempus/pull/574
* feat: add hamburger menu for landscape by @tvillega in https://github.com/eddyizm/tempus/pull/559
* feat: add dynamic scaling to player by @tvillega in https://github.com/eddyizm/tempus/pull/565
* feat: add dynamic scaling to main appbar by @tvillega in https://github.com/eddyizm/tempus/pull/566
* Improve continuous play by @MaFo-28 in https://github.com/eddyizm/tempus/pull/573
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/587
* fix: replaygain refactor with more reliable volume normalization and optional clipping prevention by @CtznSniiips in https://github.com/eddyizm/tempus/pull/576
* feat: add recent tracks played and Tracks bundle for Android Auto by @MaFo-28 in https://github.com/eddyizm/tempus/pull/570
* fix: dynamic scaling (review 1) by @tvillega in https://github.com/eddyizm/tempus/pull/590
* fix: case sensitive release type check by @tvillega in https://github.com/eddyizm/tempus/pull/596

## New Contributors
* @georgeto made their first contribution in https://github.com/eddyizm/tempus/pull/571
* @BernardoGiordano made their first contribution in https://github.com/eddyizm/tempus/pull/578
* @CtznSniiips made their first contribution in https://github.com/eddyizm/tempus/pull/576

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.14.1...v4.15.0


## What's Changed
## [4.14.1](https://github.com/eddyizm/tempus/releases/tag/v4.14.1) (2026-04-11)
* fix: Android Auto queue initialization and queue confusion  by @MaFo-28 in https://github.com/eddyizm/tempus/pull/497
* fix: Android Auto queue propagation by @MaFo-28 in https://github.com/eddyizm/tempus/pull/514
* feat: add playlist artwork support for Android Auto by @MaFo-28 in https://github.com/eddyizm/tempus/pull/511
* fix: Tile Size Manager applied to Made For You adapter by @MaFo-28 in https://github.com/eddyizm/tempus/pull/526
* chore(i18n): Update Polish translation#516 by @skajmer in https://github.com/eddyizm/tempus/pull/536
* feat: accordion for settings page with minimal changes by @MaFo-28 in https://github.com/eddyizm/tempus/pull/531
* feat: extend artist page shelves by @tvillega in https://github.com/eddyizm/tempus/pull/539
* feat!: remove estimate content length by @tvillega in https://github.com/eddyizm/tempus/pull/542
* prerelease v4.14.0.1: fix queue reset on resume by @MaFo-28 in https://github.com/eddyizm/tempus/pull/543
* feat(i18n): Update German translation by @SebinNyshkim in https://github.com/eddyizm/tempus/pull/547
* feat: French Translations and revisions by @MaitreGEEK in https://github.com/eddyizm/tempus/pull/544
* prerelease v4.14.0.2: refactor: move tag ID from AA files to Contants.kt by @MaFo-28 in https://github.com/eddyizm/tempus/pull/546
* fix: redundant padding on artist page carousels by @tvillega in https://github.com/eddyizm/tempus/pull/552
* fix: NPE in MediaManager.scrobble() by @tinsukE in https://github.com/eddyizm/tempus/pull/551
* fix: prevent NPE from getView() in SearchFragment (#548) by @soyelmismo in https://github.com/eddyizm/tempus/pull/549
* fix prerelease: enqueue tracks from Continuous Play by @MaFo-28 in https://github.com/eddyizm/tempus/pull/554
* fix: remove estimate content length from german localization by @tvillega in https://github.com/eddyizm/tempus/pull/555
* feat: make navigation drawer translatable by @Kurami32 in https://github.com/eddyizm/tempus/pull/556
* feat(i18n): Add spanish latinoamerica translation by @Kurami32 in https://github.com/eddyizm/tempus/pull/553
* fix: Continuous Play shuffling bug (issue #378) by @MaFo-28 in https://github.com/eddyizm/tempus/pull/557

## New Contributors
* @SebinNyshkim made their first contribution in https://github.com/eddyizm/tempus/pull/547
* @MaitreGEEK made their first contribution in https://github.com/eddyizm/tempus/pull/544
* @soyelmismo made their first contribution in https://github.com/eddyizm/tempus/pull/549
* @Kurami32 made their first contribution in https://github.com/eddyizm/tempus/pull/556

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.13.0...v4.14.1

## What's Changed
## [4.13.0](https://github.com/eddyizm/tempo/releases/tag/v4.13.0) (2026-03-25)
* chore(i18n): Improve Russian translation by @NikkoFox in https://github.com/eddyizm/tempus/pull/503
* feat: tile size manager by @MaFo-28 in https://github.com/eddyizm/tempus/pull/440
* chore(i18n): Translated to zh_TW by @olivertzeng in https://github.com/eddyizm/tempus/pull/494
* fix: Show full album name when displaying details by @jaime-grj in https://github.com/eddyizm/tempus/pull/508
* chore(i18n): Update Spanish translation by @jaime-grj in https://github.com/eddyizm/tempus/pull/509
* fix: Relocate "Offline mode" text by @jaime-grj in https://github.com/eddyizm/tempus/pull/510
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/516
* refactor: navigation and bottom sheet by @tvillega in https://github.com/eddyizm/tempus/pull/491
* feat: Logo refresh by @eddyizm in https://github.com/eddyizm/tempus/pull/498
* feat: Add 'genres' page/function to Android Auto by @Jorilx in https://github.com/eddyizm/tempus/pull/505
* feat: Added all-songs feature by @unknown0816 in https://github.com/eddyizm/tempus/pull/517

## New Contributors
* @NikkoFox made their first contribution in https://github.com/eddyizm/tempus/pull/503
* @olivertzeng made their first contribution in https://github.com/eddyizm/tempus/pull/494
* @Jorilx made their first contribution in https://github.com/eddyizm/tempus/pull/505
* @unknown0816 made their first contribution in https://github.com/eddyizm/tempus/pull/517

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.12.6...v4.13.0

## What's Changed
## [4.12.6](https://github.com/eddyizm/tempo/releases/tag/v4.12.6) (2026-03-06)
* doc: update USAGE with android auto configuration by @MaFo-28 in https://github.com/eddyizm/tempus/pull/481
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/483
* fix: remove material you dynamic theming by @tvillega in https://github.com/eddyizm/tempus/pull/484
* fix: collapse sheet on navitation change by @tvillega in https://github.com/eddyizm/tempus/pull/482

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.12.4...v4.12.5

## What's Changed
## [4.12.4](https://github.com/eddyizm/tempo/releases/tag/v4.12.4) (2026-03-01)
* feat: advertise existing long press to refresh per section on library page by @tvillega in https://github.com/eddyizm/tempus/pull/467
* fix: playlist filter returns properly filtered list and reset correctly by @eddyizm in https://github.com/eddyizm/tempus/pull/476
* feat: toggle player bitrate visibility on touch by @tvillega in https://github.com/eddyizm/tempus/pull/466

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.12.0...v4.12.3

## What's Changed
## [4.12.0](https://github.com/eddyizm/tempo/releases/tag/v4.12.0) (2026-02-28)
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/441
* feat: radio logos support for AndroidAuto by @dmachard in https://github.com/eddyizm/tempus/pull/435
* feat: Port remove song of playlist from tempus ng by @tvillega in https://github.com/eddyizm/tempus/pull/457
* fix: artist sort by name case sensitive by @tvillega in https://github.com/eddyizm/tempus/pull/462
* feat: added slide out enhanced navigation for tab mode and optionally portrait mode by @tvillega in https://github.com/eddyizm/tempus/pull/450
* feat: Android Auto: improve media service browsing by @MaFo-28 in https://github.com/eddyizm/tempus/pull/437
* feat: Support specifying a client certificate for mTLS auth by @tinsukE in https://github.com/eddyizm/tempus/pull/458

## New Contributors
* @MaFo-28 made their first contribution in https://github.com/eddyizm/tempus/pull/437
* @tinsukE made their first contribution in https://github.com/eddyizm/tempus/pull/458

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.11.0...v4.12.0

## What's Changed
## [4.11.0](https://github.com/eddyizm/tempo/releases/tag/v4.11.0) (2026-02-15)
* fix: added dynamic application id from gradle variant by @eddyizm in https://github.com/eddyizm/tempus/pull/425
* fix: Use Bluetooth tethering connection by @jaime-grj in https://github.com/eddyizm/tempus/pull/428
* chore(i18n): Update Spanish translation by @jaime-grj in https://github.com/eddyizm/tempus/pull/427
* fix: visual glitches on landscape navbar by @tvillega in https://github.com/eddyizm/tempus/pull/429
* fix: radio playback "source error" on android auto by @dmachard in https://github.com/eddyizm/tempus/pull/426
* fix: speed button overlaps with shuffle on landscape by @tvillega in https://github.com/eddyizm/tempus/pull/430
* fix: local url used in share link instead of server url by @tvillega in https://github.com/eddyizm/tempus/pull/431
* Feat :prefer downloaded files by @eddyizm in https://github.com/eddyizm/tempus/pull/433
* fix: radio metadata displayed by @TrackArcher in https://github.com/eddyizm/tempus/pull/352
* feat: improve playlist chooser dialog UI by @tvillega in https://github.com/eddyizm/tempus/pull/439

## New Contributors
* @dmachard made their first contribution in https://github.com/eddyizm/tempus/pull/426
* @TrackArcher made their first contribution in https://github.com/eddyizm/tempus/pull/352

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.10.1...v4.11.0

## What's Changed
## [4.10.1](https://github.com/eddyizm/tempo/releases/tag/v4.10.1) (2026-02-08)
* fix: Addressing some UI/UX quirks by @tiltshiftfocus in https://github.com/eddyizm/tempus/pull/413
* fix: keep observer until data is received on continuousPlay bug by @eddyizm in https://github.com/eddyizm/tempus/pull/421
* fix: album art now displays on android auto by @trobinson in https://github.com/eddyizm/tempus/pull/414
* feat: improve landscape view and increase items per row on landscape view by @tvillega in https://github.com/eddyizm/tempus/pull/411

## New Contributors
* @tiltshiftfocus made their first contribution in https://github.com/eddyizm/tempus/pull/413
* @trobinson made their first contribution in https://github.com/eddyizm/tempus/pull/414

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.9.8...v4.10.1

## What's Changed
## [4.9.8](https://github.com/eddyizm/tempo/releases/tag/v4.9.8) (2026-02-02)
* fix: missing Replay Gain metadata from .m4a files by @pgrit in https://github.com/eddyizm/tempus/pull/396
* fix: Improve Synced Lyrics by @pgrit in https://github.com/eddyizm/tempus/pull/384
* fix: Add selector for playlist visibility by @tvillega in https://github.com/eddyizm/tempus/pull/394
* chore(i18n): set links as untranslatable by @tvillega in https://github.com/eddyizm/tempus/pull/400

## New Contributors
* @tvillega made their first contribution in https://github.com/eddyizm/tempus/pull/394

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.9.5...v4.5.8

## What's Changed
## [4.9.5](https://github.com/eddyizm/tempo/releases/tag/v4.9.5) (2026-01-26)
* fix: Avoid crash when server has no songs by @jaime-grj in https://github.com/eddyizm/tempus/pull/389
* fix: updated dialog import to address crashing on android 15 by @eddyizm in https://github.com/eddyizm/tempus/pull/392

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.9.3...v4.9.5

## What's Changed
## [4.9.3](https://github.com/eddyizm/tempo/releases/tag/v4.9.3) (2026-01-25)
* fix: Proper raw stream detection by @jaime-grj in https://github.com/eddyizm/tempus/pull/382
* chore(i18n): Update Spanish translation by @jaime-grj in https://github.com/eddyizm/tempus/pull/381
* feat: add configurable timeout by @eddyizm in https://github.com/eddyizm/tempus/pull/386

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.9.1...v4.9.3

## What's Changed
## [4.9.1](https://github.com/eddyizm/tempo/releases/tag/v4.9.1) (2026-01-24)
* chore: i18n: Add Romanian translation (including locale_config this time!) by @DevMatei in https://github.com/eddyizm/tempus/pull/357
* French localization update by @benoit-smith in https://github.com/eddyizm/tempus/pull/356
* chore(i18n): Update Spanish translation by @jaime-grj in https://github.com/eddyizm/tempus/pull/364
* docs: updated readme and added known issues for airsonic work around by @eddyizm in https://github.com/eddyizm/tempus/pull/366
* fix: toast for made for you click indication by @eddyizm in https://github.com/eddyizm/tempus/pull/365
* fix: sort playlist view  by @eddyizm in https://github.com/eddyizm/tempus/pull/368
* feat: sort preference for playlists by @eddyizm in https://github.com/eddyizm/tempus/pull/370
* fix: use existing future when adding tracks, dialed random album tracks off in instant mix by @eddyizm in https://github.com/eddyizm/tempus/pull/373
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/374
* fix: Check for OpenSubsonic extensions also with password authentication by @pgrit in https://github.com/eddyizm/tempus/pull/375
* feat: Implement duration and seeking for transcodes by @drakeerv in https://github.com/eddyizm/tempus/pull/358
* feat: Playback speed controls for music by @pgrit in https://github.com/eddyizm/tempus/pull/376

## New Contributors
* @pgrit made their first contribution in https://github.com/eddyizm/tempus/pull/375

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.6.4...v4.9.1

## What's Changed
## [4.6.4](https://github.com/eddyizm/tempo/releases/tag/v4.6.4) (2026-01-13)
* fix: instant mix random songs and broken continuous play by @eddyizm in https://github.com/eddyizm/tempus/pull/354

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.6.3...v4.6.4

## What's Changed
## [4.6.3](https://github.com/eddyizm/tempo/releases/tag/v4.6.3) (2026-01-10)
* fix: give user feedback when trying to add podcast/radio on unsupport… by @eddyizm in https://github.com/eddyizm/tempus/pull/328
* docs: Clarify Android Auto enablement by @Forage in https://github.com/eddyizm/tempus/pull/336
* fix: instant mix gets a big refactor, with cascading fallbacks to produce a larger queue by @eddyizm in https://github.com/eddyizm/tempus/pull/330
* chore(i18n): add missing keys, update Chinese translation and alphabetize by @hongwei1203 in https://github.com/eddyizm/tempus/pull/332
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/339
* feat: Ability to toggle visibility of artist biography by @kmarius in https://github.com/eddyizm/tempus/pull/338

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.6.0...v4.6.3

## [4.6.0](https://github.com/eddyizm/tempo/releases/tag/v4.6.0) (2025-12-22)
## What's Changed
* chore: Update description_empty_title in English and Polish by @tyren234 in https://github.com/eddyizm/tempus/pull/307
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/310
* fix: checks preference and writes files externally, updates the ui by @eddyizm in https://github.com/eddyizm/tempus/pull/312
* chore: Update description_empty_title in Italian by @pochopsp in https://github.com/eddyizm/tempus/pull/314
* chore: Update description_empty_title in French and Spanish by @pochopsp in https://github.com/eddyizm/tempus/pull/315
* feat: added regular playlist to home view by @eddyizm in https://github.com/eddyizm/tempus/pull/322

## New Contributors
* @tyren234 made their first contribution in https://github.com/eddyizm/tempus/pull/307
* @pochopsp made their first contribution in https://github.com/eddyizm/tempus/pull/314

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.5.0...v4.6.0

## [4.5.0](https://github.com/eddyizm/tempo/releases/tag/v4.5.0) (2025-12-12)
## What's Changed
* fix: updates starred syncing downloads to user defined directory by @eddyizm in https://github.com/eddyizm/tempus/pull/298
* fix: handle empty albums and null mappings by @eddyizm in https://github.com/eddyizm/tempus/pull/301
* feat: integrate sort recent searches chronologically by @J4mm3ris in https://github.com/eddyizm/tempus/pull/300
* feat: add heart to artist/album pages, fixed artist cover art failing by @eddyizm in https://github.com/eddyizm/tempus/pull/303

## New Contributors
* @J4mm3ris made their first contribution in https://github.com/eddyizm/tempus/pull/300

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.4.0...v4.5.0

## [4.4.0](https://github.com/eddyizm/tempo/releases/tag/v4.4.0) (2025-11-29)
## What's Changed
* chore: bringing in media service refactor previously reverted after more testing  by @eddyizm in https://github.com/eddyizm/tempus/pull/286
* fix: refactor start queue to put the db writing in the background to address instant mix bug by @eddyizm in https://github.com/eddyizm/tempus/pull/287
* Feat: playerqueue fab allows playqueue actions -> saving to playlist, download all, load queue, shuffle, clean queue  by @eddyizm in https://github.com/eddyizm/tempus/pull/288
* chore(i18n): Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/291

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.3.0...v4.4.0

## [4.3.0](https://github.com/eddyizm/tempo/releases/tag/v4.3.0) (2025-11-23)
## What's Changed
* chore: Add Obtainium badge to README by @mikaeldui in https://github.com/eddyizm/tempus/pull/280
* fix: Revert "refactor MediaService" by @eddyizm in https://github.com/eddyizm/tempus/pull/282
* feat: add play functionality to library folder/index items by @antebudimir in https://github.com/eddyizm/tempus/pull/276
* fix: start queue blocking UI by @eddyizm in https://github.com/eddyizm/tempus/pull/283

## New Contributors
* @mikaeldui made their first contribution in https://github.com/eddyizm/tempus/pull/280
* @antebudimir made their first contribution in https://github.com/eddyizm/tempus/pull/276

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.2.6...v4.3.0

## [4.2.6](https://github.com/eddyizm/tempo/releases/tag/v4.2.6) (2025-11-22)
## What's Changed
* fix: Fix player queue soft-lock by @shrapnelnet in https://github.com/eddyizm/tempus/pull/266
* chore: Add Catalan i18n by @marcriera in https://github.com/eddyizm/tempus/pull/268
* chore: Refactor MediaService by @pca006132 in https://github.com/eddyizm/tempus/pull/267
* chore(i18n): Update Spanish translation by @jaime-grj in https://github.com/eddyizm/tempus/pull/272
* chore(i18n): Update Italian translation by @66Bunz in https://github.com/eddyizm/tempus/pull/278

## New Contributors
* @marcriera made their first contribution in https://github.com/eddyizm/tempus/pull/268
* @66Bunz made their first contribution in https://github.com/eddyizm/tempus/pull/278

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.2.4...v4.2.6

## [4.2.4](https://github.com/eddyizm/tempo/releases/tag/v4.2.4) (2025-11-15)
## What's Changed
* chore: Update russian strings.xml by @Sevinfolds in https://github.com/eddyizm/tempus/pull/249
* fix: disallow duplicate songs in queue by @eddyizm in https://github.com/eddyizm/tempus/pull/252
* fix:github release check by @eddyizm in https://github.com/eddyizm/tempus/pull/253
* fix: Fixed crash when viewing share by @drakeerv in https://github.com/eddyizm/tempus/pull/255
* chore: Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/257
* fix: add podcast/radio channel visible when empty podcasts/radio by @eddyizm in https://github.com/eddyizm/tempus/pull/260

## New Contributors
* @Sevinfolds made their first contribution in https://github.com/eddyizm/tempus/pull/249
* @drakeerv made their first contribution in https://github.com/eddyizm/tempus/pull/255

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.2.0...v4.2.4
## [4.2.0](https://github.com/eddyizm/tempo/releases/tag/v4.2.0) (2025-11-09)
## What's Changed
* fix: Equalizer fix in main build variant by @jaime-grj in https://github.com/eddyizm/tempus/pull/239
* fix: Images not filling holder by @eddyizm in https://github.com/eddyizm/tempus/pull/244
* feat: Make artist and album clickable by @eddyizm in https://github.com/eddyizm/tempus/pull/243
* feat: implement scroll to currently playing feature by @shrapnelnet in https://github.com/eddyizm/tempus/pull/247
* fix: shuffling genres only queuing 25 songs by @shrapnelnet in https://github.com/eddyizm/tempus/pull/246

## New Contributors
* @shrapnelnet made their first contribution in https://github.com/eddyizm/tempus/pull/247

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.1.3...v4.2.0

## [4.1.3](https://github.com/eddyizm/tempo/releases/tag/v4.1.3) (2025-11-06)
## What's Changed
* [fix: equalizer missing referenced value](https://github.com/eddyizm/tempus/commit/923cfd5bc97ed7db28c90348e3619d0a784fc434)
* Fix: Album track list bug by @eddyizm in https://github.com/eddyizm/tempus/pull/237
* fix: Add listener to enable equalizer when audioSessionId changes by @jaime-grj in https://github.com/eddyizm/tempus/pull/235

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.1.0...v4.1.3

## [4.1.0](https://github.com/eddyizm/tempo/releases/tag/v4.1.0) (2025-11-05)
## What's Changed
* chore(i18n): Update Spanish (es-ES) translation by @jaime-grj in https://github.com/eddyizm/tempus/pull/205
* shuffle for artists without using `getTopSongs` by @pca006132 in https://github.com/eddyizm/tempus/pull/207
* Update USAGE.md with instant mix details by @zc-devs in https://github.com/eddyizm/tempus/pull/220
* feat: sort artists by album count by @pca006132 in https://github.com/eddyizm/tempus/pull/206
* Fix downloaded tab performance by @pca006132 in https://github.com/eddyizm/tempus/pull/210
* fix: remove NestedScrollViews for fragment_album_page by @pca006132 in https://github.com/eddyizm/tempus/pull/216
* fix: playlist page should not snap by @pca006132 in https://github.com/eddyizm/tempus/pull/218
* fix: do not override getItemViewType and getItemId by @pca006132 in https://github.com/eddyizm/tempus/pull/221
* chore: update media3 dependencies by @pca006132 in https://github.com/eddyizm/tempus/pull/217
* fix: update MediaItems after network change by @pca006132 in https://github.com/eddyizm/tempus/pull/222
* fix: skip mapping downloaded item by @pca006132 in https://github.com/eddyizm/tempus/pull/228

## New Contributors
* @pca006132 made their first contribution in https://github.com/eddyizm/tempus/pull/207

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.0.7...v4.1.0

## [4.0.7](https://github.com/eddyizm/tempo/releases/tag/v4.0.7) (2025-10-28)
## What's Changed
* chore: updated tempo references to tempus including github check by @eddyizm in https://github.com/eddyizm/tempus/pull/197
* fix: Crash on share no expiration date or field returned from api by @eddyizm in https://github.com/eddyizm/tempus/pull/199

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v4.0.6...v4.0.7

## [4.0.6](https://github.com/eddyizm/tempo/releases/tag/v4.0.6) (2025-10-26)
## Attention
This release will not update previous installs as it is considered a new app, no longer `Tempo`, new icon, new app id, and new app name. Hoping it will not be a huge inconvenience but was necessary in order to publish to app stores like IzzyDroid and FDroid.  

**Android Auto** 
Support should be the same as before, however, I was not able to test any of the icons/visuals, so please let me know if there are any remnants of the tempo logo/icon as I believe I removed them all and replaced them successfully.  

## What's Changed
* Check also underlying transport by @zc-devs in https://github.com/eddyizm/tempus/pull/90
* fix: updated workflow for 32/64 bit apks by @eddyizm in https://github.com/eddyizm/tempus/pull/176
* Unhide genre from album details view by @sebaFlame in https://github.com/eddyizm/tempus/pull/161
* fix: persist album sorting on resume by @eddyizm in https://github.com/eddyizm/tempus/pull/181
* chore: update readme and usage references to tempus. added new banner… by @eddyizm in https://github.com/eddyizm/tempus/pull/182
* Tempus rebrand by @eddyizm in https://github.com/eddyizm/tempus/pull/183
* Update Polish translation by @skajmer in https://github.com/eddyizm/tempus/pull/188

## New Contributors
* @zc-devs made their first contribution in https://github.com/eddyizm/tempus/pull/90
* @sebaFlame made their first contribution in https://github.com/eddyizm/tempus/pull/161

**Full Changelog**: https://github.com/eddyizm/tempus/compare/v3.17.14...v4.0.1

## [3.17.14](https://github.com/eddyizm/tempo/releases/tag/v3.17.14) (2025-10-16)
## What's Changed
* fix: General build warning and playback issues by @le-firehawk in https://github.com/eddyizm/tempo/pull/167
* fix: persist album sort preference by @eddyizm in https://github.com/eddyizm/tempo/pull/168
* Fix album parse empty date field by @eddyizm in https://github.com/eddyizm/tempo/pull/171
* fix: Include shuffle/repeat controls in f-droid build's media notific… by @le-firehawk in https://github.com/eddyizm/tempo/pull/174
* fix: limits image size to prevent widget crash #172 by @eddyizm in https://github.com/eddyizm/tempo/pull/175

**Full Changelog**: https://github.com/eddyizm/tempo/compare/v3.17.0...v3.17.14

## [3.17.0](https://github.com/eddyizm/tempo/releases/tag/v3.17.0) (2025-10-10)
## What's Changed
* chore: adding screenshot and docs for 4 icons/buttons in player control by @eddyizm in https://github.com/eddyizm/tempo/pull/162
* Update Polish translation by @skajmer in https://github.com/eddyizm/tempo/pull/160
* feat: Make all objects in Tempo references for quick access by @le-firehawk in https://github.com/eddyizm/tempo/pull/158
* fix: Glide module incorrectly encoding IPv6 addresses by @le-firehawk in https://github.com/eddyizm/tempo/pull/159

**Full Changelog**: https://github.com/eddyizm/tempo/compare/v3.16.6...v3.17.0

## [3.16.6](https://github.com/eddyizm/tempo/releases/tag/v3.16.6) (2025-10-08)
## What's Changed
* chore(i18n): Update Spanish translation by @jaime-grj in https://github.com/eddyizm/tempo/pull/151
* fix: Re-add new equalizer settings that got lost by @jaime-grj in https://github.com/eddyizm/tempo/pull/153
* chore: removed play variant by @eddyizm in https://github.com/eddyizm/tempo/pull/155
* fix: updating release workflow to account for the 32/64 bit builds an… by @eddyizm in https://github.com/eddyizm/tempo/pull/156
* feat: Show sampling rate and bit depth in downloads by @jaime-grj in https://github.com/eddyizm/tempo/pull/154
* fix: Replace hardcoded strings in SettingsFragment by @jaime-grj in https://github.com/eddyizm/tempo/pull/152


**Full Changelog**: https://github.com/eddyizm/tempo/compare/v3.16.0...v3.16.6

## [3.16.0](https://github.com/eddyizm/tempo/releases/tag/v3.16.0) (2025-10-07)
## What's Changed
* chore: add sha256 fingerprint for validation by @eddyizm in https://github.com/eddyizm/tempo/commit/3c58e6fbb2157a804853259dfadbbffe3b6793b5
* fix: Prevent crash when getting artist radio and song list is null by @jaime-grj in https://github.com/eddyizm/tempo/pull/117
* chore: Update French localization by @benoit-smith in https://github.com/eddyizm/tempo/pull/125
* fix: Update search query validation to require at least 2 characters instead of 3 by @jaime-grj in https://github.com/eddyizm/tempo/pull/124
* feat: download starred artists. by @eddyizm in https://github.com/eddyizm/tempo/pull/137
* feat: Enable downloading of song lyrics for offline viewing by @le-firehawk in https://github.com/eddyizm/tempo/pull/99
* fix: Lag during startup when local url is not available by @SinTan1729 in https://github.com/eddyizm/tempo/pull/110
* chore: add link to discussion page in settings by @eddyizm in https://github.com/eddyizm/tempo/pull/143
* feat: Notification heart rating by @eddyizm in https://github.com/eddyizm/tempo/pull/140
* chore: Unify and update polish translation by @skajmer in https://github.com/eddyizm/tempo/pull/146
* chore: added sha256 signing key for verification by @eddyizm in https://github.com/eddyizm/tempo/pull/147
* feat: Support user-defined download directory for media by @le-firehawk in https://github.com/eddyizm/tempo/pull/21
* feat: Added support for skipping duplicates by @SinTan1729 in https://github.com/eddyizm/tempo/pull/135
* feat: Add home screen music playback widget and some updates in Turkish localization by @mucahit-kaya in https://github.com/eddyizm/tempo/pull/98

## New Contributors
* @SinTan1729 made their first contribution in https://github.com/eddyizm/tempo/pull/110

**Full Changelog**: https://github.com/eddyizm/tempo/compare/v3.15.0...v3.16.0

## [3.15.0](https://github.com/eddyizm/tempo/releases/tag/v3.15.0) (2025-09-23)
## What's Changed
* chore: Update French localization by @benoit-smith in https://github.com/eddyizm/tempo/pull/84
* chore: Update RU locale by @ArchiDevil in https://github.com/eddyizm/tempo/pull/87
* chore: Update Korean translations by @kongwoojin in https://github.com/eddyizm/tempo/pull/97
* fix: only plays the first song on an album by @eddyizm in https://github.com/eddyizm/tempo/pull/81
* fix: handle null and not crash when disconnecting chromecast by @eddyizm in https://github.com/eddyizm/tempo/pull/81
* feat: Built-in audio equalizer by @jaime-grj in https://github.com/eddyizm/tempo/pull/94
* fix: Resolve playback issues with live radio MPEG & HLS streams by @jaime-grj in https://github.com/eddyizm/tempo/pull/89
* chore: Updates to polish translation by @skajmer in https://github.com/eddyizm/tempo/pull/105
* feat: added 32bit build and debug build for testing. Removed unused f… by @eddyizm in https://github.com/eddyizm/tempo/pull/108
* feat: Mark currently playing song with play/pause button by @jaime-grj in https://github.com/eddyizm/tempo/pull/107
* fix: add listener to track playlist click/change by @eddyizm in https://github.com/eddyizm/tempo/pull/113
* feat: Tap anywhere on the song item to toggle playback by @jaime-grj in https://github.com/eddyizm/tempo/pull/112

## New Contributors
* @ArchiDevil made their first contribution in https://github.com/eddyizm/tempo/pull/87
* @kongwoojin made their first contribution in https://github.com/eddyizm/tempo/pull/97

**Full Changelog**: https://github.com/eddyizm/tempo/compare/v3.14.8...v3.15.0


## [3.14.8](https://github.com/eddyizm/tempo/releases/tag/v3.14.8) (2025-08-30)
## What's Changed
* fix: Use correct SearchView widget to avoid crash in AlbumListPageFragment by @jaime-grj in https://github.com/eddyizm/tempo/pull/76
* chore(i18n): Update Spanish (es-ES) and English translations by @jaime-grj in https://github.com/eddyizm/tempo/pull/77
* style: Center subtitle text in empty_download_layout in fragment_download.xml when there is more than one line by @jaime-grj in https://github.com/eddyizm/tempo/pull/78
* fix: Disable "sync starred tracks/albums" switches when Cancel is clicked in warning dialog, use proper view for "Sync starred albums" dialog by @jaime-grj in https://github.com/eddyizm/tempo/pull/79
* bug fixes, chores, docs v3.14.8 by @eddyizm in https://github.com/eddyizm/tempo/pull/80


**Full Changelog**: https://github.com/eddyizm/tempo/compare/v3.14.1...v3.14.8

## [3.14.1](https://github.com/eddyizm/tempo/releases/tag/v3.14.1) (2025-08-30)
## What's Changed
* feat: rating dialog added to album page by @eddyizm in https://github.com/eddyizm/tempo/pull/52
* style: Add song rating bar in landscape player controller layout by @jaime-grj in https://github.com/eddyizm/tempo/pull/57
* feat: setting to show/hide 5 star rating on playerview by @eddyizm in https://github.com/eddyizm/tempo/pull/59
* chore: setting-to-hide-song-rating by @eddyizm in https://github.com/eddyizm/tempo/pull/60
* fix: catches null value and prepares bundle appropriately adding sing… by @eddyizm in https://github.com/eddyizm/tempo/pull/64
* fix: artist filtering in library view browse artist resolves #45 by @eddyizm in https://github.com/eddyizm/tempo/pull/69
* chore: Update French localization by @benoit-smith in https://github.com/eddyizm/tempo/pull/70
* feat: adds sync starred albums functionality #66 by @eddyizm in https://github.com/eddyizm/tempo/pull/73


**Full Changelog**: https://github.com/eddyizm/tempo/compare/v3.13.0...v3.14.1

## [3.13.0](https://github.com/eddyizm/tempo/releases/tag/v3.13.0) (2025-08-23)
## What's Changed
* style: Change position and size of rating container by @jaime-grj in https://github.com/eddyizm/tempo/pull/44
* feat: Add Turkish localization (values-tr) by @mucahit-kaya in https://github.com/eddyizm/tempo/pull/50
* chore: adding a note/not fully baked label to the sync user play queue setting by @eddyizm in https://github.com/eddyizm/tempo/commit/8ed0a4642bd0cd637c65e3115142596331fa7ef7
* fix: moved hardcoded italian save text to string template, updated with english and italian language xmls by @eddyizm in https://github.com/eddyizm/tempo/commit/26a5fb029a07752c9c0db0d08a89afd638772579


## New Contributors
* @mucahit-kaya made their first contribution in https://github.com/eddyizm/tempo/pull/50

**Full Changelog**: https://github.com/eddyizm/tempo/compare/v3.12.0...v3.13.0

## [3.12.0](https://github.com/eddyizm/tempo/releases/tag/v3.12.0) (2025-08-15)
### What's Changed
* [chore]: add German translations for track info and home section strings (#29) by @BreadWare92 in https://github.com/eddyizm/tempo/pull/31
* [chore]: increased "Offline mode" text size, changed its color in dark theme by @jaime-grj in https://github.com/eddyizm/tempo/pull/33
* [chore]: Translations for sections by @skajmer in https://github.com/eddyizm/tempo/pull/30
* [chore]: Update French localization by @benoit-smith in https://github.com/eddyizm/tempo/pull/36
* [fix]: Show placeholder string in TrackInfoDialog fields when there is no data by @jaime-grj in https://github.com/eddyizm/tempo/pull/37
* [feat]: added transcoding codec and bitrate info to PlayerControllerFragment, replace hardcoded strings by @jaime-grj in https://github.com/eddyizm/tempo/pull/38
* [chore]: Update French localization by @benoit-smith in https://github.com/eddyizm/tempo/pull/39
* [feat]: show rating on song view by @eddyizm in https://github.com/eddyizm/tempo/pull/40

### New Contributors
* @BreadWare92 made their first contribution in https://github.com/eddyizm/tempo/pull/31
* @skajmer made their first contribution in https://github.com/eddyizm/tempo/pull/30
* @benoit-smith made their first contribution in https://github.com/eddyizm/tempo/pull/36

**Full Changelog**: https://github.com/eddyizm/tempo/compare/v3.11.2...v3.12.0

## [3.11.2](https://github.com/eddyizm/tempo/releases/tag/v3.11.2) (2025-08-09)


([Full Changelog](https://github.com/eddyizm/tempo/compare/v3.10.0...eddyizm:tempo:v3.11.2?expand=1))

**Housekeeping:**

- [Chore] Added change log.

**Merged pull requests:**

- [Fix] make hardcoded strings in home fragment dynamic [\#27](https://github.com/eddyizm/tempo/pull/22) ([jaime-grj](https://github.com/jaime-grj))

- [Fix] show "System default" language option, sort languages alphabetically, include country when showing language in settings [\#26](https://github.com/eddyizm/tempo/pull/26) ([jaime-grj ](https://github.com/jaime-grj))

- [Fix] check for IP connectivity instead of Internet access [\#25](https://github.com/eddyizm/tempo/pull/25) ([jaime-grj](https://github.com/jaime-grj))

- [Fix] hide unnecessary TextViews in AlbumPageFragment when there is no data, fixed incorrect album release date [\#24](https://github.com/eddyizm/tempo/pull/24) ([jaime-grj](https://github.com/jaime-grj))

- [Feat] show sampling rate and bit depth if available [\#22](https://github.com/eddyizm/tempo/pull/22) ([jaime-grj](https://github.com/jaime-grj))

- [Feat] Fix lyric scrolling during playback, keep screen on while viewing [\#20](https://github.com/eddyizm/tempo/pull/20) ([le-firehawk](https://github.com/le-firehawk))

## [3.10.0](https://github.com/eddyizm/tempo/releases/tag/v3.10.0) (2025-08-04)

**Merged pull requests:**

- [Fix] redirection to artist fragment on artist label click [\#379](https://github.com/CappielloAntonio/tempo/pull/379)
- [Fix] Player queue lag, limits [\#385](https://github.com/CappielloAntonio/tempo/pull/385)
- [Fix] crash when sorting albums with a null artist  [\#389](https://github.com/CappielloAntonio/tempo/pull/389)
- [Feat] Display toast message after adding a song to a playlist [\#371](https://github.com/CappielloAntonio/tempo/pull/371)
- [Feat] Album add to playlist context menu item [\#367](https://github.com/CappielloAntonio/tempo/pull/367)
- [Feat] Store and retrieve replay and shuffle states in preferences [\#397](https://github.com/CappielloAntonio/tempo/pull/397)
- [Feat] Enhance Android media player notification window #400
 [\#400](https://github.com/CappielloAntonio/tempo/pull/400)
- [Chore] Spanish translation [\#374](https://github.com/CappielloAntonio/tempo/pull/374)
- [Chore] Polish translation [\#378](https://github.com/CappielloAntonio/tempo/pull/378)

***This log is for this fork to detail updates since 3.9.0 from the main repo.***
