BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: remove(supportedVersions) and setM(protocol, TLS13)
