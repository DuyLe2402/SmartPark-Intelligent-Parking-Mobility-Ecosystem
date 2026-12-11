---
name: smartpark-11-qa
description: Run evidence-based automated and manual acceptance testing
---
# Run evidence-based automated and manual acceptance testing
Read AGENTS.md, Docs/agent/STATE.md and Docs/agent/WORKFLOW.md first.
Follow WORKFLOW C/D. Build deterministic Playwright tests from requirements before fixes; test positive, negative and boundary cases, run full regression. Capture actual failures, console, screenshots and traces. Do not weaken assertions or count skipped tests as pass.
Record actual evidence and update persistent state before handoff.
