# EMPURRA EVOLUTION — design and implementation plan

## Chosen operating mode

- Mode: automatic analysis and experimentation.
- Scope: all product areas (reasoning quality, memory, code, UI, features).
- Deployment: **owner approval is required**. The system may not silently install, publish, merge to the main branch, or replace its own running binary.

## What "self-improvement" means in this version

An AI model does not rewrite its learned weights simply by asking itself to improve. EMPURRA EVOLUTION is a controlled engineering loop around the model and application:

1. Observe: collect opt-in quality signals and technical diagnostics.
2. Diagnose: identify repeated errors, weak answers, usability friction and missing capabilities.
3. Propose: produce a ranked, testable improvement proposal with expected benefit, cost and risks.
4. Experiment: create changes only in a disposable, isolated candidate workspace/branch.
5. Verify: run unit tests, static checks, build checks and regression evaluations.
6. Compare: compare candidate against the current baseline using the same test set.
7. Stage: publish a candidate artifact and human-readable changelog.
8. Approve: owner reviews and explicitly approves installation/release.

A candidate that fails checks is discarded. A candidate that cannot be evaluated is marked inconclusive, not successful.

## Domains

- Intelligence: prompt quality, reasoning workflows, tool selection and answer evaluation.
- Memory: relevance, retrieval quality, user-controlled retention and deletion.
- Code: modularity, reliability, performance and automated tests.
- Interface: accessibility, navigation, clarity and mobile performance.
- Features: new capabilities proposed from recurring user needs.

## Hard boundaries

- No self-granted permissions and no modification of the release/approval rules.
- No access to personal accounts, private files, credentials or GitHub secrets unless a separate, explicit owner-configured integration grants the minimum required scope.
- Never put API keys, access tokens, private conversation data or personal data into commits, logs, prompts or test fixtures.
- No direct push to main, no automatic merge, no automatic release, no automatic installation.
- Candidate code runs in a disposable environment with no production credentials and restricted network access.
- Changes to authentication, permissions, data collection, retention, safety rules, update mechanism or approval gates always require manual review.
- Keep an immutable record of proposal, diff, test results, baseline comparison and approval decision.
- Provide pause/disable and rollback controls.

## MVP milestones

### E0 — design and safety contract
This document and machine-readable policy. No runtime self-modification.

### E1 — automatic quality review
After a chat response, an evaluator may produce a private structured assessment: accuracy signals, clarity, missed context and possible product-level improvements. It must not silently change the system prompt or application. Store only minimal, opt-in, user-controlled records.

### E2 — proposal queue
Turn recurring issues into versioned proposals. The user can inspect, reject or approve each proposal for an isolated experiment.

### E3 — sandbox experiments
Run generated patches in a separate branch/container with no secrets. Require tests and baseline comparisons.

### E4 — candidate builds
Build APK artifacts from passing candidates and show changelog + test report. Installation remains manual.

## Success criteria

- Every change has a reproducible test and a stated reason.
- No regression in the fixed evaluation set.
- No secret or personal data appears in candidate artifacts or logs.
- The owner can pause, inspect, reject, roll back and approve.
- "Improvement" is measured against a baseline, not claimed by the model itself.
