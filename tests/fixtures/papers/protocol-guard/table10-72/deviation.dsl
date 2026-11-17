BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: setM(pskKeyExchangeMode, invalidByte("ff"))
