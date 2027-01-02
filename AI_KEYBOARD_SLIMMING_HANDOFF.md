# AI_keyboard slimming: project state and handoff

Repo: https://github.com/Ahmad-issa1/AI_keyboard (public fork, owner `Ahmad-issa1`)
Main at the time of writing: `046f1b7ce527b3962126db692a01b517fbf232ba` (re-read through the git refs API on Sat 2 Jan 2027, 18:02 +03)
Document written: Sat 2 Jan 2027, 10:52 +03
Status: RUNNING with two agents in parallel. The removal queue is through 8.2, the calculator merged as #21. Instinct works the isolated kept-feature repairs: the emoji repair (#22), `AppLock` (#23), `PanelFocus` (#24) and the `FileImportSniff` check (#25) are merged, the settings cleanup is in verification, and the `CalendarSystems` restore is next. The shell-grants restore is cancelled (7.1, 7.3).
Supersedes: the 1 Jan 2027 20:45 version of this document and everything before it. Those are chronological logs; this is the current state.

Rules live in `AGENTS.md` at the repo root, which every agent session reads. This document holds the state, the queue and the file maps.

## 1. What this document is

You are picking up a staged slimming of Ahmad's Android keyboard fork, cold. Everything below was either measured on the repo, reported by the check workflows named, or recorded as a decision. Two things to read before your first command: `AGENTS.md` at the repo root, which holds the rules every agent session must follow, and this page, which holds the state, the queue and the file maps.

Sections 2 and 3 say where things stand, section 4 what each merged stage removed, section 5 the test-count trajectory, section 6 the working loop, section 7 the standing rules including how two agents share the repo and what is kept or restored, section 8 the queue in order, section 9 what is still undecided, and section 11 the mechanics that already cost hours.

The project goal: make the keyboard lighter and faster on battery and RAM by deleting features Ahmad does not use, while keeping upstream pulls possible. Every stage is its own branch, its own PR, and waits for his explicit merge approval.

Three things to hold onto: never write to `main` directly, never merge without his approval relayed by the main agent, and never start a removal stage on files another agent is working in (7.1). The pipeline is no longer paused. It resumed on 2 Jan 2027 with two agents in parallel: one works the removal stages in queue order, the other isolated kept-feature repairs.

## 2. Current state

`main` is `f8b05bab498fed99d6ee2ecce80dabdc894589fa` ("Fix the emoji suggester and emoji search tests (#22)"), re-read through the git refs API on 2 Jan 2027 at 10:47 +03. It got there from `536de746` in five commits: the #20 squash merge (`b3c7c4f0`), then three direct commits that added and updated `AGENTS.md` and published this page into the repo (`2308f28f`, `0abab12d`, then `b6e10860`), all explicitly ordered by Ahmad and all carrying `[skip ci]` (11.16), then the #22 squash merge.

Nine stages are merged, #13 through #20 and #22, all squash-merged with the PR title only and their branches deleted.

`core:tools` on main: 694 tests run, 160 failing, re-measured on 2 Jan after #21, #23 and #24 merged. The calculator removal took 52 tests with it, all of them passing ones, and left the failing set unchanged name for name. The 160 are the three groups still queued, grouped by class name: clock and date 42, calendar 46, vocab 72. That is the baseline the next stage must not beat. #22 touched no `core:tools` source, and its check read the same failing 160, name for name.

The rest of the unit suite is red on main independently of this work; it was red before the voice stage. Compare failures per test name against a main baseline, never against "green" (11.14).

**Two agents work here now.** Since 2 Jan the other agent owns the removal stages in queue order: it merged 8.1 as #20 and 8.2, the calculator, as #21 on 2 Jan at 12:36. Instinct owns isolated kept-feature repairs: the emoji repair merged as #22 at 10:47, the AppLock repair as #23 and the PanelFocus repair as #24, both at 12:43, and the FileImportSniff repair is in verification. 7.1 is what keeps them apart.

**One open pull request: #21**, the calculator tool (92 files, +437 / -10,805 at head `7aeb28b3`). Nothing else is in flight. On 1 Jan at 20:29 the five stale drafts from the first round (#8 to #12) were closed unmerged; none of their work was lost.

| | Name | Detail | Value |
| --- | --- | --- | --- |
|  | main | the only active line, f8b05bab | kept |
|  | calculator-removal | #21's branch, head 7aeb28b3 | the other agent's, in flight |
|  | calc-removal | #10's branch, closed 1 Jan 20:29 | reference only |
|  | calc-2 | #11's branch, closed 1 Jan 20:29 | reference only |
|  | batch1-rust-and-languages | #8's branch, closed 1 Jan 20:29 | reference for the Rust engines |
|  | pr-check | #9's branch, closed 1 Jan 20:29 | reference for the CI fix |

The branch list was read through the git refs API at 10:48 on 2 Jan (a 404 means gone), because the branches page lags deletions. #22's branch is already deleted and does not appear in it. `full-suite-baseline`, `v6-rust-calc-urlcleaner-snippets` and `badges` are deleted. The four closed branches are reference material, not work in progress, and `AGENTS.md` names them read-only: do not merge, revive or push to any of them. The converter stage that needed `calc-removal`'s and `calc-2`'s call-site maps has merged, so what is left in them is history.

## 3. Merged stages

Numbers are from the GitHub API (files, additions, deletions) and from each stage's own check workflow (`core:tools` tests run / failing, parsed from the JUnit XML).

