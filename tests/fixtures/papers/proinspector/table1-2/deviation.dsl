BehaviorDeviationSpecification:
  - BehaviorId: acceptEmptyServerCertificate
    Conditions: ruleLabel = processServerCertificateV3 and node = client
    Modifications: noCheck(1)
  - BehaviorId: continueWithoutPeerKey
    Conditions: ruleLabel = processServerCertificateVerifyV3 and node = client
    Modifications: noCheck(3) and noCheck(7)
