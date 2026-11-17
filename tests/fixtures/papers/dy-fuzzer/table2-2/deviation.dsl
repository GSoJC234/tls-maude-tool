BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildServerCertificateVerifyV3 and node = server
    Modifications: setM(certificateVerifyAlgorithm, dsa_sha256)