| | Name | Detail | Value |
| --- | --- | --- | --- |
| 13 | Voice typing, Music ID, FUTO swipe | 297 files, +479 / -41,234 · merged 08:34 · adc1cd44 | did not compile |
| 14 | Unblock the core:tools unit tests | 2 files, +0 / -244 · merged 09:23 · f8400b94 | 900 / 227 |
| 15 | Wikipedia formula folding (math) | 5 files, +5 / -108 · merged 10:26 · 5610f3ee | 900 / 226 |
| 16 | Offline dictionaries | 31 files, +10 / -2,922 · merged 11:35 · b39830c3 | 854 / 191 |
| 17 | ZIM reader | 20 files, +32 / -3,852 · merged 12:25 · 0630f882 | 811 / 181 |
| 18 | Contact chip | 11 files, +23 / -536 · merged 12:46 · 15b37819 | 802 / 175 |
| 19 | Weather tool | 54 files, +107 / -2,908 · merged 19:35 · 536de746 | 168 failing |
| 20 | Converters and Numbat | 78 files, +44 / -6,656 · merged 2 Jan 04:14 · b3c7c4f0 | 746 / 160 |
| 22 | Emoji suggester and emoji search tests | 4 files, +129 / -118 · merged 2 Jan 10:47 · f8b05bab | core:emoji 74 / 0 · core:tools 746 / 160 (unchanged) |
| 23 | AppLock: drop the dead AI memory lock target | 1 file, +0 / -4 · merged 2 Jan 12:43 · 8797adf | AppLockTargetsTest 14 / 0 · core:tools 746 / 160 (unchanged) |
| 24 | PanelFocus: the Gallery panel's Tab ring | 1 file, +2 / -2 · merged 2 Jan 12:43 · 5784236 | PanelFocusRegionsTest 3 / 0 · core:tools 746 / 160 (unchanged) |
| 25 | FileImportSniff: the WhatsApp pack sniff check | 3 files, +457 / -11 (one source file: the test method and its import, -11) · merged 2 Jan 17:33 · 26e1346 | FileImportSniffTest 30 / 0 · core:tools 694 / 160 (unchanged) |
| 26 | Remove the check scaffolding #25 carried in | 2 files deleted, no source touched · merged 2 Jan 17:38 · ed3dc4a | removes `wmkb-sniff.yml` and `apply/result.txt` from `main` |
| 27 | Settings search: stale rows, the assistant row, the Clipboard hub | 9 files, +39 / -111 · merged 2 Jan 18:00 · 046f1b7 | app suite 6824 / 311 (from 6825 / 317, no settings class failing) · core:tools 694 / 160 (unchanged) |
| 28 | Restore the two gutted `CalendarSystems` bodies | 1 file, +9 / -2 · open 2 Jan 18:02 | DateSuggestTest 15 / 0 · DatePhrasesTest 13 / 0 · core:tools 694 / 129 (from 160) |

Note on #18: the pipeline agent reported "9 files, +23 / -320" from its local dry run. GitHub says 11 files and -536. Record the API numbers, not the dry-run numbers; that gap is exactly what the verification rule in 7 exists for.

Note on #20: the API reads 78 files, +44 / -6,656, and its check reported 746 tests run / 160 failing against the 168 baseline, with no new failures. It also repaired stale weather references in four test files (`NetLogViewTest`, `OnboardingGraphTest`, `DataSaverSettingsTest`) so the app unit-test source would compile, and it kept the calculator in full so that removal could be its own stage.

Two direct commits to `main` happened on 1 Jan at 23:12, before #20: the other agent added and then deleted `.github/workflows/wmkb-check.yml`, net zero change but against the rule that every change is a branch and a PR (11.16). The `AGENTS.md` and handoff-doc commits on 2 Jan (`2308f28f`, `0abab12d`, `b6e10860`, and the docs commit that carries this update) are the different, owner-ordered case.

## 4. What has been removed so far

### 4.1 PR #13 - voice typing, Music ID, FUTO swipe (297 files, +479 / -41,234)

The largest stage by far, and the only one that removed a whole Gradle module.

- `core:voice` (122 files): whisper, sherpa, vosk, asr4all, parakeet, moonshine, kokoro, speech, punctuation, VAD, denoise, opus, wav, mics, recorder, plus the module's build wiring (`include(":core:voice")` and its four dependency lines, the two entries in the root build lists, the LitertWhisperRuntime proguard keep).
- Five engine modules and their gates: speech, whispervulkan (including its prebuilt `.so`), opus, sherpaqnn, vosk. `native/gates.json` went from 41 gates to 36; `settings.gradle.kts` includes modules from that file, so removing a gate removes the module. `webrtc` was kept: it is the library behind PairDrop in Send files, not voice.
- The FUTO swipe (glide) engine, which lived inside `core:voice/futoswipe`, and the ExecuTorch runtime (`core:voice/executorch`). Both were shared with non-voice code; Ahmad chose to delete them and accept the loss. The ExecuTorch attribution row in About is the only visible trace that went with it. Restoration path for FUTO is recorded in 11.12.
- Music ID: `feature/ime/music`, `core/tools/music`, the app screens and settings, its strings, drawables, asset layout, `ToolbarTool.MUSIC_ID` and every `when` branch that named it, `ProviderTool.MUSIC`, the settings-search entries, the net-log and tool-colour rows.
- The music notation layout `assets/layouts/music.wmlayout.json` and the `"music"` pseudo-language in `core/language/Language.kt` that existed only to hold it. Removing the language def is what fixed the one `core:language` test the branch broke (`LanguageRegistryTest > every language layout id is a real built-in or asset layout`).
- The dictation subsystem in `WMKeyboardService.kt` (about 3,700 lines), the voice surfaces (`VoicePanel`, `VoiceToolbar`, `VoiceBarLayer`, `VoiceStripBar`, `FieldVoiceStatus`, `FieldVoiceMic`, `StripMicChip`), read-aloud (`READ_BACK`, `stopReadBack`, `toggleReadBack`), every voice settings screen, the voice half of `PrivacyVoiceClipboardScreens`, the provider pages' voice branches, the voice storage category, the voice model importer (`HuggingFaceImport.kt`), the voice "facts" in `ProviderSummary`, `ProviderProbes`' transcription branches, `VocabularyScreens`' speaker, `DownloadProgressFlows.whisper`, the About attribution blocks, `ResidentModels`' 14 voice entries.
- Mic cluster: `VoiceInputActivity`, `MicPermissionActivity` and its manifest trampoline, the `WmRecognitionService` manifest block, the `SystemVoiceComponents` recognizer entry, `PermissionDisclosure`'s microphone row, the AI chat mic button, the assist menu's voice wiring.
- Tests and CI: the voice test classes, plus the mic and AI-speech tests that covered deleted classes, and three speech-export workflows with their `tools/` directories. `DictationLanguagesTest` and `RomanizedDictationTest` were kept because the production code they cover stayed.
- Kept on purpose: the `RECORD_AUDIO` `tools:node="remove"` line in the manifest (a build-time strip that guards library merges), the clipboard image and screenshot paths, Arabic and English input paths, translation, emoji, plugins, the shell/Shizuku grants, and the AI chat (slated for a later stage).
- One guard was restored rather than weakened: `geminiFieldKey()` in `WMKeyboardService`, which keeps the live-translation field-change check working. Do not remove it again.

### 4.2 PR #14 - unblock core:tools (2 files, +0 / -244)

