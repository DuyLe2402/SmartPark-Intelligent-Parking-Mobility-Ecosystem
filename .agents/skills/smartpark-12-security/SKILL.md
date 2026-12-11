---
name: smartpark-12-security
description: Protect credentials data and authorization throughout the project
---
# Protect credentials data and authorization throughout the project
Read AGENTS.md, Docs/agent/STATE.md and Docs/agent/WORKFLOW.md first.
Never expose or commit keys, tokens, cookies or personal data. Use isolated browser and least privilege. Check tenant authorization, RBAC, input validation, replay and rate limits; validate with backend tests later. Report secrets without printing values; rotate exposed credentials.
Record actual evidence and update persistent state before handoff.
