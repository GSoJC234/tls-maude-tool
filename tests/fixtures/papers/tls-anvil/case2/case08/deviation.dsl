// Change the built ServerKeyExchange to the ECDSA/SHA-224 signature scheme
// that the wolfSSL ClientHello did not offer.
BehaviorDeviationSpecification:
  // Original BehaviorId: signWithUnofferedEcdsaSha224_case08
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildServerKeyExchangeV2 and node = server
    Modifications: setM(serverKeyExchangeAlgorithm, ecdsa_sha224)
