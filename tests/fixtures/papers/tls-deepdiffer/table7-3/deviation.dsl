BehaviorDeviationSpecification:
  // Original BehaviorId: downgradeApplicationDataRecordVersion
  - BehaviorId: deviation1
    Conditions: event = send and ruleMsgType = application_data and node = client
    Modifications: setM(version, TLS10)
