BehaviorDeviationSpecification:
  - BehaviorId: acceptOverlongClientHelloSessionId
    Conditions: ruleLabel = processClientHelloV2 and node = server
    Modifications: noCheck(11)
