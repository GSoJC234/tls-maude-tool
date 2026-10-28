BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildServerCertificateV3 and node = server
    Modifications: skip()
  - BehaviorId: deviation2
    Conditions: ruleLabel = buildServerCertificateVerifyV3 and node = server
    Modifications: skip()
