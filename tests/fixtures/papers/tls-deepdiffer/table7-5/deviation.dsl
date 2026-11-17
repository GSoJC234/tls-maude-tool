BehaviorDeviationSpecification:
  // Original BehaviorId: accept33ByteClientHelloSessionId
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: setM(sessionId, invalidByte(0x000102030405060708090A0B0C0D0E0F101112131415161718191A1B1C1D1E1F20))
