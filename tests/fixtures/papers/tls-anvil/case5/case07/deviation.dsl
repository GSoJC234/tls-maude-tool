// TLS-Anvil Table 2 case07. The malicious server selects secp521r1,
// which is absent from the s2n ClientHello.
BehaviorDeviationSpecification:
  // Original BehaviorId: sendUnofferedGroup_case07
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildServerKeyExchangeV2 and node = server
    Modifications: setM(serverKeyExchange, secp521r1)
