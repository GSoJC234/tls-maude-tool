BehaviorDeviationSpecification:
  // Original BehaviorId: sendInvalidClientChangeCipherSpec
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientCertificateVerifyV2 and node = client
    Modifications: inject(tls-12-change-cipher-spec(false))
  // Original BehaviorId: acceptInvalidChangeCipherSpecPayload
  - BehaviorId: deviation2
    Conditions: ruleLabel = processClientChangeCipherSpecV2 and node = server
    Modifications: noCheck(1)
