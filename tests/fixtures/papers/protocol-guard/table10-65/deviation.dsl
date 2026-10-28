BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildServerCertificateV3 and node = server
    Modifications: add(certificate-entry-status-request, good-leaf)
