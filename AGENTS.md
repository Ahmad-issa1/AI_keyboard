# AGENTS.md - rules for AI_keyboard

Android keyboard. Kotlin, ~10% Rust. Public fork of wmkeyboard.
Modules: `app`, `core/{common,settings,tools,content,intelligence,language,input,emoji}`,
`feature/{ime,tools}`.
Project state and work queue live in `AI_KEYBOARD_SLIMMING_HANDOFF.md` - read it first.
This file holds rules only.

## Git

- Never commit to `main`. Every change is a branch plus a PR.
- The one exception: docs-only commits to `main` that the owner orders (`AGENTS.md`, the
  handoff doc). They carry `[skip ci]` in the message.
- Never force push.
- `AGENTS.md` and `AI_KEYBOARD_SLIMMING_HANDOFF.md` reach a branch only by merging `main`.
  Never copy or edit either file on a branch by hand.
- Merge only after the owner's explicit approval for that PR.
- Merge = squash, with the PR title as the ONLY commit message text (clear GitHub's
  prefilled body), then delete the branch.
- Reference branches are read-only - never modify or delete:
  `calc-removal`, `calc-2`, `batch1-rust-and-languages`, `pr-check`.

## Current work mode

- Two executors work in parallel: the other agent owns removal stages in the handoff's
  queue order; Instinct owns isolated kept-feature repairs.
- Before starting any stage, check live branches and the handoff's file maps so the two
  sides never touch the same files.
- One stage = one branch = one PR, smallest first.
- The repo-root `AI_KEYBOARD_SLIMMING_HANDOFF.md` is a snapshot of state and queue - check
  its Written timestamp and ask the owner for the latest if it predates your session.
- After your PR merges, update AI_KEYBOARD_SLIMMING_HANDOFF.md in a separate docs-only commit
  ([skip ci]): only your stage's section - stage-table row, new main SHA, Written timestamp.
  Never mid-stage, never another stage's section.

## Execution & CI waiting

- Never run `sleep`, polling loops, or watch commands to wait for GitHub Actions, remote
  builds, or external checks.
- After any push or PR open, stop immediately: report the branch/PR link and what was
  pushed, then end the task. CI results come back in a separate message; never wait for them.
- A session that started before `main` was merged into its branch, or before `AGENTS.md`
  changed, is stale: stop and ask the owner for a new session.
- If a local verification command fails due to missing SDK/NDK/toolchain in the cloud
  runner, do not loop trying to rebuild the environment indefinitely; stop after one
  failed check and report the exact error.

## Verify before opening any PR

- Verify against CURRENT `main`, not the handoff's snapshot.
- The Gradle tasks `:app:compileIntlDebugKotlin :app:compileIntlDebugUnitTestKotlin` must
  exit 0.
- `:core:tools` unit tests: zero new failures against current `main`'s baseline.
- Read test results from JUnit XML, never from grepped or truncated log output.
  Compare test lists name-for-name, not by job conclusion.
- A check run's compile step must not be `continue-on-error`.

## Removing features

- A failure caused by a feature the owner does not want is fixed by deleting the feature
  and everything tied to it. Never repair it.
- If a removal touches code a kept feature uses, stop and ask before deleting anything
  shared.
- Kept - do not remove: plugins, translation (all its languages), emoji, clipboard images
  and screenshots, Arabic and English paths and layouts, shell grants (Shizuku),
  the saved-place setting (compass, Location tool, auto-theme).
- GallerySaver/MediaPrep stay gutted per the owner's Jan 2 decision (he uses clipboard
  images only); the gallery stage must first check whether camera, doc-scan and QR saves
  route through GallerySaver.write() before deleting that path.

## GitHub gotchas

- New workflow files: create from the directory page, not a file-named URL (otherwise
  GitHub creates a directory named like the file).
- A workflow added in a push does not run on that push. Trigger it with a follow-up commit.
- The branches listing page lags deletions. Verify with `/git/ref/heads/<branch>`
  (404 = gone).
- `raw.githubusercontent` can serve stale content. Read committed bytes via the contents
  API at the ref.

## Reporting

- Brief report at each meaningful step: what changed, check result, what is next.
- A report is not a stop, EXCEPT when waiting on GitHub Actions/CI, blocked by an
  environment error, or waiting on the owner's decision.


