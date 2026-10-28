// The ServerKeyExchange selects secp192r1, absent from the MatrixSSL ClientHello.
BehaviorDeviationSpecification:
  // Original BehaviorId: acceptUnofferedGroup_case06
  - BehaviorId: deviation1
    Conditions: ruleLabel = processServerKeyExchangeV2 and node = client
    Modifications: noCheck(2)
