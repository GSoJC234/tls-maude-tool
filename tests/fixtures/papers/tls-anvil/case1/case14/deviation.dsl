// TLS-Anvil Table 2 case14. Bind the raw record-header version 03 05 so the
// tester scenario and target-side message use the same byte reference.
BehaviorDeviationSpecification:
  - BehaviorId: acceptAnyRecordVersionNumber_case14
    Conditions: ruleLabel = processClientHello and node = server
    Modifications: setM(version, byte("0305"))
