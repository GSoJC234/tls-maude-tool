// ServerHello advertises a handshake body length smaller than the actual body.
BehaviorDeviationSpecification:
  // Original BehaviorId: shortServerHelloLength_case02
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildServerHelloV3 and node = server
    Modifications: setM(handshakeLen, smaller)
