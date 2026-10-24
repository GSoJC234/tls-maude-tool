BehaviorDeviationSpecification:
  - BehaviorId: acceptDuplicateClientHelloExtension
    Conditions: ruleLabel = processClientHelloV3 and node = server
    Modifications: noCheck(3)
