BehaviorDeviationSpecification:
  // The tester profile sends a 31-byte SessionID. This affected wolfSSL
  // version accepts only the 32-byte form.
  // Original BehaviorId: reject31ByteClientHelloSessionId
  - BehaviorId: deviation1
    Conditions: ruleLabel = processClientHello and node = server
    Modifications: setF(serverState, maude("V2S-ERROR"))
