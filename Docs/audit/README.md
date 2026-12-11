# Audit evidence directory
No tests or design acceptance have been executed in this repository by this skill-pack commit.
Required generated files: source-manifest.json, screen-inventory.csv, traceability.csv, defects.csv, test-results.json, acceptance.md.
Traceability columns: requirement_id, srs_section, actor, screen_ids, expected, actual, test_ids, status, evidence, defect_ids.
Defects columns: defect_id, severity, requirement_id, screen_id, reproduction, expected, actual, fix_commit, retest, status.
Statuses: NOT_RUN, PASS, FAIL, BLOCKED, NOT_APPLICABLE_TO_PROTOTYPE. Empty evidence is never PASS. Each test result includes test ID, requirement ID, viewport, baseline hash, command, expected, actual, status and evidence path.
