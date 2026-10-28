BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildServerCertificateV3 and node = server
    Modifications: setM(certificateList, empty_certificate_list)
