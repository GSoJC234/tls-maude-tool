BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = processServerHelloDoneV2 and node = client
    Modifications: inject(tls-12-change-cipher-spec)
