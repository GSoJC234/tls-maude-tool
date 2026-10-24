BehaviorDeviationSpecification:
  - BehaviorId: acceptPskOfferWithoutExchangeModes
    Conditions: ruleLabel = processClientHelloV3 and node = server and nthHandshake = 2
    Modifications: noCheck(14)
