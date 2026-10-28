BehaviorDeviationSpecification:
  // Original BehaviorId: downgradeClientKeyExchangeRecordVersion
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientKeyExchangeV2 and node = client
    Modifications: setM(version, TLS10)
  // Original BehaviorId: downgradeApplicationDataRecordVersion
  - BehaviorId: deviation2
    Conditions: event = send and ruleMsgType = application_data and node = client
    Modifications: setM(version, TLS10)
