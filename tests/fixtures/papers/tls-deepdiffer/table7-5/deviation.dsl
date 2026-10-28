BehaviorDeviationSpecification:
  // Original BehaviorId: accept33ByteClientHelloSessionId
  - BehaviorId: deviation1
    Conditions: ruleLabel = processClientHello and node = server
    Modifications: noCheck(11)
