# CW02 Doc Pack: Start Here

These files are the planning pack for building the CI7250 CWK2 practical project with Claude Code. They trace directly to the CWK1 report (same services, classes, endpoints and tariff).

| File | What it is | Who reads it |
|---|---|---|
| `PRD.md` | Product requirements: scope, user stories with acceptance criteria (FR1 to FR16), rubric mapping, seed data, demo scenarios, deliverables | You and Claude Code |
| `TRD.md` | Technical design: versions, repo layout, every service's entities, endpoints, events, security, clients, compose, tests, traceability | Claude Code (primary), you for the presentation |
| `CLAUDE.md` | Standing rules for Claude Code: golden rules, header box format, conventions, commands, definition of done | Claude Code (auto-loaded from repo root) |
| `IMPLEMENTATION_PLAN.md` | Ordered, checkbox task list in 10 phases with gates and a calendar to 15 Jan 2027, plus the Phase 8R remediation tasks (R00 to R08) | You and Claude Code |
| `PRESENTATION_AND_DEMO_GUIDE.md` | Slide-by-slide deck outline, screenshot list, video script, README template, submission checklist | You |

## How to use with Claude Code

1. Create an empty folder `ims/`, put all five files in its root (`CLAUDE.md` must be at the root so it is loaded automatically).
2. Create a `docs/architecture/` folder and copy the CWK1 diagram PNGs into it.
3. Start Claude Code in `ims/` and give it this first prompt:

   > Read CLAUDE.md, PRD.md, TRD.md and IMPLEMENTATION_PLAN.md. Then do Phase 0 only. Stop when Gate 0 passes and show me what you did.

4. Continue one phase at a time: "Do Phase 1, tasks 1.1 to 1.3. Stop at the end and run the tests." Review and commit after each phase.
5. Keep `docs/traceability.md` updated; you will need it for the presentation.
6. Phase 8R (remediation) runs between Phase 8 and Phase 9: `Remediation.md` defines work packages R00 to R08, done one at a time with tests and a commit after each. The evidence for each is in `docs/remediation/` (`R00-baseline.md` to `R08-regression.md`). Phase 9 (submission) is still to do.
