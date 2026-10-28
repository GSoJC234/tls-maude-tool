BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: setM(protocol, TLS13)
