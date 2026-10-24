BehaviorDeviationSpecification:
  - BehaviorId: tolerateTls13LegacyVersionWithSupportedVersions
    Conditions: ruleLabel = processClientHelloV3 and node = server
    Modifications: noCheck(10)
