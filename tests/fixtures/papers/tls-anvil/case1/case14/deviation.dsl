// Bind the ClientHello record-header version to 03 05 (byteRef(0) in the trace).
BehaviorDeviationSpecification:
  // Original BehaviorId: useUnexpectedRecordVersion_case14
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: setM(version, invalidByte("0305"))
