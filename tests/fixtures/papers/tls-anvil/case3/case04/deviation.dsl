// After the TLS 1.2 handshake, turn the requested application-data record
// with payload 0x01 into one encrypted ChangeCipherSpec record.
BehaviorDeviationSpecification:
  // Original BehaviorId: extraEncryptedChangeCipherSpec_case04
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientApplicationDataV2 and node = client
    Modifications: setM(contentType, change-cipher-spec)
