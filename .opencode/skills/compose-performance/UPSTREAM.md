# Upstream

- Repository: https://github.com/chrisbanes/skills
- Pinned commit: `ea33b5445622cd2b47474ac54d565f221951838b`
- Original path: `skills/compose-performance/`
- License: Apache-2.0 (`LICENSE` vendored alongside)
- Vendored by sub-skill selection (2026-12-30). Substitutes the retired
  `compose-stability-diagnostics` skill (no longer in the repo): it covers
  recomposition cost and compiler stability reports. The cross-reference to
  `../compose-state-and-effects` is vendored too; `../gradle-run` is
  intentionally NOT vendored — it mandates a Python wrapper around Gradle,
  which conflicts with the project memory guard (wrapper `./gradlew` +
  serialized flock, one heavy build at a time). Use the project entrypoint.
  See project `AGENTS.md` §11A/§11B.
