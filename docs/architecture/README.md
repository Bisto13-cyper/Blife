# Blife Architecture Review & Design Package

Design documents only — no feature implementation. Prepared at debug
0.55.2/vc64, schema v38, HEAD `957604b`.

1. [OLD-ARCHITECTURE.md](OLD-ARCHITECTURE.md) — the codebase as it actually is, evidence-based.
2. [NEW-ARCHITECTURE.md](NEW-ARCHITECTURE.md) — proposed structure, minimum necessary change; every major change justified.
3. [ENGINES.md](ENGINES.md) — Search, Relations, Settings, Automation, Notification, Data & Storage, Security, UI & Layout, Sync & Transfer.
4. [FEATURES-BY-SECTION.md](FEATURES-BY-SECTION.md) — per section: implemented / improvements / new / suggestions needing approval, with provenance.
5. [SETTINGS-SYSTEM.md](SETTINGS-SYSTEM.md) — unified settings design under the owner's established rules.
6. [ROADMAP.md](ROADMAP.md) — phased order, dependencies, risks, approval gates, what not to do.
7. [OPEN-QUESTIONS.md](OPEN-QUESTIONS.md) — decisions needing owner approval, with recommendations.

Invariants throughout: offline-first, no INTERNET, Notes≠Ideas,
four settings levels, three-scope popup, Filter≠Search, Done in Ideas
general, To-do owned by To-do, stable UUID identity, no rewrite.
