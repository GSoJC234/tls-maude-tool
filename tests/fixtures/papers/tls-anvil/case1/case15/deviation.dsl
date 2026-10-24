// TLS-Anvil Table 2 case15. Bind ClientHello legacy_version bytes 03 0F so
// the tester scenario and target-side message use the same byte reference.
BehaviorDeviationSpecification:
  - BehaviorId: versionGreaterThanSupportedByServer_case15
    Conditions: ruleLabel = processClientHello and node = server
    Modifications: setM(protocol, byte("030f"))
