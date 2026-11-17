// The malicious server selects secp192r1, absent from the MatrixSSL ClientHello.
BehaviorDeviationSpecification:
  // Original BehaviorId: sendUnofferedGroup_case06
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildServerKeyExchangeV2 and node = server
    Modifications: setM(serverKeyExchange, secp192r1)
