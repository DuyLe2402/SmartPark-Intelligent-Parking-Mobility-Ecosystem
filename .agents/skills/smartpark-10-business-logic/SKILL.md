---
name: smartpark-10-business-logic
description: Validate SmartPark domain invariants and state transitions
---
# Validate SmartPark domain invariants and state transitions
Read AGENTS.md, Docs/agent/STATE.md and Docs/agent/WORKFLOW.md first.
Extract exact state machines from SRS. Test capacity boundaries, reservation lifecycle, entry/exit, payment and refunds, QR replay, tenant and role isolation, monthly/residential workflows. Flag uncertain financial policies. Static prototype cannot prove backend guarantees.
Record actual evidence and update persistent state before handoff.
