// Bind the ClientHello legacy_version to 03 0F while its record remains TLS 1.2.
BehaviorDeviationSpecification:
  // Original BehaviorId: advertiseHigherClientHelloVersion_case15
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: setM(protocol, byte("030f"))
  // Original BehaviorId: fallBackFromHigherClientHelloVersion_case15
  - BehaviorId: deviation2
    Conditions: ruleLabel = processClientHello and node = server
    Modifications: noCheck(1)
