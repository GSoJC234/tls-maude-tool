// Force the ECDSA/SHA-224 ServerKeyExchange signature that the wolfSSL ClientHello did not offer.
BehaviorDeviationSpecification:
  // Original BehaviorId: signWithUnofferedEcdsaSha224_case08
  - BehaviorId: deviation1
    Conditions: ruleLabel = processClientHello and node = server
    Modifications: maude("setF(@selectedSignatureAlgorithm, av[{ecdsa,sha224}])")
  // Original BehaviorId: acceptUnofferedSignatureScheme_case08
  - BehaviorId: deviation2
    Conditions: ruleLabel = processServerKeyExchangeV2 and node = client
    Modifications: noCheck(6)
