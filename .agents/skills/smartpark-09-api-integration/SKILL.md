---
name: smartpark-09-api-integration
description: Define API contracts and integration behavior
---
# Define API contracts and integration behavior
Read AGENTS.md, Docs/agent/STATE.md and Docs/agent/WORKFLOW.md first.
Map endpoints to FR/UC and roles. Validate request/response schemas, error contracts, idempotency and webhook verification. Mock integrations explicitly and test contracts; never represent mocks as live integration.
Record actual evidence and update persistent state before handoff.
