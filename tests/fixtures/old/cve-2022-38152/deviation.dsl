BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client and nthHandshake = 2
    Modifications: add(pskKeyExchangeMode, [psk_dhe_ke])
