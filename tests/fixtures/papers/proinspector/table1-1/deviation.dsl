BehaviorDeviationSpecification:
  - BehaviorId: acceptFinishedWithoutServerAuthentication
    Conditions: ruleLabel = processEncryptedExtensionV3 and node = client
    Modifications: setF(clientState, maude("V3C-SRV-CERT-VF"))
