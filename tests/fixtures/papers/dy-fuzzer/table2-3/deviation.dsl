BehaviorDeviationSpecification:
  - BehaviorId: treatClientCertificateAsProofComplete
    Conditions: ruleLabel = processClientCertificateV3 and node = server
    Modifications: setF(serverState, maude("V3S-CT-CERT-VF"))
