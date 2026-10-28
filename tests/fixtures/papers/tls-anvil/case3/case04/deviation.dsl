// After the TLS 1.2 server Finished, send one encrypted ChangeCipherSpec record.
BehaviorDeviationSpecification:
  // Original BehaviorId: extraEncryptedChangeCipherSpec_case04
  - BehaviorId: deviation1
    Conditions: ruleLabel = processServerFinishedV2 and node = client
    Modifications: inject(tls-12-change-cipher-spec)
