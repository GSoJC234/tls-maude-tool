# Raw tester execution events

The existing `run` command can write structured JSONL observations when the
experiment runner supplies these environment variables:

```sh
MTA_EVENT_LOG_PATH=/work/tester-events.jsonl
MTA_RUN_ID=<opaque-run-id>
MTA_TEST_CASE_ID=<opaque-java-test-case-id>
```

Use a new file path for each run. The tool and TLS-Attacker emit observations;
they do not decide Test Failure or exploitability. The event file stays in the
experiment's raw work directory, outside Git.

Every event has `schemaVersion`, `eventSeq`, `actor`, `type`, `runId`, and
`testCaseId`. Workflow events also have `actionIndex` and `connectionId`.

- `TEST_CASE_PREPARED` records `java_source_sha256` of the exact Java source
  dynamically compiled for this run, plus `java_source_bytes`.
- `WIRE_SENT` records `wire_bytes_hex`, `wire_sha256`, and `wire_length` for the
  serialized bytes passed successfully through the TCP transport. It is
  emitted after the handler's `sendData` call returns.
- `ASSERTION_FAILED` records `field`, `expected`, `actual`, and their encoded
  byte values. An alert-only mismatch is an observation, not a paper verdict.
- `ACTION_EXECUTED` records each TLS workflow action's `actionIndex`,
  `connectionId`, `actionClass`, `skipped`, and `failed`. It is emitted even for
  a skipped send, so a later send of the same message cannot stand in for a
  P5 injection action. It describes tester execution, not a paper verdict.
- The existing `MESSAGE_SENT`, `MESSAGE_RECEIVED`, and `RECEIVE_ENDED` events
  are also copied to JSONL, preserving their action and connection identity.

The console and legacy tester log retain their existing `MTA_EVENT` lines.
When `MTA_EVENT_LOG_PATH` is unset, no JSONL file is written and no raw wire
bytes are added to the console log.
