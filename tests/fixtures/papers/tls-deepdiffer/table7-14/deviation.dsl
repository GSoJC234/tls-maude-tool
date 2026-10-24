BehaviorDeviationSpecification:
  - BehaviorId: acceptDuplicateClientHelloExtension
    Conditions: ruleLabel = processClientHelloV2 and node = server
    Modifications: noCheck(5)
