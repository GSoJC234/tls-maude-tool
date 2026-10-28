BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: add(cks, true) and add(cks, true)
