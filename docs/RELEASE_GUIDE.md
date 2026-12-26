# Release & Tagging Guide (AI Agent Reference)

> **Audience:** AI coding agents (Copilot, Claude, etc.) acting on behalf of the repo owner.
> This is a step-by-step runbook — follow it literally.

---

## Golden Rules

| Rule | Detail |
| ------ | -------- |
| **No direct commits to `master`/`main`** | The pre-commit hook (`scripts/git-hooks/pre-commit`) rejects them. All work goes through feature/release branches + PR. |
| **Single version source** | `version.properties` at repo root (`VERSION_NAME`, `VERSION_CODE`). Never edit `app/build.gradle.kts` version values. |
| **Changelog before release** | `CHANGELOG.md` must have real entries under `## [Unreleased]` before bumping. The bump script validates this. |
| **Annotated tags only** | Tags are `vX.Y.Z` (e.g., `v2.4.0`). Pushing the tag to GitLab builds the signed app. It is published with a click on the `publish` job. |
| **Tag after merge** | The release tag must always point at a commit reachable from `master`. After merging the release PR, **delete the local tag and recreate it on `master` HEAD** before pushing. This guarantees the tag is correct regardless of merge method (merge commit, squash, or rebase). |

---

## Branch Naming Conventions

| Purpose | Pattern | Example |
| --------- | --------- | --------- |
| New feature | `feature/<short-description>` | `feature/haptic-feedback` |
| Bug fix | `fix/<short-description>` | `fix/import-crash` |
| Release prep | `release/vX.Y.Z` | `release/v2.4.0` |
| Hotfix (rare) | `hotfix/<short-description>` | `hotfix/critical-crash` |

---

## Full Release Workflow

### Phase 0 — Merge All Pending Fix / Feature PRs First

> **This step must happen before creating the release branch.** The release branch is a snapshot of `master` at the point it is cut. Any bug fix or feature that should be included in the release must already be on `master` before you proceed.

**Required order of operations:**

1. **Fix / feature work** lives on its own branch (`fix/<desc>` or `feature/<desc>`).
2. **Open a PR** from that branch → `master`. Fill in the body, get CI green, get approval.
3. **Merge the PR** into `master`.
4. **Pull `master` locally** (`git pull origin master`) to incorporate the merged commits.
5. **Only then** proceed to Phase 1 to create the release branch.

```powershell
# Confirm master is fully up to date before cutting the release branch
git checkout master
git pull origin master

# Verify all expected fix/feature commits are present
git log --oneline -10
```

> **Why?** If you create the release branch before merging a fix PR, that fix is absent from the
> release unless you manually cherry-pick or re-merge — both of which are error-prone. Always
> let `master` converge first.

---

### Phase 1 — Prepare the Release Branch

```powershell
# 1. Make sure you are on master and up to date (repeat git pull if needed after Phase 0)
git checkout master
git pull origin master

# 2. Create and switch to a release branch
git checkout -b release/vX.Y.Z
```

### Phase 2 — Review Changes & Write the Changelog

Before writing anything, the AI agent **must** review all changes that will be in this release:

```powershell
# 0. Find the last release tag automatically
git fetch --tags
$LAST_TAG = git describe --tags --abbrev=0 --match "v*"
# (Bash equivalent: LAST_TAG=$(git describe --tags --abbrev=0 --match "v*"))
# If no v* tags exist yet (first release), diff from the root commit:
#   $LAST_TAG = git rev-list --max-parents=0 HEAD

# 1. List all commits since last release tag
git log $LAST_TAG..HEAD --oneline

# 2. List all changed files
git diff $LAST_TAG..HEAD --name-only

# 3. Review a summary of what changed
git diff $LAST_TAG..HEAD --stat

# 4. Review the actual diffs to understand what changed
git diff $LAST_TAG..HEAD
```

Using the review above, write changelog entries under `## [Unreleased]` in `CHANGELOG.md`:

