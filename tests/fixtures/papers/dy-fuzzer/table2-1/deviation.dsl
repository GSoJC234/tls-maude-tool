BehaviorDeviationSpecification:
  - BehaviorId: omitSignatureAlgorithmsAndAddCertificateAlgorithmsOnRenegotiation
    Conditions: ruleLabel = buildClientHello and node = client and nthHandshake = 2
    Modifications: add(signature-algorithms-cert, [{rsa,sha256}]) and remove(signature-algorithms)
