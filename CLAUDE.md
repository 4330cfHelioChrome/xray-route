# Notes for Claude

- Raising `mod_version` in `gradle.properties` on `main` publishes a public release. Only raise it when the
  user asks for a release. Until then, list changes under `## Unreleased` in `CHANGELOG.md`.
- When the user asks for a release: rename that section to the new version, raise `mod_version`, run the unit
  tests and the in-game tests on every version in `versions/`, push, then check that the release has five jars.
