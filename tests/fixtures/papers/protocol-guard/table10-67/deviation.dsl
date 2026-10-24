BehaviorDeviationSpecification:
  - BehaviorId: acceptUnofferedCertificateVerifyScheme
    Conditions: ruleLabel = processServerCertificateVerifyV3 and node = client
    Modifications: noCheck(2)
