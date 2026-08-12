# Changelog

All notable changes to this library are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the library follows
[semantic versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] — 2026-08-09

First public release.

- `analyze`, `analyzeAsync`, `analyzeAndWait`, `ask`, `askAsync`, `detect`
- `getTask`, `waitForTask`, `credits`, `requests`
- `presets`, `preset`, and the saved-schema endpoints
- Exception hierarchy over the API's `error.code` contract, plus `ErrorCode` constants
- Retries that honor `Retry-After`, with an automatic `Idempotency-Key` on every
  billable POST so a retry replays rather than re-charges
- `Webhook.verify` — constant-time, rotation-aware, verified over the raw bytes
- `ExtractionResult` / `Row` / `Field` accessors that are `Optional`-based, safe on
  absent fields, and understand line-item arrays whose cells are wrapped individually
- No dependencies: `java.net.http` plus a small internal JSON reader
