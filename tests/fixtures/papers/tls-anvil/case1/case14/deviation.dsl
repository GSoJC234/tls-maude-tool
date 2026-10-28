// Bind the ClientHello record-header version to 03 05 (byteRef(B0) in the trace).
BehaviorDeviationSpecification:
  // Original BehaviorId: useUnexpectedRecordVersion_case14
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: setM(version, byte("0305"))
