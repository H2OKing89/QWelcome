# GitLab CI and GitHub mirror

GitLab is the source of truth at `https://gitlab.qking.dev/H2OKing/hello-by-qking`. The Ubuntu development checkout is `~/projects/hello-by-qking`, with `origin` pointing to GitLab. Use GitLab for changes and merge requests; avoid writing directly to the GitHub mirror.

GitLab pushes protected branches to `H2OKing89/Hello_by_QKing` on GitHub using a repository-scoped SSH deploy key and a pinned GitHub host key. Tags are copied too. Keep-divergent-refs is enabled, so a tag that is moved or deleted on GitLab stays as it was on GitHub. GitHub's separate history-protection rule prohibits deletion and non-fast-forward updates without a bypass; its pull-request rule permits deploy-key bypass for the mirror. GitHub applies that exception to all write-enabled deploy keys on this repository, so review any future deploy keys. A divergent GitHub branch is retained and causes a mirror error; reconcile it deliberately without force-pushing or deleting either side. Existing GitHub releases and updater behavior are unchanged. GitHub Dependabot configuration was removed so GitLab Renovate is the dependency-update source.

On GitLab pushes and merge requests, the isolated runner builds the debug APK, runs JVM tests, ktlint, Detekt and Android Lint, compiles the device tests, links the shrunk smoke build, and runs Gitleaks and Semgrep. The large Android files for the screen tests come from Google's copy of Maven Central, because Maven Central itself blocks repeated downloads (error 429). Each build machine keeps its own cache, and `quentin-pc-wsl` seems to keep a separate one for `master` and tags, so a first build there downloads everything. The Android SDK command-line archive is checksum verified; the Gradle wrapper verifies its distribution. The debug APK and reports are retained as job artifacts for 14 days. APKs from debug builds are not signed for production release.

A project-scoped Renovate bot is scheduled weekly, with a protected, masked token scoped to the `renovate` environment. Its end date is under [Expires](#expires). The initial dry run verified project access. The weekly schedule is authorized to create dependency-update merge requests; automated merging is disabled. Android instrumentation tests require an emulator or device and are not yet configured on this runner. Signed releases are built by the `release` job for protected `v*` tags. The manual `publish` job puts them on GitHub, because installed apps look for updates there. Its secrets are limited to the `release` environment; see [Release Secrets](RELEASE_GUIDE.md#release-secrets). Never replace the existing signing key, and do not assume GitHub Actions is available.

The first full-history Gitleaks scan reported a historical Google API key in `app/google-services.json` and two test-password matches. The historical file is absent from the current tree; the old key differs from the debug placeholder. Firebase client API keys are generally public identifiers rather than authorization secrets; verify the original Google project, enabled APIs, appropriate key restrictions and Firebase security rules before deciding whether rotation is needed. Do not rewrite published history. Routine Gitleaks checks scan the incoming commit range; the manual `gitleaks-history` job preserves the full audit, with a metadata-only, maintainer-restricted report.

## Expires

Renew each token before its date, replace the value of the variable in GitLab under **Settings → CI/CD → Variables**, and write the new date here. Never write a token itself into a file.

| Variable | Needed for | Expires |
| ---------- | ------- | ------- |
| `RENOVATE_TOKEN` | The weekly merge requests with library updates | 2027-12-21 |
| `GITHUB_RELEASE_TOKEN` | Publishing a release. Without it the jobs `release` and `publish` stop at their first check | About 2027-12-26. GitHub shows the exact day under **Settings → Developer settings → Personal access tokens → Fine-grained tokens** |
