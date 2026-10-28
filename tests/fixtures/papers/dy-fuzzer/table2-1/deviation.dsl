BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHelloV2 and node = client and nthHandshake = 2
    Modifications: add(signatureAlgorithmsCert, [rsa_pkcs1_sha256]) and remove(signatureAlgorithms)
