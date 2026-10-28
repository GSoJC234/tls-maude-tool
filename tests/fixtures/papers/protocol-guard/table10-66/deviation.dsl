BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildServerCertificateVerifyV3 and node = server
    Modifications: add(postHandshake, true)
