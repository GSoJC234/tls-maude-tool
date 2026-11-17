BehaviorDeviationSpecification:
  // Original BehaviorId: resumeWithShortClientHelloSessionId
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: setM(sessionId, invalidByte(0x00))
