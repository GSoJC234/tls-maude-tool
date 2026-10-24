BehaviorDeviationSpecification:
  - BehaviorId: callbackClientHelloOverread
    Conditions: ruleLabel = processClientHelloV3 and node = server
    Modifications: setF(serverState, maude("V3S-ERROR"))
