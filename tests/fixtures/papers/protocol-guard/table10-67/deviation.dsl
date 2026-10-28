BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildServerCertificateVerifyV3 and node = server
    Modifications: setM(certificateVerifyAlgorithm, rsa_pss_rsae_sha256)
