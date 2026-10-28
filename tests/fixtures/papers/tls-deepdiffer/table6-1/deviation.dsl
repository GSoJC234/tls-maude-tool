BehaviorDeviationSpecification:
  // Original BehaviorId: overstateHeartbeatPayloadLength
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildHeartbeat and node = client
    Modifications: setM(heartbeatPayloadLen, invalidByte("ffff"))
