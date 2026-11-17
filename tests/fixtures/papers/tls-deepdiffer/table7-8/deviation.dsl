BehaviorDeviationSpecification:
  // Original BehaviorId: sendInvalidClientChangeCipherSpec
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientChangeCipherSpecV2 and node = client
    Modifications: setM(changeCipherSpec, false)
  // Original BehaviorId: acceptInvalidChangeCipherSpecPayload
  - BehaviorId: deviation2
    Conditions: ruleLabel = processClientChangeCipherSpecV2 and node = server
    Modifications: noCheck(1)
