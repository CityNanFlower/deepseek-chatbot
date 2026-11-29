# Contributing

**English** | [简体中文](CONTRIBUTING.zh-CN.md)

Thanks for taking the time to improve ChatBot for DeepSeek. This is an unofficial BYOK client; a few project conventions matter more than speed.

Before your first change, skim:

- [AGENTS.md](AGENTS.md) — engineering rules, build/release checklist
- [docs/archive-portable-v3.md](docs/archive-portable-v3.md) — Portable v3 archive contract and round-trip matrix
- [docs/asset-provenance.md](docs/asset-provenance.md) — asset licensing status (Chinese)

## Setup

- **Android:** JDK 21 + Android SDK 36. Run `./gradlew :shared:test :app:assembleDebug`.
- **Web:** Node 24 + pnpm. Run `pnpm install && pnpm check && pnpm build`.

Check the process exit code, not just the last log line:

```sh
./gradlew :shared:test :app:assembleDebug --console=plain
echo EXIT=${PIPESTATUS[0]}
```

## Branches and commits

- Branch from `main`: `feat/<topic>`, `fix/<topic>`, `chore/<topic>` or `docs/<topic>`.
- Use conventional subjects: `feat(web): ...`, `fix(android): ...`, `feat(shared): ...`, `test: ...`, `docs: ...`.
- One logical change per commit. In the body, write what changed, why, and how you verified it. Keep it short unless the change needs context.
- Do not commit build output, debugging screenshots, `local.properties`, `keystore.properties`, or real API keys.

## Pull requests

- One problem per PR, with reproduction or verification steps.
- Required checks: `:shared:test` and `:app:assembleDebug`; for web changes also `pnpm check && pnpm build`.
- UI changes should include screenshots with personal data removed (Chinese and English if possible).
- New user-facing strings go through `tr()` / the i18n tables; don't hardcode Chinese in UI code.
- Core logic (context budget, summarisation, session tree, pricing, archive codec) needs a `shared` unit test. Bug fixes should include a minimal reproduction or a regression test.
- Do not add assets without a clear license. Official app-derived assets and trademarked artwork are not accepted; update `THIRD-PARTY.md` for anything new.
- Never commit real keys, conversations, personal paths or private screenshots. CI runs secret scanning.

## Style

- **Kotlin:** official style (4 spaces), state hoisting in Compose, sizes/colors from `DsTokens` and theme tokens.
- **TypeScript/React:** follow the existing structure and naming; run `pnpm format` before committing.
- Keep refactors scoped. Don't pile new responsibilities into `ChatViewModel`.

## License

By contributing you agree to license your work under **MIT**. Do not introduce AGPL code or closed-source assets. If you need an exception, open an issue first and get maintainer approval.
