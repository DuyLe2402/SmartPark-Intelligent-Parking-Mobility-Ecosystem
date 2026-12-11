---
name: smartpark-08-database
description: Design and verify data integrity migrations and concurrency
---
# Design and verify data integrity migrations and concurrency
Read AGENTS.md, Docs/agent/STATE.md and Docs/agent/WORKFLOW.md first.
Derive entities and constraints from SRS. Use versioned migrations, tenant keys, transactional updates and appropriate indexes. Test rollback/recovery, concurrent reservation and ledger consistency. Never run destructive migration on production without approval.
Record actual evidence and update persistent state before handoff.
