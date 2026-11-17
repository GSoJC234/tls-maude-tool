BehaviorDeviationSpecification:
  // The tester sends a valid 31-byte SessionID. This affected wolfSSL
  // version accepts only the 32-byte form.
  // Original BehaviorId: reject31ByteClientHelloSessionId
  - BehaviorId: deviation1
    Conditions: ruleLabel = buildClientHello and node = client
    Modifications: setM(sessionId, invalidByte(0x000102030405060708090A0B0C0D0E0F101112131415161718191A1B1C1D1E))