`core:tools`' unit test sources did not compile on main (`PronunciationStore` and `StarDictFormat` were already gone), so zero tests ran there. Deleting the two orphaned test classes (`PronunciationsTest`, `StarDictFormatTest`) made the module compile and run: 900 tests, 227 failing. That 227-item list is what the whole stage queue is built from.

### 4.3 PR #15 - Wikipedia formula folding (5 files, +5 / -108)

The math stage. `LatexMath.plain` is stubbed to an empty string, so the Wikipedia panel's formula folding was dead; the stage removed the folding and its one test. 227 failing became 226.

### 4.4 PR #16 - offline dictionaries (31 files, +10 / -2,922)

- `core/tools/offlinedict` (OfflineDictionaries, OfflineDictionaryDownloads, DictCc, WmDictFile) and `core/tools/yomichan` (YomichanDictionaries, YomichanImport, YomichanFormat, JapaneseDeinflector), with their four test classes.
- The app screens `OfflineDictionarySettings` and `ImportedDictionarySettings`, the storage category, the download-notifier flow, the provider page and summary blocks, the `WMApplication` attaches, `LookupActivity`'s dictionary state, `SearchCompletions` in `feature:ime`, and the completion hooks in `DictionaryPanel` and `TranslatePanel`.
- The dictionary-source enum members those packs fed (`OFFLINE_WIKTIONARY`, `OFFLINE_WORDNET`, `OFFLINE_BENGALI`, `OFFLINE_LANGUAGES`, `IMPORTED`) with their labels, descriptions and fetchers. Offline dictionaries were first-class lookup sources, so this stage changed the lookup panel, not only settings.
- Unused string resources were left in place on purpose; a strings sweep can come later.

### 4.5 PR #17 - ZIM reader (20 files, +32 / -3,852)

