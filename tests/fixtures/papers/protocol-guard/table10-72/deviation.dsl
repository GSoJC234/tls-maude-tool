BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client and nthHandshake = 2
    Modifications: setM(pskKeyExchangeMode, byte("ff"))
