BehaviorDeviationSpecification:
  - BehaviorId: acceptInvalidCompressionMethods
    Conditions: ruleLabel = processClientHelloV2 and node = server
    Modifications: noCheck(2)