- `core/tools/zim` (Xz, ZimArticle, ZimBytes, ZimFile, ZimLibrary) and its three test classes, `app/ZimFilesSettings.kt`, `core/vocab/Zstd.kt` and `ZstdTest` (ZimFile was Zstd's last caller outside vocab).
- The whole "files" place in the Wikipedia tool: `WikiPlace.FILES`, `WikiSource` and `places()` in `core/settings`, the `wikiSource` field and its preference key, the source dropdown, `WikiPlaceChip`, the "search in the other place" plumbing on the wiki UI states, and the offline build's rule that kept the Wikipedia tool only when a ZIM file was enabled. The tool now always searches online.

### 4.6 PR #18 - contact chip (11 files, +23 / -536)

- `ContactPhones` and its test (already gutted upstream: `match()` and `startingWith()` both returned null), the chip path in `SmartSuggest` (`Kind.CONTACT`, `ToolPrefill.Contact`, `detectContact`, the `@contact` search target), the call face and message button in the suggestion chip and keyboard screen, the phone read in `WMKeyboardService`, the dialer / SMS / WhatsApp / Telegram / Signal intents, the two smart-chip settings with `ContactMessageApp` and their preference keys, the two settings rows, and the `CONTACT_PHONES` permission disclosure.

### 4.7 PR #19 - weather tool (54 files, +107 / -2,908)

- The whole weather tool, across `feature/ime`, `core`, `app` and `feature/tools`: `WeatherClient`, `EventWeatherRules` and their two test classes, `WeatherOutlook` and `WeatherEventForecast` (the forecast views), `EventWeather`, the panel and its detail screen, the settings class with its weather-only keys (`fahrenheit`, `autoFetch`, `showMoon`, the refresh-minutes limit, "weather on events"), the smart-chip weather family, and the toolbar, search, icon and onboarding entries that pointed at it.
- The calendar's event-weather subsystem went with this stage, not with the calendar stage: the forecast source, the per-event chip, the day forecast, the forecast panel actions (about 200 lines in `CalendarController`), `CalendarUi`'s weather map, four `CalendarAction` entries, the badge in `CalendarPanel`, and the parameter threaded through `CalendarDayFace`. That is why the calendar stage is 46 failures and not 52.
- The AI assistant's weather tool was removed here too, not deferred: its executor was local and called the deleted client, so it could not outlive the tool. Leaving it would advertise something that cannot answer.
- `GeoPlace` moved out of the deleted client into a file of its own, because the world clock's online search still imports it. That search is itself gutted upstream, and the clock stage follows the converters in the queue (8.3), so the type will most likely go with it.
- The place dialog lost its search box for every caller, not only for weather, because the geocoder behind it is dead upstream. Manual name, latitude and longitude, and "use my location", all stay.
- The saved place survives as a plain place setting with the same preference keys, because three things still read it: the compass, the Location tool and the auto-theme sun trigger. Its editor moved onto the compass screen, so the qibla warning no longer jumps to a tool that no longer exists.
- Deliberate leftover: a dead "weather chip" policy row in the data saver screen. It is harmless and gets its own tiny cleanup later.
- Verified on the branch: the app assembles clean (exit 0), and `core:tools` runs 168 failures against 175 on main, the difference being the deleted weather tests, with no new failures.

### 4.8 PR #20 - converters and Numbat (78 files, +44 / -6,656)

The first stage built by the other agent, merged 2 Jan at 04:14 +03. It cleared the biggest small entry of the old queue, the one the earlier version of this page called 8.1.

- The unit converter (`UNIT_CONVERT`) and the currency converter (`CURRENCY`): their panels, settings, tools, manifest aliases, shortcuts and doc shots, plus about 105 references across 20+ files (`CurrencyClient`, `RatesImport`, `PastedRatesStore`, `RatesText`, `UnitConvert`, `Numbat`, `CompoundUnits`), the utility tool panels, `RatesPasteSettings`, the tool detail screens, settings search, tool icons and colours, the two `ToolbarTool` members, `Extensions`, `FloatingAction`, `SmartSuggest`, `HardwareShortcuts`, `KeyboardState`'s `PanelMode`, `WMKeyboardService`, `FloatingAppletUi` and `ThemePreviewSandbox`.
- The converter AI tools (`CONVERT_CURRENCY`, `CONVERT_UNITS`), currency plugin reply parsing, the currency provider types and settings, the pasted-rates and rate-source code, and the smart currency and units chips.
- The converter tests: `NumbatRoutingTest`, `RatesImportTest` and `CompoundUnitsTest` in the app module, plus the converter parts of `NewToolsTest`, `SmartSuggestTest`, `PluginRepliesTest` and `ProviderFrameworkTest`. `RatesImportTest` was the 7-failure Julian Day 0 class the previous version of this page listed as a repair; it went with the converter instead.
- Kept at that point: the calculator in full (`CALCULATOR`, `CalcEngine`), which is what let #21 take it as a separate stage, and the `numbat` gate, `feature/numbat`, `native/numbat-jni` and its `FeatureLibraryInfo` row, which waited for the gates pass and are now #21's to remove.
- Its own check: `:app` (both Kotlin tasks), `:feature:ime`, `:feature:tools`, `:core:settings` and `:core:common` compiles exited 0; `:core:tools:testDebugUnitTest --continue` gave 746 / 160 with no new failures.

### 4.9 PR #22 - emoji suggester and emoji search tests (4 files, +129 / -118)

The first Instinct-side repair, merged 2 Jan at 10:47 +03. All four files are in `core/emoji` and in `feature:ime`'s tests.

- Root cause: the V6 upstream port moved the emoji suggester and the emoji search onto a drifted Rust path, so the Kotlin classes the tests exercise no longer matched the code that ran. Both were restored to the merge-base Kotlin: `EmojiSuggester.kt` (+11 / -34) and `EmojiSearch.kt` (+85 / -45).
- The 5 search-switch tests in `EmojiSearchKeysDownTest` (+14 / -20) and `MediaTabsTest` (+19 / -19) now assert the emoji-only panel, which is Ahmad's decision: the search switch shows emoji results only, and GIF plus STICKER stay in `RemovedCustomTools`.
- The `EmojiSearch.kt` restore also fixed the 3 `EmojiStemSearchTest` failures, which had the same root cause.
- Its own check: `:core:emoji` 74 tests / 0 failing, `EmojiSuggesterTest` 16 / 0, `EmojiSearchKeysDownTest` plus `MediaTabsTest` 19 / 0, `:app` compile exit 0, and `:core:tools` 746 / 160 identical to the baseline name for name.
- Scaffolding stripped before the PR; squash-merged with the title only, branch deleted.

## 5. Test-count trajectory

`core:tools` is the only module this pipeline measures per stage, because it is where the classified failures live. The numbers come from each stage's check workflow, which runs `:core:tools:testDebugUnitTest --continue` and parses the JUnit XML.

| | Name | Detail | Value |
| --- | --- | --- | --- |
|  | main before #13 | test sources did not compile | 0 / 0 |
|  | after #14 | the working list | 900 / 227 |
|  | after #15 | math | 900 / 226 |
|  | after #16 | dictionaries, 35 failures | 854 / 191 |
|  | after #17 | ZIM + Zstd, 10 failures, 43 tests deleted | 811 / 181 |
|  | after #18 | contact chip, 9 tests, 6 failing | 802 / 175 |
|  | after #19 | weather, 7 tests deleted, 175 -> 168, no new failures; the run count was not parsed for this stage | — / 168 |
|  | after #20 | converters + Numbat, 8 tests deleted, no new failures | 746 / 160 |
|  | after #22 | emoji repair, no `core:tools` source touched | 746 / 160 |

The expected delta for a stage is the sum of the failures of the classes it deletes. If a stage comes in higher than that, something it meant to delete survived, or it broke something new. That check is not optional; 11.2 is what happens without it. After #20 the arithmetic closes exactly: 160 failing on main is clock and date 42, calendar 46 and vocab 72, the three groups section 8 still lists. #22 left `core:tools` alone, so that split still holds.

The app module and the other modules are measured differently: run the per-module matrix and compare failing test names against a main baseline. The last app measurement (stage #13, head `358625b7`) was 318 failing with zero names outside main's 412-name list.

## 6. The working loop

Read this before your first command. The mechanics below are the ones that work on this repo; several obvious alternatives do not, and section 11 says why.

### 6.1 Access

- There is no git credential in the environment and no usable GitHub token. `gh` is not authenticated. All writes go through the GitHub web UI in the cloud browser, signed in as Ahmad, or through a GitHub Actions job on the branch (6.3).
- Acquire a fresh cloud browser lease at the start of every run; a previous lease expires after about an hour and is released when the run ends. Guidance first: `tools cloud_browser guidance --url https://github.com/Ahmad-issa1/AI_keyboard/`.
- Reads do not need the browser: the public API and `raw.githubusercontent.com` serve the repo. For anything just pushed, read through the contents API at the commit SHA (11.5).
- `AGENTS.md` at the repo root is part of the loop, not an extra. Every session reads it automatically, and it holds the rules (Git, execution and CI waiting, verification before a PR, removal doctrine, GitHub gotchas, reporting). This page holds the state, the queue and the file maps.

### 6.2 Branch

Create it from `main` in the UI: `https://github.com/Ahmad-issa1/AI_keyboard/branches` -> New branch. One branch per stage, named after the stage (`zim-removal`, `contact-chip`, `weather-removal`, `converter-removal`, `calculator-removal`).

### 6.3 Payload: how a change set lands

A workflow file on the branch applies the change set and pushes it. This replaced hundreds of per-file UI operations and is the only practical way to do a stage.

1. Build a tar.gz in the workspace box containing `delete.txt` (one repo-relative path per line, directories allowed), `files/...` (complete new contents of edited files, mirrored paths), optional `patch.diff` (unified diff, `git apply -p1`, for huge files), and `message` (the commit message).
2. Base64 the tarball and embed it in a small workflow, `.github/workflows/wmkb-applyN.yml`, which checks out the branch with `permissions: contents: write`, decodes the payload, `rm -rf`s the `delete.txt` paths, runs the edit script, commits and pushes. Copy the shape of the last working one; keep the retry loop that fetches, rebases onto `origin/<branch>` and pushes up to five times.
3. Create that workflow file through the UI: navigate to `/new/<branch>/.github/workflows` (the directory only, never the filename), fill the `File name` box, insert the YAML into `.cm-content` with `document.execCommand('insertText', false, text)`, commit. A workflow's own token cannot create or edit files under `.github/workflows`; that is why this step is manual.
4. Verify the tree after the run, not just the workflow log: fetch the file through the contents API and check the deletions are gone. Payloads fail silently in several ways (11.7, 11.8).
5. Let the next payload delete the previous `wmkb-applyN.yml`. Before the PR, one payload or a few UI deletions must remove every `wmkb-*` workflow and the `apply/` directory.

### 6.4 Check: what proves a stage is ready

A check workflow on the branch runs, in one job:

```
./gradlew :core:tools:testDebugUnitTest --continue
./gradlew :app:compileIntlDebugKotlin :app:compileIntlDebugUnitTestKotlin --no-build-cache
```

and publishes `apply/<name>.txt` with both exit codes, the first `e:` and `FAILED` lines of each log, and the JUnit parse (`core:tools tests run: N, failing: M`). Runs take 8 to 12 minutes. Read the file through the contents API at the head SHA.

`--no-build-cache` is not optional. Without it, `:app:compileIntlDebugKotlin` is served from the Gradle cache for modules a payload just touched, and reports zero errors on a tree that does not compile (11.4).

The check is necessary but not sufficient: the release path is a different build. The PR's `build-custom-apk.yml` job ("Build Custom Slim Rust APK") assembles `:app:assembleIntlRelease -Pwmkb.enableFdroid=true -Pwmkb.enableNpu=false -Pwmkb.abi=arm64-v8a`, which is what catches R8 and release-flavour breakage. Treat it as the real gate.

### 6.5 PR

1. Delete the scaffolding: every `wmkb-*` workflow and every `apply/` file, through `https://github.com/Ahmad-issa1/AI_keyboard/delete/<branch>/<path>`.
2. Open the PR from `https://github.com/Ahmad-issa1/AI_keyboard/compare/main...Ahmad-issa1:AI_keyboard:<branch>?expand=1`, fill the title and body, submit. If the form refuses with "Your submitted title and description could not be recovered", submit the page's own form with its fields filled rather than the button (that worked when the button did not).
3. Verify the numbers in the PR against `main` at that moment: files, additions, deletions, and the check's test delta. Report the link and the delta to the main agent.
4. Do not merge. Do not mark anything merged. Ahmad's approval comes back through the main agent.

### 6.6 Merge, once he approves

Squash merge, commit message is the PR title only (clear the extended description in the dialog), then delete the branch. Verify the new `main` SHA and report it with the merge commit.

## 7. Standing rules

### 7.1 Two agents work in parallel

- The other agent owns the removal stages, in the queue's order. It merged 8.1 as #20 on 2 Jan and has 8.2, the calculator, open as #21. Instinct owns isolated kept-feature repairs. The emoji repair merged as #22 on 2 Jan, and the `AppLock` and `PanelFocus` repairs as #23 and #24 at 12:43. The `FileImportSniff` repair merged as #25 on 2 Jan at 17:33, and the scaffolding it carried is #26. The settings cleanup merged as #27 at 18:00: the stale rows and strings, the assistant's search row deleted with its strings kept, and the Clipboard hub row restored - the positional `filterIndexed` in `RootEntries.kt` had been dropping it, and the Tools row with it; Ahmad decided the Tools hub stays out because many of its tools are removed. The `CalendarSystems` restore, which the clock stage hands to this side (8.3), is open as #28. What is left after that is the dead weather-chip row in the data saver. `LanguageRegistry` needs no repair after all: `core:language` is 821 tests with 0 failing on main, so the one-failure entry in the queue was stale. The shell-grants restore is cancelled: Ahmad decided he does not want the Shizuku features at all, and `core/shell` is deleted as its own removal stage.
- The split is by files, not by intention. Every removal stage edits the same shared wiring (`ToolbarTool`, `Extensions`, the settings-search tables, tool colours and icons, doc shots), so two removal stages at once collide whichever ones are picked. The repairs were chosen because they touch nothing a removal touches.
- A removal stage must not start on a file a repair owns, and a repair must not touch a file a removal owns. Check this page's file maps and the live branch diff before starting, and say which files you will touch before you touch them.
- Both sides cut their branch from current `main` and verify against current `main`, as `AGENTS.md` requires. Merges land one at a time with Ahmad's approval, and whichever lands second re-verifies against the new `main` and recomputes its numbers (11.2).
- If a repair and a removal need the same file, the removal waits. Repairs are small and finish in a run or two; a removal rebuilt on top of a half-finished repair costs a whole afternoon.
- Known footprints, so the next session can check instead of guess: the emoji repair touched `core/emoji` and two `feature:ime` test files and is merged as #22, the shell-grants restore is 3 files brought back from upstream, and the weather-chip cleanup is one row in the data saver screen. Later waves must re-check before they touch `core/emoji` or the shell-grant code.

### 7.2 Standing rules

- Never write to `main` directly. Every change is a branch plus a PR. The one exception is the `AGENTS.md` commit Ahmad asked for by name on 2 Jan: one file, owner-ordered, `[skip ci]` (11.16).
- No force push, ever. To bring a branch up to date with `main`, merge `origin/main` into it through a payload, and re-verify the result (11.2).
- No merge without Ahmad's explicit approval, relayed by the main agent. The approval is per PR, not standing.
- Merge is squash, title only, then delete the branch.
- Each stage deletes the feature and everything tied to it. Do not repair a feature that is going away; that is his standing rule for failures caused by unwanted features.
- Remove the checks for what you remove, keep every check for what stays, and list the removed checks with reasons in the PR body.
- Verify every PR's numbers against the current `main` before opening it: files, lines, and the test delta.
- One pipeline owner at a time. If you find another agent on your branch, stop and report.
- Ask before touching anything outside the stage's scope, especially a kept feature's screen or a permission.

### 7.3 What is kept, and what gets restored

- Kept, do not remove: plugins (Python), translation with all its languages, emoji, clipboard images and screenshots, the Arabic and English paths and layouts, the shell grants (Shizuku), the saved-place setting (compass, Location tool, auto-theme), and the image paths a kept feature actually uses (the narrowed form of the old GallerySaver/MediaPrep line, below).
- Shell grants (Shizuku): **restore cancelled, decided 2 Jan 2027** (7.1 records it). Ahmad decided he does not want the Shizuku features at all - no screenshots, no screen reading, no system buttons - so the three files stay deleted and `core/shell` is deleted as its own removal stage. This replaces the earlier "restore required" decision of the same day.
- `GallerySaver.write()` and `MediaPrep`'s `sweep()`, `sweepSent()` and `copyTags()`: **restore cancelled, decided 2 Jan 2027 at about 09:53**. They stay deleted. His reasoning: the only image feature he cares about is clipboard images, which are untouched and working; saving an image from the keyboard is useless to him; and he accepts temporary-file accumulation and the loss of EXIF (date, location, camera settings) on saved images.
- `MediaPrep` stays gutted. `decode()` already works, so nothing needs it back.
- What the gallery stage must do about it (8.6 item 3): before deciding the fate of the "save image" button, check whether the camera, document-scan and QR save paths route through `GallerySaver.write()`. Delete the button and its path only if nothing kept needs it. If a kept path does route through it, restore only what that path needs and leave the rest deleted.
- `AGENTS.md`'s "Kept - do not remove" list still names "GallerySaver/MediaPrep image paths". That line predates this decision. Read it as covering only the paths a kept feature uses, and ask Ahmad to align the file when the gallery stage starts (9).

## 8. The queue, in order

The order is Ahmad's, and each entry is one stage and one PR unless stated otherwise. 8.1 is done and 8.2 is in flight under the other agent; everything below keeps its order. The calculator took slot 8.2, which the previous version of this page gave to the clock stage, so the clock, calendar, vocab and wave numbers each moved up by one. The order itself did not change.

### 8.1 Currency and unit converters - DONE, merged as #20

Merged 2 Jan 2027 at 04:14 +03: 78 files, +44 / -6,656, merge commit `b3c7c4f0`, branch deleted. What it removed is in 4.8. The two closed calculator branches it used for its call-site maps (`calc-removal`, `calc-2`) are history now.

### 8.2 Calculator tool - DONE, merged as #21

Merged 2 Jan 2027 at 12:36 +03: 92 files, +557 / -10,805, merge commit `f850798`, branch deleted. At head `111cb38af` (base `0abab12d`) the API reads 92 files, +557 / -10,805; the PR body's "90 files, +90 / -10805" was its state at the rebase, so record the API numbers. It removed the calculator end to end:

- `ToolbarTool.CALCULATOR`, `PanelMode.CALCULATOR`, the calculator state and settings (`calcDegrees`, `calcPrecision`), the toolbar, extension and shortcut entries, settings search, icons, detail screens and doc shots.
- The calculator UI files (`CalcSheetController`, `KeypadSum`, `MathToolPanels`, `MathSheetPanel`, `MathGraphPanels`, `PaperMath`), the math engine files in `core:tools` (`Math*.kt`) and their tests.
- The calculator smart-chip family (`ToolPrefill.Calc`, `Kind.CALC`, `Family.CALC`), with the smart chips kept working without a tool, and `AiTools.CALCULATE` with its runner.
- The `numbat` gate, `feature/numbat`, `native/numbat-jni`, its bundled `.so` files and its `FeatureLibraryInfo` entry, which #20 left behind for this stage.
- Kept: `CalcEngine.kt`, `SnippetMath.kt`, the Rust `calc_engine` and their tests, plus the solar times calculator and the periodic table.

Its own run reported 694 tests and 160 failures on the branch, all baseline, with 52 calculator tests removed and no new failures. The temporary IME and app compile run first caught compile errors in `KeyboardScreen.kt`; they were fixed in `543635256` and `7dc9202b9` (the smart-chip `open` action now returns `Unit`). Before merge, both checks on head `111cb38af` were green: "Build APK and smoke test on the emulator" (09:04 to 09:20 UTC: ARM64 fast APK built, keys typed text into the search field, no crash) and "Build Rust Engine & ARM64 Slim APK".

### 8.3 Clock and date (42 failures)

`DateSuggestTest` 15, `DatePhrasesTest` 13, `ClockLogicTest` 11, `LocalDayParseTest` 3.

One coupling to know before starting: the world clock's online search imports `GeoPlace`, the type lifted out of the deleted weather client in #19. That search is already gutted upstream, so expect the type to go with this stage. Check who else imports it first; the saved place does not.

**Scope, settled with Ahmad on 2 Jan 2027 - full clock excision.** This stage is not the narrow clock-only cut: it removes the clock feature completely, including the places it touched kept features, and keeps the shared UI pieces. In:

- the 21 files under `core/tools/src/main/java/com/wasimaster/wmkeyboard/core/clock/`;
- `app/ClockScreen.kt` and `app/ClockScreenPlanner.kt`, and `feature/ime/.../clock/`;
- the alarm and timer plugins, `Pomodoro`, the AI alarm tools, the clock section of Backup, the exact-alarm permission rows, the timezone search in the macros, the clock status icons, and the clock help shots;
- `ClockLogicTest` (11) and `LocalDayParseTest` (3).

Out: the shared `ui/clock` components stay, because kept screens draw them.

Acceptance: `core:tools` goes from 694 run / 160 failing to **623 run / 146 failing** - 14 clock tests deleted, 14 failures gone, and the 57 passing clock-stack tests that go with their classes. Every stub under those two test classes is clock-only - `DateMath` (`LocalDay.parse`, `civilToDays`, `workdays`), `ClockFormats` (`time`, `iso`, `deltaLabel`, `stopwatch`, `countdown`), `ZoneCatalog` (`search`, `isPlace`, `parseOffset`, `abbreviations`, `utcOffsetLabel`), `IcuZoneNames.region`, `OnlinePlaces` - and their only consumers are the clock screens and `feature/ime/.../clock/ClockController.kt`.

**The date tests are not this stage's to delete.** `DateSuggestTest` (15) and `DatePhrasesTest` (13) fail for one shared reason outside the clock package: in `core/tools/src/main/java/com/wasimaster/wmkeyboard/core/tools/CalendarSystems.kt`, `gregorianToJdn` returns `0L` and `bengaliMonthLengths` returns `IntArray(0)`. Both suites build their anchor day from `gregorianToJdn`, and both entry points bail out on a non-positive anchor (`DatePhrases.findAll` on `todayJdn <= 0`, `DateSuggest.find` likewise), so every case fails at once. `DatePhrases.kt` and `DateSuggest.kt` themselves are not gutted; their diff against upstream is upstream's own newer regex work.

`CalendarSystems`, `DatePhrases` and `DateSuggest` all have kept consumers: `SmartSuggest` (the date chip in the suggestion strip), `core/content/.../selection/DateTimes` (the selection action that turns text into a date) and `core/content/.../notes/assist/NoteHighlights` (dates highlighted in notes). Restoring those two bodies is Instinct's repair, open as #28 and cut from current `main`: on today's main it takes `:core:tools` from 694 / 160 to 694 / 129 (the 28 date tests plus `EventWritesTest` -2 and `RRuleTest` -1, which also needed real Julian Day arithmetic), it fixes those three features, and after the clock stage lands it is what takes 146 to 118. The stage must not delete the classes or their tests.

### 8.4 Calendar (46 failures)

`EventWritesTest` 12, `RRuleTest` 10, `OnThisDayTest` 9, `WmCalendarWireTest` 9, `HolidaysTest` 6. Down from the original 52 because `EventWeatherRules`' 6 went with the weather stage (#19), not with this one. `RatesImportTest` (7 failures, Julian Day 0) was listed here as a repair in the previous version; it went with the converter stage (#20), so it is no longer a repair and no longer in any count.

### 8.5 Vocab (72 failures)

`VocabPacksTest` 19, `FlashcardImportTest` 14, `VocabLanguagesTest` 10, `VocabProgressTest` 7, `VocabIndexTest` 6, `VocabPackFileTest` 5, `VocabAutofillTest` 3, `VocabSchedulerTest` 3, `OnlineSourcesTest` 3, `VocabCardFieldsTest` 2. Zstd's 7 went with the ZIM stage.

### 8.6 The large waves, in Ahmad's order

1. Media control, including the music-apps picker screen (about 20 files; the payload was mapped on 2026-12-31 and never applied).
2. Speed test.
3. Photo gallery (its albums already render empty). Its first task is the check in 7.3: does the camera, document-scan or QR save path route through `GallerySaver.write()`? Decide the save button from that answer, then remove the gallery.
4. OCR scanner, the theme copy from a screenshot, and handwriting.
5. Semantic search in clipboard and notes.
6. Local LLM, AI, image generation and upscale. This wave also takes the remaining `LatexMath` math rendering.
7. Indic languages (23: layouts, registration, transliteration). Arabic-script support stays.
8. CJK input methods (Rime and the table import).
9. Home Assistant and the whole smarthome family.
10. KDE Connect.
11. PairDrop. Careful: `webrtc` is PairDrop's library and was deliberately kept when the voice gates went.
12. Stickers, last, because the sticker editor shares the cutout runtime with the OCR and AI waves.
13. Gates pass: remove the remaining unused engine gates and their modules the way the voice stage did.

### 8.7 Per-stage notes worth carrying

- The classification of the original 227 failures lives in section 4.2's consequence: every stage above was sized from that list, so the per-class counts are the expected delta, not an estimate.
- `litert` serves the local LLM, the sticker cutout and semantic search. After those waves the `FeatureLibraryInfo` row still points at the AI screen, which is still valid; it needs no move.
- `onnx` serves the neural phonetic and the Hebrew nikud / Arabic tashkeel rows, none of which are on the removal list.

## 9. Open decisions

1. **Keyman - deferred, not approved.** Ahmad deferred it on 1 Jan 03:01 to its own wave. The approved Indic removal overlaps 148 keyman layouts. The options when that wave starts: restore the 3 keyman files, or delete the module and its 862 `.kmn` layouts. Do not remove keyman before that decision.
2. **The calculator - moved on.** The converter stage merged as #20, and the calculator is #21, open by the other agent and waiting for his approval. The two old drafts (#10, #11) stay closed; their branches are history only.
3. **GallerySaver and MediaPrep - decided 2 Jan.** No restore. The save button's fate belongs to the gallery stage, after the route check in 7.3.
4. **Shell grants (Shizuku) - decided 2 Jan, reversed the same day.** No restore: Ahmad does not want the Shizuku features at all, and `core/shell` goes as its own removal stage (7.1, 7.3).
5. **`AGENTS.md`'s kept line - open, small.** It still lists "GallerySaver/MediaPrep image paths", which now covers only what a kept path uses. Needs a one-line edit from Ahmad when the gallery stage starts.
6. **`AGENTS.md` points at the handoff file - resolved 2 Jan.** The page was published into the repo at `b6e10860`, so the line a cold agent follows now resolves to the repo copy of this page. That copy is what a cold start reads, so it has to be kept current after every stage (7.2, `AGENTS.md` "Current work mode").
7. **RECORD_AUDIO - decided.** The `tools:node="remove"` strip stays in the manifest as a build-time guard; the code paths that requested the permission were removed with the voice stage.
8. **The live-translation field guard - decided.** `geminiFieldKey()` was restored verbatim rather than weakened; keep it.
9. **FUTO swipe and ExecuTorch - decided.** Both deleted with the voice stage; FUTO is restorable from `a2ca2494^` if he asks for it back (11.12).
10. **Strings sweep - deferred.** Unused string resources were left in place through the dictionary, ZIM and contact stages. A later sweep can remove them; they do not break the build.

## 10. After the pipeline

Both of these are recorded plans, not active work.

1. **Fix CI.** The unit suite is red on main before any of this work, and `ci.yml` only runs on `workflow_dispatch`, so a PR does not get a unit signal by default. The plan: add a push and pull-request trigger and pass `--continue` so one failing module does not hide the rest. Do this once main is green after the waves.
2. **Upstream sync watch.** Once main stays green, watch the upstream project this fork tracks, prepare each upstream update as a branch and PR with conflicts resolved toward our deletions, get CI green, and let Ahmad merge. Never auto-merge to main. The upstream remote is not recorded in this document; identify it before the watch starts.

## 11. Lessons that cost time

These are the ones that cost hours, in the order they hurt.

**11.1 One owner per branch.** A previous executor and its successor pushed to the same branch within minutes of each other, both fixing the same lines. The commit landed consistently, but only because the second commit went on top. The repo now runs two agents on purpose (7.1), so the rule is the narrower one that made that safe: one owner per branch and per file set, agreed before the branch is cut, and an executor retired explicitly before another takes its files.

**11.2 A merge of main can silently undo an earlier stage.** The inherited `zim-removal` branch had merged main before #16 landed, and the merge kept the pre-#16 copies of the dictionary files. The tree still contained the `offlinedict` and `yomichan` packages and their four test classes, so merging that PR would have restored the offline dictionaries on main. The tell was in the numbers: its check reported 854 tests / 216 failing, which is 226 minus the 10 ZIM tests, where the expected count was 811 / 181. The fix was to delete the branch, cut a fresh one from `b39830c3`, and re-apply the stage on the clean base. After any merge of main into a branch, recompute the expected counts and compare; a count that is too high means deleted code came back.

**11.3 A missed block in a shared file.** The same inherited branch also failed to compile because a leftover block in `WikipediaPanel` still used `wiki.other`, `WikiPlaceChip` and `onSearchIn`. A stage that edits a big file by line range must be re-read at the head, not assumed.

**11.4 The Gradle build cache hides real errors.** `:app:compileIntlDebugKotlin` reported 14 then 0 errors while the tree had 82 and then 110, because `feature:ime` and `core:tools` were served from the cache. Always pass `--no-build-cache`, and treat the slim release build as the real gate.

**11.5 `raw.githubusercontent.com` serves stale content.** A file pushed a minute ago can still return the previous version, with or without a cache-buster. Read through `https://api.github.com/repos/Ahmad-issa1/AI_keyboard/contents/<path>?ref=<sha>` and decode the base64, or fetch the raw file at an explicit commit SHA.

**11.6 A workflow token cannot touch `.github/workflows`.** A payload that creates, edits or deletes a workflow file is rejected. Workflow files go through the UI as the user. To re-trigger a check, add a new workflow with a fresh name rather than editing the old one.

**11.7 Deletions belong in `delete.txt`, never in `patch.diff` as `--- /dev/null`.** `git apply` is atomic, so one bad hunk discards the whole patch and the payload lands nothing while the workflow still goes green. Verify the tree after every payload.

**11.8 Payloads fail in three more ways.** Push races with a check job that also pushes (fixed by the rebase-retry loop); a base64 string that is three characters short (`base64: error: invalid input`, so verify length `% 4 == 0` and verify the committed workflow file byte-for-byte); and reading the payload from the wrong box (`--script-file` reads the workspace box, not the tools box, so build it there and never paste a long base64 string into a tools-box command).

**11.9 Trigger the check only after the payload commit is visible.** A check triggered while the payload job is still running compiles the old tree. That cost three cycles in one afternoon.

**11.10 A new head cancels the previous head's runs.** Read a run's output before pushing the next commit.

**11.11 Do not cap a published failure list.** `head -200` hides the tail and turns a real comparison into an unverifiable one. Read the JUnit XML.

**11.12 Restoring FUTO swipe, if he asks.** The files were deleted in `a2ca2494` and are retrievable with `git show a2ca2494^:core/voice/src/main/java/com/wasimaster/wmkeyboard/core/voice/futoswipe/<file>`. The `FUTO_SWIPE` enum entry, the `ResidentModels` entry, the `WMKeyboardService` glide branch and the `SwipeFrameTest` assertions went in a later payload. A saved `FUTO_SWIPE` setting must fall back to `BUILT_IN` when read.

**11.13 Small mechanics that save a cycle each.** A heredoc inside a YAML block scalar needs every line indented with the block. `form-input` on the CodeMirror editor reports filled but does not fill; `execCommand('insertText')` does. Replacing an existing file is delete-then-create; an edit through `/edit/` silently commits nothing. The `/new/` URL takes a directory only, never a filename. The GitHub job log viewer is virtualized and unreadable, and the log API needs auth, so diagnostics are published to `apply/*.txt` by a workflow instead.

**11.14 The unit suite is red on main.** Before any of this work, main failed "Unit tests" while every other CI job was green. Compare per test name against a main baseline, never against a green run.

**11.15 `AGENTS.md` changed the reading order.** Since 2 Jan the repo root carries `AGENTS.md`, which every session reads automatically, and it holds rules only. This page holds state, queue and file maps. When the two disagree, `AGENTS.md` wins on rules and a newer decision recorded here wins on state, but say so and ask Ahmad to update the file rather than letting them drift. Its kept list is the line the gallery stage must ask about (7.3), and its first paragraph now points at the repo copy of this page, published at `b6e10860` (9).

**11.16 A direct commit to main has happened more than once, and only one kind is allowed.** On 1 Jan at 23:12 the other agent added and then deleted `.github/workflows/wmkb-check.yml` on `main` with no PR: net zero change, still against the rule, and it moved main's head to `d0d91f7`, which then became the base #20 was measured from. The `AGENTS.md` and handoff-doc commits on 2 Jan (`2308f28f`, `0abab12d`, `b6e10860`, and the docs commit that carries this update) are the allowed kind: Ahmad asked for those files on main by name, docs only, `[skip ci]`. Expect main's head to move for reasons outside the queue, and read the commit before concluding that a stage landed.

## 12. Environment and artefacts

- Repo: `https://github.com/Ahmad-issa1/AI_keyboard`. Android keyboard, Kotlin, Gradle. Modules that matter here: `app`, `feature:ime`, `core:tools`, `core:settings`, `core:common`, `core:language`, `core:content`, `core:intelligence`.
- `AGENTS.md` at the repo root: the rules file, about 56 lines, read automatically by every session. It names `AI_KEYBOARD_SLIMMING_HANDOFF.md` as the state document, which is in the repo since `b6e10860`; that repo copy is the live one (9).
- The other agent's live branch while #21 is open: `calculator-removal`, head `7aeb28b3`.
- Local sparse clone used for reading and writing edit scripts: `/workspace/ak`. It may be behind main; refresh the files you need from the contents API rather than trusting it.
- Stage builders (tar.gz + workflow YAML generators) from the dictionary and ZIM stages: `/workspace/stage2/*.py`. Copy the newest one.
- Earlier handoff logs, useful as history only: the voice-removal handoff (2026-12-31 12:12) and `HANDOFF-79969038.md` (2027-01-01 11:39).
- Check command for a stage, the one that works: `./gradlew :core:tools:testDebugUnitTest --continue` then `./gradlew :app:compileIntlDebugKotlin :app:compileIntlDebugUnitTestKotlin --no-build-cache`. There is no `:feature:ime:compileIntlDebugKotlin`; only `:app` has the Intl flavour.
- Release gate: `build-custom-apk.yml` on the PR, `:app:assembleIntlRelease -Pwmkb.enableFdroid=true -Pwmkb.enableNpu=false -Pwmkb.abi=arm64-v8a`.

## 13. First ten minutes of a cold start

1. Read `AGENTS.md` at the repo root, then this page. The rules are in the file; the state, the queue and the file maps are here.
2. Read `main`'s head through the refs API and confirm it is `f8b05bab` or later. If it moved, find out why before anything else: #21 merged (read the PR and its check), a repair landed, or another direct commit (11.16).
3. Confirm the baseline: `core:tools` on `main` is 746 tests / 160 failing after #20, unchanged by #22, and those 160 are the clock (42), calendar (46) and vocab (72) groups. The rest of the unit suite is red independently of this work (11.14).
4. Find the other agent's position before choosing work: is #21 still open, and which stage is it on next? Do not start a removal stage on its files, and do not let it start on yours (7.1).
5. If #21 is still open, take the repair list (shell-grants restore first, then the small classes in 7.1) or wait; the removal queue starts at 8.3 the moment it merges. Before opening any PR: delete the scaffolding, verify the tree, verify the numbers against current `main`, and report to the main agent.


