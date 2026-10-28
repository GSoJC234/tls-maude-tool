BehaviorDeviationSpecification:
  // Original BehaviorId: duplicateSupportedGroupsExtension
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: add(supportedGroups, [secp256r1])
  // Original BehaviorId: acceptDuplicateClientHelloExtension
  - BehaviorId: deviation2
    Conditions: ruleLabel = processClientHello and node = server
    Modifications: noCheck(5)
