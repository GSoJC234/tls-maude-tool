BehaviorDeviationSpecification:
  - BehaviorId: deviation1 
    Conditions: ruleLabel = buildRenegotiationClientHelloV2 and node = client
    Modifications: add(signatureAlgorithmsCert, [rsa_pkcs1_sha256]) and remove(signatureAlgorithms)
