BehaviorDeviationSpecification:
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHeartBeatV2 and node = client
    Modifications: setM(heartbeatPayloadLen, invalidByte("ffff"))