```markdown
## [Unreleased]

### Added
- **Feature Name** - Brief description

### Changed
- **Thing Changed** - Brief description

### Fixed
- **Bug Fixed** - Brief description

### Removed
- (if applicable)
```

**Rules for changelog entries:**

- Start each bullet with `- **Bold Title** - Description`
- Group by `Added`, `Changed`, `Fixed`, `Removed` (omit empty groups)
- Write from a user perspective, not implementation details
- Reference issue numbers where applicable
- Only what a user can notice. Everything else stays in the commit messages, because this text appears on the page where users download the app

### Phase 3 — Run the Bump Script

The script updates `version.properties`, rewrites the changelog, creates a commit, and creates an annotated tag — all in one step.

**Windows (PowerShell):**

```powershell
.\scripts\bump-version.ps1 <major|minor|patch>

# Or explicit version:
.\scripts\bump-version.ps1 2.4.0
```

**Linux / Mac / Git Bash:**

```bash
scripts/bump-version.sh <major|minor|patch>

# Or explicit version:
scripts/bump-version.sh 2.4.0
```

**What the script does automatically:**

1. Reads current version from `version.properties`
2. Computes the new `VERSION_NAME` and increments `VERSION_CODE` by 1
3. Validates that `CHANGELOG.md` has content under `[Unreleased]`
4. Updates `version.properties` with new values
5. Moves `[Unreleased]` entries under a new `## [X.Y.Z] - YYYY-MM-DD` heading
6. Resets `[Unreleased]` to `No unreleased changes.`
7. Creates a git commit: `release: vX.Y.Z (code N)` (uses `--no-verify` to bypass the master-block hook)
8. Creates an annotated git tag: `vX.Y.Z`

> **Note:** The script commits with `--no-verify` internally, but this happens on the **release branch**, not master.

### Phase 4 — Push the Release Branch (Without the Tag)

```powershell
# Push the branch only — do NOT push the tag yet
# Use explicit refspec; NEVER use --follow-tags (it will push the annotated tag)
git push -u origin HEAD
```

> **Warning:** `git push --follow-tags` pushes annotated tags reachable from the pushed commits. Always use the explicit command above to avoid pushing the tag prematurely.

### Phase 5 — Create the Pull Request (AI Agent Fills Everything)

The AI agent is responsible for creating the PR **and writing the full PR body**. Do not leave placeholders — fill in every field from the actual changes.

**Step 1 — Gather context for the PR body:**

```powershell
# Review commits on this release branch
git log master..HEAD --oneline

# List all changed files
git diff master..HEAD --name-only

# Read the new changelog section from CHANGELOG.md
# (the bump script already moved [Unreleased] to [X.Y.Z] - date)
```

**Step 2 — Create the PR** from `release/vX.Y.Z` → `master` using the GitLab API or MCP tools:

| Field | Value |
| ------- | ------- |
| **Title** | `release: vX.Y.Z` |
| **Body** | AI-generated from template below — filled with real data |
| **Labels** | `release` (if available) |

**Step 3 — PR body template (AI fills every section):**

```markdown
## Release vX.Y.Z

### Summary
(1-2 sentence summary of what this release includes — written by the AI from the diff review)

### Changes
(paste the full changelog section for this version from CHANGELOG.md)

### Files Changed
(list the files changed, grouped by category: data/, ui/, viewmodel/, docs/, etc.)

### Type of Change
- [ ] Bug fix
- [ ] New feature
- [ ] Breaking change
- [ ] Documentation update

### Testing
- [ ] `./gradlew test` passes
- [ ] `./gradlew lintDebug` passes
- [ ] All device tests pass, see [Device Tests](docs/TROUBLESHOOTING.md#device-tests) (phone, Android version, result)
- [ ] The device tests of the shrunk build pass, same section (phone, Android version, result)
- [ ] Fill the form with made-up details and open the app switcher: the card shows none of them (Android 13 or newer, screen capture protection switched off)
- [ ] Only if the start or stop code in `MainActivity.kt` changed: open the QR code of a filled form, tap **Share** there and leave Android's share page open. Go to the home screen and come back through the app switcher after 31 minutes: no old details show behind the share page
- [ ] Verified dark mode
- [ ] Verified light mode

### Checklist
- [ ] Changelog entries are complete and accurate
- [ ] `version.properties` updated (VERSION_NAME=X.Y.Z, VERSION_CODE=N)
- [ ] All CI checks pass
- [ ] APK builds successfully
```

