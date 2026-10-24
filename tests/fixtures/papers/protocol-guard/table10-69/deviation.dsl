BehaviorDeviationSpecification:
  - BehaviorId: continueAfterNoSharedGroup
    Conditions: ruleLabel = processClientHelloV3 and node = server
    Modifications: noCheck(5)
