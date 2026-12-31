# Upstream

- Repository: https://github.com/chrisbanes/skills
- Pinned commit: `ea33b5445622cd2b47474ac54d565f221951838b`
- Original path: `skills/gradle-run/`
- License: Apache-2.0 (`LICENSE` vendored alongside)
- Vendored as a dependency of `compose-performance` (2026-12-30). Project
  rules in the global `AGENTS.md` (one heavy Gradle build at a time, memory
  guard) override this skill where they conflict.
  See project `AGENTS.md` §11A/§11B.