> **Key rule:** The AI agent must check the appropriate boxes in "Type of Change" and "Testing" based on what was actually done (e.g., if tests were run and passed, check those boxes). Leave unchecked only items that were not verified.

GitLab does not run the device tests. Run both commands from [Device Tests](TROUBLESHOOTING.md#device-tests) before merging and tagging. A fault found here costs one commit, after publishing it costs a new version.

### Phase 6 — Merge & Retag on Master & Push the Tag

After PR approval and CI passes:

1. **Merge the PR** into `master` (any merge method is safe: merge commit, squash, or rebase)
2. **Retag on the actual `master` HEAD** so the tag points at what shipped:

```powershell
git checkout master
git pull origin master

# Delete the old tag (created on the release branch) and recreate on master
# (2>$null makes this idempotent — safe if the tag was already deleted)
git tag -d vX.Y.Z 2>$null
git tag -a vX.Y.Z -m "Release vX.Y.Z"

# Push the tag to trigger the release workflow
git push origin vX.Y.Z
```

**Bash equivalent** (use `|| true` for idempotence):

```bash
git tag -d vX.Y.Z || true
git tag -a vX.Y.Z -m "Release vX.Y.Z"
git push origin vX.Y.Z
```

> **Why retag?** If the PR was squash-merged or rebased, GitLab creates new commit(s) on `master`.
> The original tag from the release branch would point at a commit that no longer exists in `master`'s
> history. Retagging guarantees the release is built from the code that actually shipped.
> Pushing the `vX.Y.Z` tag to GitLab runs the usual checks and then the `release` job (`scripts/release.sh`), which:
>
> - Checks that the tag is on `master`, matches `VERSION_NAME`, and has a changelog entry
> - Builds the signed APK, and stops if it is not signed with the key of all earlier releases
> - Keeps it as an artifact of the job, together with `mapping-vX.Y.Z.txt.gz`. Nobody has it yet

Write the result of both checks below into the release merge request: phone, Android version, what happened.

- [ ] **Before publishing, by cable:** download the APK from the `release` job and install it over the previous version, with
  `adb -s <serial> install -r Hello-by-QKing-vX.Y.Z.apk`. The profile and the templates are still there.

**Then publish it** with the play button of the `publish` job, which:

- Waits until GitLab has copied the tag to GitHub
- Creates the GitHub release `Hello by QKing vX.Y.Z` with the changelog and `Hello-by-QKing-vX.Y.Z.apk`, first as a
  draft, so phones never find a release without the app

Installed apps look for updates on GitHub, so the release has to be there and not on GitLab. A failed job can be run
again: it replaces any draft for the same tag, so do not keep notes in one. It never replaces a published version, and it
refuses a version older than the latest one.

- [ ] **After publishing, through the app:** take another phone, one that still has the previous version, and update it under
  **Settings → About & updates**. The first phone cannot show this, it already has the new version. If
  `GitHubAppUpdater.kt` changed, also try it on Android 10, and once with flight mode switched on during the download.

If the update through the app fails, tap **View on GitHub** there, open **Releases**, download the APK and install it by
hand. If the version itself is bad, see [Hotfix Process](#hotfix-process-emergency-only).

**Reading a crash report.** The release build shortens the names in the code. `mapping-vX.Y.Z.txt.gz` from the `release` job
turns them back: unpack it with `gunzip`, then run `retrace mapping-vX.Y.Z.txt crash.txt`. `retrace` is in
`cmdline-tools/latest/bin` of the Android SDK. The file is not published on GitHub.

### Phase 7 — Tell the crew

The app does not look for updates by itself. Each technician opens **Settings → About & updates** in the
app, taps **Check for Updates** and follows the steps. In 2.7.3 the button is at the bottom of Settings. The first time, Android asks once to allow installing from this app. For a version it has not seen before,
Google Play Protect asks to scan the app: tap **Scan app**, wait for "This app looks safe", then **Install**.

### Phase 8 — Verify

- [ ] GitHub Release page exists at `https://github.com/H2OKing89/Hello_by_QKing/releases/tag/vX.Y.Z`
- [ ] APK is attached and downloadable
- [ ] Release body contains correct changelog
- [ ] The GitLab jobs `release` and `publish` completed successfully

---

## Release Secrets

Set these in GitLab under **Settings → CI/CD → Variables**, each with the environment scope `release`, **Protected** and
**Masked and hidden**. The tag pattern `v*` has to be a protected tag, otherwise the job does not receive them.

| Variable | Value |
| ---------- | ------- |
| `KEYSTORE_BASE64` | The release keystore: `base64 -w0 qwelcome-release.keystore` |
| `KEYSTORE_PASSWORD` | Password of the keystore |
| `KEY_PASSWORD` | Password of the key `qwelcome` in it |
| `GOOGLE_SERVICES_JSON_BASE64` | The Firebase file of the release app: `base64 -w0 google-services.json` |
| `GITHUB_RELEASE_TOKEN` | A fine-grained GitHub token for the repository `Hello_by_QKing` only, with **Contents: Read and write**. Write its end date into [GitLab CI](GITLAB_CI.md#expires) |

Never replace the keystore. Phones refuse an update that is signed with another key, and the job stops if it is.

---

## Deciding the Bump Type

| When to use | Bump | Example |
| ------------- | ------ | --------- |
| Breaking changes, major redesigns | `major` | 2.3.2 → 3.0.0 |
| New features, non-breaking additions | `minor` | 2.3.2 → 2.4.0 |
| Bug fixes, minor tweaks, dependency updates | `patch` | 2.3.2 → 2.3.3 |

Follow [Semantic Versioning 2.0.0](https://semver.org/).

---

## Quick-Reference: AI Agent Command Sequence

For an AI agent performing a release, here is the exact sequence of operations.
**Steps 21 to 23 belong to the owner:** try the app on a phone, press publish, update a phone through the app.

```text
# ── Phase 0: Land all fix/feature PRs into master first ──────────────────────
0a. For each pending fix/feature:
    a. git checkout -b fix/<desc> (or feature/<desc>) from master
    b. Commit the changes
    c. git push -u origin HEAD
    d. Create PR → master via API/MCP tools
    e. Wait for CI green + approval
    f. Merge the merge request on GitLab
0b. git checkout master && git pull origin master
    # Confirm all expected commits are present: git log --oneline -10
# ─────────────────────────────────────────────────────────────────────────────

1.  git checkout master && git pull origin master
2.  git fetch --tags
3.  $LAST_TAG = git describe --tags --abbrev=0 --match "v*"
    # (first release fallback: $LAST_TAG = git rev-list --max-parents=0 HEAD)
4.  Review changes: git log $LAST_TAG..HEAD --oneline
5.  Review files:   git diff $LAST_TAG..HEAD --name-only
6.  Review diffs:   git diff $LAST_TAG..HEAD
7.  Determine bump type (major/minor/patch) from the changes
8.  git checkout -b release/vX.Y.Z
9.  Edit CHANGELOG.md — write [Unreleased] entries from the diff review
10. .\scripts\bump-version.ps1 <patch|minor|major>       # Windows
    scripts/bump-version.sh <patch|minor|major>           # Linux/Mac
11. Test this commit on a phone: both commands from "Device Tests" in docs/TROUBLESHOOTING.md,
    then the app switcher check from the PR template in Phase 5. Note phone, Android version and
    result for step 14. Without a phone, ask the owner to do it. Do not tag until all of it has passed
12. git push -u origin HEAD                               # push branch, NOT tag
13. Review: git log master..HEAD --oneline && git diff master..HEAD --name-only
14. Create PR via API/MCP tools:
    - Title: "release: vX.Y.Z"
    - Body: auto-generated summary, changelog, file list, checked boxes
15. (Wait for PR approval & CI green)
16. Merge the merge request on GitLab (any merge method is safe)
17. git checkout master && git pull origin master
18. git tag -d vX.Y.Z 2>$null                             # delete old tag (idempotent)
19. git tag -a vX.Y.Z -m "Release vX.Y.Z"                 # retag on master HEAD
20. git push origin vX.Y.Z                                 # push tag → builds the signed app
21. Install the APK from the `release` job on one phone by cable, over the previous version
22. Start the `publish` job in GitLab and verify the GitHub Release page
23. Update another phone from the previous version through the app
```

---

## Hotfix Process (Emergency Only)

If the bad version is already published, stop more phones from taking it first:

1. On GitHub open the release, click the pencil (**Edit**), tick **Set as a pre-release** and click **Update release**. Phones then see the version before it as the latest one. To check, open <https://github.com/H2OKing89/Hello_by_QKing/releases/latest>: it has to show that version.
2. A phone that has already downloaded the bad version keeps offering it. Do not tap **Install Update** there; wait for the correction.
3. A phone that has it installed gets the correction as a normal update. Only if it cannot wait: export a **Full Backup** to a new file, uninstall the app, install the older APK from GitHub, import the file and set the switches under **Settings → Privacy & protection** again, because the backup does not contain them. Uninstalling is needed because Android does not install an older version over a newer one.
4. Never delete the tag, the release or its APK. The correction gets a new version number.

Then make the correction:

```text
1. git checkout master && git pull
2. git checkout -b hotfix/<description>
3. Fix the bug, update CHANGELOG.md [Unreleased]
4. .\scripts\bump-version.ps1 patch
5. Test it on a phone, as in step 11 of the sequence above
6. git push -u origin HEAD                               # push branch, NOT tag
7. Create PR: hotfix/<description> → master
8. After merge:
   git checkout master && git pull origin master
   git tag -d vX.Y.Z 2>$null                             # retag on master HEAD (idempotent)
   git tag -a vX.Y.Z -m "Release vX.Y.Z"
   git push origin vX.Y.Z                                # push tag → builds the signed app
9. Do both phone checks of Phase 6, before and after starting the `publish` job
```

---

## File Reference

| File | Purpose |
| ------ | --------- |
| `version.properties` | `VERSION_NAME` and `VERSION_CODE` — single source of truth |
| `CHANGELOG.md` | Keep a Changelog format; `[Unreleased]` section is consumed by bump script |
| `scripts/bump-version.ps1` | Windows release script (PowerShell) |
| `scripts/bump-version.sh` | Linux/Mac release script (Bash) |
| `scripts/git-hooks/pre-commit` | Blocks direct commits to `master`/`main` |
| `scripts/release.sh`, jobs `release` and `publish` in `.gitlab-ci.yml` | Builds the signed APK for a `vX.Y.Z` tag and publishes the GitHub release |
| `.github/workflows/android.yml` | GitHub Actions: CI build + lint + tests on push/PR to master |

---

## Common Pitfalls

| Problem | Cause | Fix |
| --------- | ------- | ----- |
| `COMMIT REJECTED: Direct commits to 'master'` | Pre-commit hook blocked it | Create a branch first. Only the bump script uses `--no-verify`. |
| `No content under [Unreleased]` | Bump script validation failed | Add changelog entries before running the bump script, or use `-Force` (not recommended). |
| GitHub Release has no changelog | Tag pushed before changelog was written | Always write changelog → bump → merge PR → then push tag. |
| Tag already exists | Re-running bump for same version | Delete the local tag (`git tag -d vX.Y.Z`) and let the script recreate it. |
| Tag accidentally pushed to remote | The tag was pushed too early, or the `release` job failed because of the tagged commit | In this order: stop a running `publish` job of this tag, and do not start one. Then look on GitHub: if the version is already published, leave both tags alone, release the correction as a new version and stop here. Only if it is not published: if the commit was the cause, fix it on `master` first. Delete the tag in GitLab under **Code → Tags** (a protected tag cannot be deleted with `git push`). Delete it on GitHub too if it is there. Then `git tag -d vX.Y.Z`, retag on `master` and push. GitLab never moves or deletes a tag on GitHub by itself. |
| The `release` job says CI/CD variables are missing | A variable is not set, or the tag is not protected | See [Release Secrets](#release-secrets). |
| `release` or `publish` says `GitHub did not answer as expected`, but the token is fine | The GitHub repository was renamed. Browsers and installed apps are sent on to the new name, this script is not | On `master`, write the new name into `GITHUB_REPOSITORY` in `scripts/release.sh`, `GITHUB_API_URL` in `UpdateChecker.kt` and `LATEST_RELEASE_URI` in `SettingsRoute.kt`. A tag that is already pushed still runs the old script, so tag again as described in "Tag accidentally pushed to remote". Never create another repository with an old name such as `QWelcome`: GitHub then stops sending on, and installed apps find no more updates. |
| Tag points to wrong commit after amend | Amended the release commit after tagging | Delete tag (`git tag -d vX.Y.Z`), amend, re-tag (`git tag -a vX.Y.Z -m "Release vX.Y.Z"`). |
| Tag points to wrong commit after squash/rebase merge | Tag was created on the release branch; squash/rebase creates new commits on `master` | Always retag on `master` after merge: `git tag -d vX.Y.Z && git tag -a vX.Y.Z -m "Release vX.Y.Z"` then push. |
| Tag pushed prematurely with `--follow-tags` | `git push --follow-tags` pushes annotated tags reachable from pushed commits | Always use `git push -u origin HEAD` (no `--follow-tags`) when pushing the branch. Recovery: see "Tag accidentally pushed to remote". |
| Feature PR not merged before release | Started release branch from stale master | Always merge all feature PRs into master and `git pull` **before** creating the release branch. |

---

## Lessons Learned (v2.3.3 Retrospective)

Issues discovered during the first AI-driven release and the fixes applied:

1. **Bump script CHANGELOG bug (fixed):** The PowerShell bump script originally used a regex that only matched the sentinel text `No unreleased changes.`. When the `[Unreleased]` section had real entries, the regex silently did nothing — the entries were NOT moved under the new version heading. **Fix:** Replaced with a line-by-line state machine (`before` → `collecting` → `after`) that properly collects unreleased content and moves it. Both PS1 and Bash scripts now use equivalent state-machine approaches.

2. **Amending a tagged commit breaks the tag:** If you amend the release commit after the bump script creates the tag, the tag still points to the pre-amend commit. You must delete and recreate the tag. The bump script now handles this correctly so amending should not be necessary.

3. **Always merge feature PRs first:** The release branch should be created from an up-to-date `master` that already contains all feature work. If you create the release branch before merging feature PRs, you'll need to merge master into the release branch (messy) or restart.

4. **Local merge vs GitHub merge:** Merging the release PR locally with `git merge --no-ff` and pushing closes the GitHub PR automatically (GitHub detects the merge). Both approaches work, but using the local flow requires you to push master first, then push the tag separately.

5. **Squash/rebase merge invalidates the branch tag (fixed in guide):** When the bump script creates the tag on the release branch and the PR is later squash-merged, the tagged commit no longer exists in `master`'s history. The workflow now always retags on `master` after merge, making it safe to use any merge method.
