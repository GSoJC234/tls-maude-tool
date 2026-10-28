BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientCertificateVerifyV3 and node = client
    Modifications: setM(certificateVerifyAlgorithm, dsa_sha256)
