BehaviorDeviationSpecification:
  - BehaviorId: acceptKeyShareOutsideSupportedGroups
    Conditions: ruleLabel = processClientHelloV3 and node = server
    Modifications: noCheck(1)
